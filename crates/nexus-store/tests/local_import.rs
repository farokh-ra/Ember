//! Streaming-import storage conventions added in Stage 08.

use std::fs;
use std::path::PathBuf;
use std::sync::atomic::{AtomicU64, Ordering};

use nexus_store::{ContentState, QuotaPolicy, ReferenceType, ReleaseOutcome, Store, StoreConfig, StoreError};
use sha2::{Digest, Sha256};

static COUNTER: AtomicU64 = AtomicU64::new(1);

struct TempRoot {
    path: PathBuf,
}

impl TempRoot {
    fn new(label: &str) -> Self {
        let sequence = COUNTER.fetch_add(1, Ordering::Relaxed);
        let path = std::env::temp_dir().join(format!(
            "nexus-store-local-import-{}-{sequence}-{label}",
            std::process::id()
        ));
        fs::create_dir_all(&path).expect("create test root");
        Self { path }
    }
}

impl Drop for TempRoot {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.path);
    }
}

fn store(root: &TempRoot) -> Store {
    Store::open_with_config(
        &root.path,
        StoreConfig {
            quota: QuotaPolicy::custom(64 * 1024 * 1024, 0).expect("quota"),
            max_file_size: 16 * 1024 * 1024,
            ..StoreConfig::default()
        },
    )
    .expect("open store")
}

fn content_id(bytes: &[u8]) -> String {
    let digest = Sha256::digest(bytes);
    nexus_crypto::to_hex(&digest)
}

fn stage(store: &Store, name: &str, bytes: &[u8]) -> PathBuf {
    let path = store.temporary_directory().join(name);
    fs::write(&path, bytes).expect("stage bytes");
    path
}

#[test]
fn local_import_promotes_staged_bytes_without_copying() {
    let root = TempRoot::new("promote");
    let store = store(&root);
    let bytes = b"streamed import bytes";
    let id = content_id(bytes);
    let staged = stage(&store, "import-1.part", bytes);

    let imported = store
        .import_local_staged(&staged, &id, bytes.len() as u64, "import-1")
        .expect("import staged");
    assert!(!imported.already_present);
    assert!(!staged.exists(), "staged file is renamed into the blob tree");

    let blob = store.content_path(&id).expect("verified content path");
    assert_eq!(fs::read(&blob).expect("blob bytes"), bytes);
    assert_eq!(store.content(&id).expect("record").state, ContentState::Verified);
    assert!(
        store
            .references()
            .expect("references")
            .iter()
            .any(|reference| reference.ref_type == ReferenceType::LocalImport)
    );

    // Re-importing the same bytes is idempotent and discards the new temp file.
    let staged_again = stage(&store, "import-2.part", bytes);
    let usage_before = store.usage().expect("usage").managed_bytes;
    let imported = store
        .import_local_staged(&staged_again, &id, bytes.len() as u64, "import-2")
        .expect("duplicate import");
    assert!(imported.already_present);
    assert!(!staged_again.exists());
    assert_eq!(store.usage().expect("usage").managed_bytes, usage_before);

    let outcome = store
        .release_reference(&id, ReferenceType::LocalImport, "import-1", false)
        .expect("release first import");
    assert!(matches!(outcome, ReleaseOutcome::Retained { .. }));
    let outcome = store
        .release_reference(&id, ReferenceType::LocalImport, "import-2", false)
        .expect("release second import");
    assert_eq!(outcome, ReleaseOutcome::BytesDeleted);
    assert!(matches!(store.content_path(&id), Err(StoreError::ContentMissing(_))));
}

#[test]
fn local_import_rejects_a_staged_file_outside_the_temporary_directory() {
    let root = TempRoot::new("outside");
    let store = store(&root);
    let bytes = b"outside bytes";
    let id = content_id(bytes);
    let outside = root.path.join("outside.part");
    fs::write(&outside, bytes).expect("outside file");

    let error = store
        .import_local_staged(&outside, &id, bytes.len() as u64, "import-1")
        .expect_err("outside path");
    assert!(matches!(error, StoreError::UnsafePath(_)));
}

#[test]
fn local_import_verifies_exact_bytes_before_promotion() {
    let root = TempRoot::new("corrupt");
    let store = store(&root);
    let bytes = b"expected bytes";
    let id = content_id(bytes);
    let staged = stage(&store, "corrupt.part", b"different bytes");

    let error = store
        .import_local_staged(&staged, &id, bytes.len() as u64, "import-1")
        .expect_err("hash mismatch");
    assert!(matches!(error, StoreError::IntegrityMismatch(_)));
    assert!(staged.exists(), "the failed staging file is left for cleanup");
    assert!(matches!(store.content_path(&id), Err(StoreError::ContentMissing(_))));
}

#[test]
fn checkpoint_flushes_and_schema_is_current() {
    let root = TempRoot::new("checkpoint");
    let store = store(&root);
    assert_eq!(store.schema_version().expect("schema"), 12);
    store.checkpoint().expect("checkpoint");
    assert_eq!(store.schema_version().expect("schema after checkpoint"), 12);
}

#[test]
fn local_import_metadata_lists_and_is_removed_by_adoption() {
    let root = TempRoot::new("metadata");
    let store = store(&root);
    let bytes = b"library bytes";
    let id = content_id(bytes);
    let staged = stage(&store, "import-library.part", bytes);
    store
        .import_local_staged(&staged, &id, bytes.len() as u64, "import-library")
        .expect("import staged");

    store
        .record_local_import(&id, "../../Report.pdf")
        .expect("record display name");

    let listed = store.local_imports(None, 10).expect("list imports");
    assert_eq!(listed.len(), 1);
    assert_eq!(listed[0].content_id, id);
    assert_eq!(listed[0].display_name, ".._.._Report.pdf");
    assert_eq!(listed[0].size_bytes, bytes.len() as u64);
    assert_eq!(listed[0].state, ContentState::Verified);
    assert!(listed[0].imported_at > 0);
    assert_eq!(store.local_import_count().expect("count"), 1);

    // The cursor is exclusive and pages past the only entry.
    assert!(store.local_imports(Some(&id), 10).expect("next page").is_empty());

    // A publication adopting the bytes removes the pending library entry.
    store.adopt_local_import(&id, "pub-library-1").expect("adopt import");
    assert!(store.local_imports(None, 10).expect("list after adopt").is_empty());
    assert_eq!(store.local_import_count().expect("count after adopt"), 0);
    assert_eq!(
        store.content(&id).expect("content retained").state,
        ContentState::Verified
    );
}

#[test]
fn local_import_without_metadata_uses_a_generic_name() {
    let root = TempRoot::new("generic-name");
    let store = store(&root);
    let bytes = b"legacy import bytes";
    let id = content_id(bytes);
    let staged = stage(&store, "import-legacy.part", bytes);
    store
        .import_local_staged(&staged, &id, bytes.len() as u64, "import-legacy")
        .expect("import staged");

    let listed = store.local_imports(None, 10).expect("list imports");
    assert_eq!(listed.len(), 1);
    assert_eq!(listed[0].display_name, "Imported file");
}

#[test]
fn local_import_pages_by_content_id() {
    let root = TempRoot::new("paging");
    let store = store(&root);
    let mut ids = Vec::new();
    for index in 0..3 {
        let bytes = format!("paged bytes {index}");
        let id = content_id(bytes.as_bytes());
        let staged = stage(&store, &format!("import-{index}.part"), bytes.as_bytes());
        store
            .import_local_staged(&staged, &id, bytes.len() as u64, &format!("import-{index}"))
            .expect("import staged");
        store
            .record_local_import(&id, &format!("file-{index}.bin"))
            .expect("record name");
        ids.push(id);
    }
    ids.sort();

    let first = store.local_imports(None, 2).expect("first page");
    assert_eq!(first.len(), 2);
    assert_eq!(first[0].content_id, ids[0]);
    assert_eq!(first[1].content_id, ids[1]);

    let second = store.local_imports(Some(&first[1].content_id), 2).expect("second page");
    assert_eq!(second.len(), 1);
    assert_eq!(second[0].content_id, ids[2]);
}
