//! Local library RPC integration: streaming imports, durable listing, paging,
//! and restart behaviour.
//!
//! These tests exercise `store.list_imports` (0x0405) through the same CBOR
//! envelope path the platform shells use. They never publish, announce, or
//! contact a peer.

use std::fs;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};

use nexus_core::{CoreConfig, DomainCode, Engine, LogLevel, Response, decode_response};
use nexus_crypto::{CborLimits, Value, decode, to_hex};
use sha2::{Digest, Sha256};

const STORE_LIST_IMPORTS: u32 = 0x0405;
const MAX_CHUNK: usize = 1_048_576;

static COUNTER: AtomicU64 = AtomicU64::new(0);

struct TempRoot {
    path: PathBuf,
}

impl TempRoot {
    fn new(label: &str) -> Self {
        let sequence = COUNTER.fetch_add(1, Ordering::Relaxed);
        let path = std::env::temp_dir().join(format!("nexus-core-library-{label}-{}-{sequence}", std::process::id()));
        let _ = fs::remove_dir_all(&path);
        fs::create_dir_all(&path).expect("create test root");
        Self { path }
    }
}

impl Drop for TempRoot {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.path);
    }
}

fn config(root: &Path) -> CoreConfig {
    CoreConfig {
        data_root: root.to_path_buf(),
        app_version: "0.1.0-test".to_owned(),
        locale: "en".to_owned(),
        log_level: LogLevel::Info,
        network_enabled: false,
        dht_mode: nexus_core::DhtMode::Client,
        relay_fallback: false,
        relay_server: false,
        search_provider: false,
        quota_bytes: 1024 * 1024 * 1024,
        enable_test_methods: false,
    }
}

fn start(root: &Path, key: u8) -> Engine {
    let engine = Engine::create(config(root), &[key; 32]).expect("create engine");
    engine.start().expect("start engine");
    engine
}

fn params(entries: Vec<(&str, Value)>) -> Value {
    Value::Map(
        entries
            .into_iter()
            .map(|(key, value)| (Value::Text(key.to_owned()), value))
            .collect(),
    )
}

fn invoke(engine: &Engine, method_id: u32, parameters: Value) -> Response {
    let request = Value::Map(vec![
        (Value::Text("v".to_owned()), Value::Unsigned(1)),
        (Value::Text("params".to_owned()), parameters),
    ])
    .to_canonical_bytes()
    .expect("request CBOR");
    let response = engine.invoke(method_id, &request).expect("method invoke");
    decode_response(&response).expect("response envelope")
}

fn success(response: Response) -> Value {
    match response {
        Response::Success(value) => value,
        Response::Failure(error) => panic!("unexpected failure: {error:?}"),
    }
}

fn failure(response: Response) -> DomainCode {
    match response {
        Response::Success(value) => panic!("unexpected success: {value:?}"),
        Response::Failure(error) => error.code,
    }
}

fn map_get<'a>(value: &'a Value, key: &str) -> Option<&'a Value> {
    let Value::Map(entries) = value else {
        return None;
    };
    entries
        .iter()
        .find_map(|(candidate, value)| (candidate.as_text() == Some(key)).then_some(value))
}

fn text_field(value: &Value, key: &str) -> String {
    map_get(value, key)
        .and_then(Value::as_text)
        .unwrap_or_else(|| panic!("missing text field {key}"))
        .to_owned()
}

fn unsigned_field(value: &Value, key: &str) -> u64 {
    map_get(value, key)
        .and_then(Value::as_unsigned)
        .unwrap_or_else(|| panic!("missing unsigned field {key}"))
}

fn bool_field(value: &Value, key: &str) -> bool {
    map_get(value, key)
        .and_then(Value::as_bool)
        .unwrap_or_else(|| panic!("missing bool field {key}"))
}

fn imports(value: &Value) -> Vec<Value> {
    match map_get(value, "imports") {
        Some(Value::Array(entries)) => entries.clone(),
        other => panic!("missing imports array: {other:?}"),
    }
}

fn content_id(bytes: &[u8]) -> String {
    to_hex(Sha256::digest(bytes).as_slice())
}

fn import_file(engine: &Engine, name: &str, bytes: &[u8]) -> (String, Value) {
    let import_id = engine
        .import_begin(name, u64::try_from(bytes.len()).expect("size"))
        .expect("begin import");
    for chunk in bytes.chunks(MAX_CHUNK) {
        engine.import_write(import_id, chunk).expect("write import");
    }
    let summary = engine.import_finish(import_id).expect("finish import");
    let value = decode(&summary, CborLimits::new(4, 16, 4_096)).expect("import summary");
    (text_field(&value, "content_id"), value)
}

fn list(engine: &Engine, cursor: Option<&str>, limit: Option<u64>) -> Value {
    let mut entries = Vec::new();
    if let Some(cursor) = cursor {
        entries.push(("cursor", Value::Text(cursor.to_owned())));
    }
    if let Some(limit) = limit {
        entries.push(("limit", Value::Unsigned(limit)));
    }
    success(invoke(engine, STORE_LIST_IMPORTS, params(entries)))
}

#[test]
fn an_empty_library_lists_nothing() {
    let root = TempRoot::new("empty");
    let engine = start(&root.path, 7);

    let page = list(&engine, None, None);

    assert!(imports(&page).is_empty());
    assert_eq!(unsigned_field(&page, "total"), 0);
    assert!(matches!(map_get(&page, "next_cursor"), Some(Value::Null)));
}

#[test]
fn an_imported_file_appears_in_the_library() {
    let root = TempRoot::new("appears");
    let engine = start(&root.path, 7);
    let bytes = b"library integration bytes";

    let (id, summary) = import_file(&engine, "Report.pdf", bytes);
    assert!(!bool_field(&summary, "already_present"));
    assert_eq!(id, content_id(bytes));

    let page = list(&engine, None, None);
    let entries = imports(&page);
    assert_eq!(entries.len(), 1);
    assert_eq!(text_field(&entries[0], "content_id"), id);
    assert_eq!(text_field(&entries[0], "display_name"), "Report.pdf");
    assert_eq!(
        unsigned_field(&entries[0], "size_bytes"),
        u64::try_from(bytes.len()).expect("size")
    );
    assert!(unsigned_field(&entries[0], "imported_at_ms") > 0);
    assert!(bool_field(&entries[0], "verified"));
    assert_eq!(unsigned_field(&page, "total"), 1);
}

#[test]
fn reimporting_the_same_bytes_keeps_one_library_entry() {
    let root = TempRoot::new("duplicate");
    let engine = start(&root.path, 7);
    let bytes = b"duplicate library bytes";

    let (id, first) = import_file(&engine, "first.txt", bytes);
    assert!(!bool_field(&first, "already_present"));
    let (again, second) = import_file(&engine, "second.txt", bytes);
    assert_eq!(again, id);
    assert!(bool_field(&second, "already_present"));

    let entries = imports(&list(&engine, None, None));
    assert_eq!(entries.len(), 1);
    assert_eq!(text_field(&entries[0], "display_name"), "second.txt");
}

#[test]
fn the_library_pages_with_a_cursor() {
    let root = TempRoot::new("paging");
    let engine = start(&root.path, 7);
    let mut ids = Vec::new();
    for index in 0..3 {
        let bytes = format!("paged library bytes {index}");
        let (id, _) = import_file(&engine, &format!("file-{index}.bin"), bytes.as_bytes());
        ids.push(id);
    }
    ids.sort();

    let first = list(&engine, None, Some(2));
    let first_entries = imports(&first);
    assert_eq!(first_entries.len(), 2);
    assert_eq!(text_field(&first_entries[0], "content_id"), ids[0]);
    assert_eq!(text_field(&first_entries[1], "content_id"), ids[1]);
    let cursor = text_field(&first, "next_cursor");

    let second = list(&engine, Some(&cursor), Some(2));
    let second_entries = imports(&second);
    assert_eq!(second_entries.len(), 1);
    assert_eq!(text_field(&second_entries[0], "content_id"), ids[2]);
    assert!(matches!(map_get(&second, "next_cursor"), Some(Value::Null)));
    assert_eq!(unsigned_field(&second, "total"), 3);
}

#[test]
fn the_library_survives_a_restart() {
    let root = TempRoot::new("restart");
    let id = {
        let engine = start(&root.path, 7);
        let (id, _) = import_file(&engine, "kept.txt", b"kept across restart");
        engine.shutdown();
        id
    };

    let restarted = start(&root.path, 7);
    let entries = imports(&list(&restarted, None, None));
    assert_eq!(entries.len(), 1);
    assert_eq!(text_field(&entries[0], "content_id"), id);
    assert_eq!(text_field(&entries[0], "display_name"), "kept.txt");
    restarted.shutdown();
}

#[test]
fn an_out_of_range_limit_is_rejected() {
    let root = TempRoot::new("limit");
    let engine = start(&root.path, 7);

    assert_eq!(
        failure(invoke(
            &engine,
            STORE_LIST_IMPORTS,
            params(vec![("limit", Value::Unsigned(0))]),
        )),
        DomainCode::InvalidArgument
    );
    assert_eq!(
        failure(invoke(
            &engine,
            STORE_LIST_IMPORTS,
            params(vec![("limit", Value::Unsigned(101))]),
        )),
        DomainCode::InvalidArgument
    );
}

#[test]
fn an_invalid_cursor_is_rejected() {
    let root = TempRoot::new("cursor");
    let engine = start(&root.path, 7);

    assert_eq!(
        failure(invoke(
            &engine,
            STORE_LIST_IMPORTS,
            params(vec![("cursor", Value::Text("not-a-content-id".to_owned()))]),
        )),
        DomainCode::InvalidArgument
    );
    assert_eq!(
        failure(invoke(
            &engine,
            STORE_LIST_IMPORTS,
            params(vec![("cursor", Value::Unsigned(7))]),
        )),
        DomainCode::InvalidArgument
    );
}
