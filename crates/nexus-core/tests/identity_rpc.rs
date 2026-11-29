//! Identity RPC integration: create, status, restart, and lock behaviour.
//!
//! These tests exercise the documented `identity.create` and `identity.status`
//! methods through the same CBOR envelope path the platform shells use. They do
//! not start a network or claim that a profile was published.

use std::fs;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};

use nexus_core::{CoreConfig, DomainCode, Engine, LogLevel, Response, decode_response};
use nexus_crypto::Value;

const IDENTITY_CREATE: u32 = 0x0201;
const IDENTITY_STATUS: u32 = 0x0202;
const PROFILE_GET_LOCAL: u32 = 0x0301;

static COUNTER: AtomicU64 = AtomicU64::new(0);

struct TempRoot {
    path: PathBuf,
}

impl TempRoot {
    fn new(label: &str) -> Self {
        let sequence = COUNTER.fetch_add(1, Ordering::Relaxed);
        let path = std::env::temp_dir().join(format!("nexus-core-identity-{label}-{}-{sequence}", std::process::id()));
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

fn bool_field(value: &Value, key: &str) -> bool {
    map_get(value, key)
        .and_then(Value::as_bool)
        .unwrap_or_else(|| panic!("missing bool field {key}"))
}

fn unsigned_field(value: &Value, key: &str) -> u64 {
    map_get(value, key)
        .and_then(Value::as_unsigned)
        .unwrap_or_else(|| panic!("missing unsigned field {key}"))
}

#[test]
fn status_is_absent_before_identity_creation() {
    let root = TempRoot::new("absent");
    let engine = start(&root.path, 7);

    let status = success(invoke(&engine, IDENTITY_STATUS, Value::Map(Vec::new())));

    assert_eq!(text_field(&status, "state"), "absent");
    assert!(map_get(&status, "identity_id").is_none());
}

#[test]
fn create_returns_a_ready_identity_and_saves_a_draft_profile() {
    let root = TempRoot::new("create");
    let engine = start(&root.path, 7);

    let created = success(invoke(
        &engine,
        IDENTITY_CREATE,
        params(vec![("display_name", Value::Text("Ada Lovelace".to_owned()))]),
    ));

    let identity_id = text_field(&created, "identity_id");
    assert!(identity_id.starts_with("nx1"), "identity ID: {identity_id}");
    assert!(unsigned_field(&created, "created_at_ms") > 0);
    assert!(bool_field(&created, "backup_warning"));
    assert!(bool_field(&created, "profile_saved"));
    assert_eq!(unsigned_field(&created, "key_format_version"), 1);

    let status = success(invoke(&engine, IDENTITY_STATUS, Value::Map(Vec::new())));
    assert_eq!(text_field(&status, "state"), "ready");
    assert_eq!(text_field(&status, "identity_id"), identity_id);
    assert_eq!(unsigned_field(&status, "key_format_version"), 1);

    let local = success(invoke(&engine, PROFILE_GET_LOCAL, Value::Map(Vec::new())));
    assert!(bool_field(&local, "has_profile"));
    let profile = map_get(&local, "profile").expect("profile map");
    assert_eq!(text_field(profile, "state"), "draft");
    assert_eq!(text_field(profile, "display_name"), "Ada Lovelace");
}

#[test]
fn create_without_a_display_name_skips_the_profile_draft() {
    let root = TempRoot::new("no-name");
    let engine = start(&root.path, 7);

    let created = success(invoke(&engine, IDENTITY_CREATE, Value::Map(Vec::new())));

    assert!(!bool_field(&created, "profile_saved"));
    let local = success(invoke(&engine, PROFILE_GET_LOCAL, Value::Map(Vec::new())));
    assert!(!bool_field(&local, "has_profile"));
}

#[test]
fn create_rejects_a_non_text_display_name() {
    let root = TempRoot::new("bad-name");
    let engine = start(&root.path, 7);

    assert_eq!(
        failure(invoke(
            &engine,
            IDENTITY_CREATE,
            params(vec![("display_name", Value::Unsigned(7))]),
        )),
        DomainCode::InvalidArgument
    );
    let status = success(invoke(&engine, IDENTITY_STATUS, Value::Map(Vec::new())));
    assert_eq!(text_field(&status, "state"), "absent");
}

#[test]
fn creating_twice_is_a_conflict() {
    let root = TempRoot::new("conflict");
    let engine = start(&root.path, 7);
    success(invoke(&engine, IDENTITY_CREATE, Value::Map(Vec::new())));

    assert_eq!(
        failure(invoke(&engine, IDENTITY_CREATE, Value::Map(Vec::new()))),
        DomainCode::Conflict
    );
}

#[test]
fn identity_survives_a_restart_with_the_same_secret() {
    let root = TempRoot::new("restart");
    let identity_id = {
        let first = start(&root.path, 7);
        let created = success(invoke(&first, IDENTITY_CREATE, Value::Map(Vec::new())));
        first.shutdown();
        text_field(&created, "identity_id")
    };

    let restarted = start(&root.path, 7);
    let status = success(invoke(&restarted, IDENTITY_STATUS, Value::Map(Vec::new())));

    assert_eq!(text_field(&status, "state"), "ready");
    assert_eq!(text_field(&status, "identity_id"), identity_id);
    restarted.shutdown();
}

#[test]
fn a_different_local_secret_reports_a_locked_identity() {
    let root = TempRoot::new("locked");
    {
        let first = start(&root.path, 7);
        success(invoke(&first, IDENTITY_CREATE, Value::Map(Vec::new())));
        first.shutdown();
    }

    let second = start(&root.path, 8);
    let status = success(invoke(&second, IDENTITY_STATUS, Value::Map(Vec::new())));

    assert_eq!(text_field(&status, "state"), "locked");
    assert_eq!(text_field(&status, "reason"), "identity_locked");
    assert_eq!(
        failure(invoke(&second, IDENTITY_CREATE, Value::Map(Vec::new()))),
        DomainCode::Locked
    );
    second.shutdown();
}
