//! Android JNI bridge for JotLite.
//!
//! Wraps `jot-runtime` (`default-features = false`, zero WebView / zero Web Clipper HTTP server)
//! inside a lightweight multi-threaded Tokio runtime, providing:
//! - Crash-guarded JSON RPC dispatch (`nativeDispatch`)
//! - Local Vault Lock startup verification & exit sealing (`nativeIsVaultLocked`, `nativeUnlockVault`)
//! - Foreground-only sync lifecycle (`nativeSetForeground` — zero background battery drain when closed)
//! - On-demand single-attachment blob fetching (`ensure_resource_blob`, `get_resource_local_state`,
//!   `download_all_missing_blobs`) for JotLite Server, WebDAV, and E2EE
//! - Internal `:/<32-hex>` note/attachment & `[[WikiLink]]` target resolution (`resolve_internal_link`)
//! - Android-specific GitHub Release update checking (`check_android_updates`)
//! - Asynchronous event callbacks (`SyncProgress`, etc.) back to Kotlin via `JavaVM`

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::{Path, PathBuf};
use std::str::FromStr;
use std::sync::atomic::Ordering;
use std::sync::{Arc, Mutex, OnceLock};
use std::time::Duration;

use jni::objects::{GlobalRef, JClass, JObject, JString, JValue};
use jni::sys::{jboolean, jstring, JNI_FALSE, JNI_TRUE};
use jni::{JNIEnv, JavaVM};
use jot_core::{
    check_github_latest_release, CoreError, NetOptions, Store, SyncClient, WebDavSyncClient,
};
use jot_model::{JotId, NoteSort};
use jot_runtime::sync_service;
use jot_runtime::{
    is_vault_locked_dir, seal_vault_dir_with_key, unlock_vault_dir, EventSink, JotRuntime,
    NoopEventSink, RuntimeEvent,
};
use serde_json::{json, Value};
use zeroize::Zeroizing;

const KV_MOBILE_DEFAULTS_APPLIED: &str = "mobile_defaults_v1";

struct JniEventSink {
    jvm: JavaVM,
    callback: GlobalRef,
}

impl EventSink for JniEventSink {
    fn emit(&self, event: RuntimeEvent) {
        let Ok(payload) = serde_json::to_string(&event) else {
            return;
        };
        let Ok(mut env) = self.jvm.attach_current_thread() else {
            return;
        };
        let Ok(jstr) = env.new_string(&payload) else {
            return;
        };
        let _ = env.call_method(
            &self.callback,
            "onRuntimeEvent",
            "(Ljava/lang/String;)V",
            &[JValue::Object(&JObject::from(jstr))],
        );
        if env.exception_check().unwrap_or(false) {
            let _ = env.exception_clear();
        }
    }
}

pub struct MobileEngine {
    pub tokio_rt: tokio::runtime::Runtime,
    pub runtime: Arc<JotRuntime>,
}

static ENGINE: OnceLock<Mutex<Option<Arc<MobileEngine>>>> = OnceLock::new();

fn engine_slot() -> &'static Mutex<Option<Arc<MobileEngine>>> {
    ENGINE.get_or_init(|| Mutex::new(None))
}

fn ok_envelope(data: Value) -> String {
    json!({ "ok": true, "data": data }).to_string()
}

fn err_envelope(msg: impl Into<String>) -> String {
    json!({ "ok": false, "error": msg.into() }).to_string()
}

impl MobileEngine {
    pub fn open(data_dir: &Path, sink: Arc<dyn EventSink>) -> Result<Self, String> {
        if is_vault_locked_dir(data_dir) {
            return Err("VAULT_LOCKED".to_string());
        }

        let tokio_rt = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(2)
            .enable_all()
            .thread_name("jotlite-rt")
            .build()
            .map_err(|e| format!("初始化异步运行时失败: {e}"))?;

        let runtime = Arc::new(JotRuntime::open(data_dir, sink)?);

        // Apply mobile-first default (`on_demand` attachment download) once on fresh install.
        apply_mobile_defaults_once(&runtime.store);

        // Run one-shot startup trash & revision pruning without starting persistent background sync yet.
        {
            let store_m = runtime.store.clone();
            if let Ok(initial) = store_m.get_settings() {
                let trash_auto = initial.trash_auto_delete;
                let trash_ttl = initial.trash_ttl_days.max(1) as u64;
                let rev_enabled = initial.revision_enabled;
                let rev_ttl = initial.revision_ttl_days.max(1) as u64;
                tokio_rt.spawn_blocking(move || {
                    if trash_auto {
                        let _ = store_m.prune_trash(trash_ttl);
                    }
                    if rev_enabled {
                        let _ = store_m.prune_revisions(rev_ttl, 200);
                    }
                });
            }
        }

        Ok(Self { tokio_rt, runtime })
    }

    /// Enables or stops foreground sync activity.
    /// - `active = true`: starts foreground periodic + edit-debounced sync scheduler, and triggers
    ///   an immediate incremental sync if a sync target is configured.
    /// - `active = false`: cancels any in-flight sync and aborts all background tasks so zero timers run while backgrounded.
    pub fn set_foreground(&self, active: bool) {
        let rt = self.runtime.clone();
        self.tokio_rt.block_on(async move {
            if active {
                rt.sync_cancel.store(false, Ordering::SeqCst);
                rt.start_background_services();
                if is_sync_configured(&rt.store) {
                    let events = rt.events.clone();
                    let store = rt.store.clone();
                    let lock = rt.sync_lock.clone();
                    let cancel = rt.sync_cancel.clone();
                    tokio::spawn(async move {
                        let _ = sync_service::run_sync_once(&events, &store, &lock, &cancel).await;
                    });
                }
            } else {
                rt.sync_cancel.store(true, Ordering::SeqCst);
                rt.shutdown().await;
            }
        });
    }

    pub fn dispatch(&self, method: &str, params: Value) -> Result<Value, String> {
        let rt = self.runtime.clone();
        self.tokio_rt
            .block_on(async move { dispatch_mobile(&rt, method, params).await })
    }

    pub fn shutdown_and_take_seal_info(&self) -> Option<(PathBuf, Zeroizing<[u8; 32]>)> {
        let rt = self.runtime.clone();
        self.tokio_rt.block_on(async move {
            rt.sync_cancel.store(true, Ordering::SeqCst);
            rt.shutdown().await;
        });
        self.runtime.take_vault_seal_info()
    }
}

fn shutdown_and_seal_engine(eng: Arc<MobileEngine>) {
    let seal_info = eng.shutdown_and_take_seal_info();
    drop(eng);
    if let Some((data_dir, key)) = seal_info {
        let _ = seal_vault_dir_with_key(&data_dir, &key);
    }
}

fn apply_mobile_defaults_once(store: &Store) {
    if store
        .get_kv(KV_MOBILE_DEFAULTS_APPLIED)
        .ok()
        .flatten()
        .as_deref()
        == Some("1")
    {
        return;
    }
    if let Ok(mut settings) = store.get_settings() {
        if settings.sync_resource_download_mode == "always"
            && matches!(settings.effective_sync_target(), "" | "none")
        {
            settings.sync_resource_download_mode = "on_demand".to_string();
        }
        settings.clipper_enabled = false;
        let _ = store.set_settings(&settings);
    }
    let _ = store.set_kv(KV_MOBILE_DEFAULTS_APPLIED, "1");
}

fn is_sync_configured(store: &Store) -> bool {
    store
        .get_settings()
        .map(|s| match s.effective_sync_target() {
            "webdav" => !s.webdav_url.trim().is_empty(),
            "jot_server" => {
                !s.server_url.trim().is_empty()
                    && (!s.auth_token.trim().is_empty()
                        || (s.effective_server_auth_mode() == "password"
                            && !s.email.trim().is_empty()
                            && !s.server_password.is_empty()))
            }
            _ => false,
        })
        .unwrap_or(false)
}

async fn dispatch_mobile(rt: &JotRuntime, method: &str, params: Value) -> Result<Value, String> {
    match method {
        "get_resource_local_state" => {
            let id_str = req_str(&params, "id")?;
            let rid = JotId::from_str(id_str.trim()).map_err(|e| e.to_string())?;
            let res_opt = rt.store.get_resource(rid).map_err(|e| e.to_string())?;
            let path = rt.data_dir.join("resources").join(rid.to_hex());
            let cached = path.is_file();
            if let Some(res) = res_opt {
                Ok(json!({
                    "id": rid.to_hex(),
                    "exists_meta": true,
                    "cached": cached,
                    "path": path.to_string_lossy(),
                    "filename": res.filename,
                    "title": res.title,
                    "mime": res.mime,
                    "size": res.size,
                }))
            } else {
                Ok(json!({
                    "id": rid.to_hex(),
                    "exists_meta": false,
                    "cached": cached,
                    "path": path.to_string_lossy(),
                    "filename": "",
                    "title": "",
                    "mime": "",
                    "size": 0,
                }))
            }
        }
        "ensure_resource_blob" => {
            let id_str = req_str(&params, "id")?;
            let rid = JotId::from_str(id_str.trim()).map_err(|e| e.to_string())?;
            let path = rt.data_dir.join("resources").join(rid.to_hex());
            if !path.is_file() {
                fetch_single_blob_from_remote(&rt.store, rid).await?;
            }
            let res_opt = rt.store.get_resource(rid).map_err(|e| e.to_string())?;
            let cached = path.is_file();
            Ok(json!({
                "id": rid.to_hex(),
                "exists_meta": res_opt.is_some(),
                "cached": cached,
                "path": path.to_string_lossy(),
                "filename": res_opt.as_ref().map(|r| r.filename.as_str()).unwrap_or(""),
                "title": res_opt.as_ref().map(|r| r.title.as_str()).unwrap_or(""),
                "mime": res_opt.as_ref().map(|r| r.mime.as_str()).unwrap_or("application/octet-stream"),
                "size": res_opt.as_ref().map(|r| r.size).unwrap_or(0),
            }))
        }
        "download_all_missing_blobs" => {
            let resources = rt.store.list_resources().map_err(|e| e.to_string())?;
            let mut downloaded = 0usize;
            let mut skipped = 0usize;
            let mut failed = 0usize;
            for res in resources {
                if rt.store.has_resource_blob(res.id) {
                    skipped += 1;
                    continue;
                }
                match fetch_single_blob_from_remote(&rt.store, res.id).await {
                    Ok(true) => downloaded += 1,
                    Ok(false) => skipped += 1,
                    Err(_) => failed += 1,
                }
            }
            Ok(json!({
                "downloaded": downloaded,
                "already_cached": skipped,
                "failed": failed,
            }))
        }
        "resolve_internal_link" => {
            let raw_target = req_str(&params, "target")?;
            resolve_internal_link_target(rt, raw_target.trim())
        }
        "check_android_updates" => {
            let settings = rt.store.get_settings().unwrap_or_default();
            let net = NetOptions::from_settings(&settings);
            let current_ver = params
                .get("current_version")
                .and_then(Value::as_str)
                .filter(|s| !s.trim().is_empty())
                .unwrap_or(env!("CARGO_PKG_VERSION"));
            let base = check_github_latest_release("feimao999/jotlite-android", current_ver, &net)
                .await
                .map_err(|e| e.to_string())?;
            let (arm64_url, universal_url) = fetch_android_apk_asset_urls(&net)
                .await
                .unwrap_or((None, None));
            Ok(json!({
                "current_version": base.current_version,
                "latest_version": base.latest_version,
                "has_update": base.has_update,
                "release_url": base.release_url,
                "published_at": base.published_at,
                "body": base.body,
                "arm64_apk_url": arm64_url,
                "universal_apk_url": universal_url,
            }))
        }
        _ => rt.dispatch_json(method, params).await,
    }
}

fn resolve_internal_link_target(rt: &JotRuntime, raw: &str) -> Result<Value, String> {
    if let Some(wiki_raw) = raw.strip_prefix("wikilink:") {
        let base = wiki_raw
            .split('|')
            .next()
            .unwrap_or(wiki_raw)
            .split('#')
            .next()
            .unwrap_or(wiki_raw)
            .trim();
        if base.is_empty() {
            return Ok(json!({ "kind": "wikilink_missing", "title": "" }));
        }
        // Check if user wrote `[[<32-hex>]]`
        if let Ok(direct_id) = JotId::from_str(base) {
            if let Ok(Some(note)) = rt.store.get_note(direct_id) {
                if note.deleted_time.is_none() {
                    return Ok(json!({
                        "kind": "note",
                        "id": note.id.to_hex(),
                        "title": note.title,
                    }));
                }
            }
        }
        let notes = rt
            .store
            .list_notes(None, NoteSort::UpdatedDesc, 0, 50_000)
            .map_err(|e| e.to_string())?;
        let needle_lower = base.to_lowercase();
        let found = notes
            .iter()
            .find(|n| n.title.trim().to_lowercase() == needle_lower)
            .or_else(|| {
                notes
                    .iter()
                    .find(|n| n.title.to_lowercase().contains(&needle_lower))
            });
        return if let Some(hit) = found {
            Ok(json!({
                "kind": "note",
                "id": hit.id.to_hex(),
                "title": hit.title,
            }))
        } else {
            Ok(json!({
                "kind": "wikilink_missing",
                "title": base,
            }))
        };
    }

    let cleaned = raw
        .strip_prefix(":/")
        .or_else(|| raw.strip_prefix("jot://"))
        .unwrap_or(raw)
        .split('#')
        .next()
        .unwrap_or(raw)
        .trim();

    let Ok(jid) = JotId::from_str(cleaned) else {
        return Ok(json!({ "kind": "missing", "id": cleaned }));
    };

    if let Some(note) = rt.store.get_note(jid).map_err(|e| e.to_string())? {
        if note.deleted_time.is_none() {
            return Ok(json!({
                "kind": "note",
                "id": jid.to_hex(),
                "title": note.title,
            }));
        }
    }

    if let Some(res) = rt.store.get_resource(jid).map_err(|e| e.to_string())? {
        let path = rt.data_dir.join("resources").join(jid.to_hex());
        return Ok(json!({
            "kind": "resource",
            "id": jid.to_hex(),
            "title": res.title,
            "filename": res.filename,
            "mime": res.mime,
            "size": res.size,
            "cached": path.is_file(),
            "path": path.to_string_lossy(),
        }));
    }

    Ok(json!({
        "kind": "missing",
        "id": jid.to_hex(),
    }))
}

async fn fetch_single_blob_from_remote(store: &Store, id: JotId) -> Result<bool, String> {
    if store.has_resource_blob(id) {
        return Ok(true);
    }
    let settings = store.get_settings().map_err(|e| e.to_string())?;
    let net = NetOptions::from_settings(&settings);
    let raw_opt = match settings.effective_sync_target() {
        "webdav" => {
            if settings.webdav_url.trim().is_empty() {
                return Err("尚未配置 WebDAV 地址".to_string());
            }
            let client = WebDavSyncClient::new(
                &settings.webdav_url,
                &settings.webdav_username,
                &settings.webdav_password,
                net,
            )
            .map_err(|e| e.to_string())?;
            client.get_blob(id).await.map_err(|e| e.to_string())?
        }
        "jot_server" => {
            let server_url = settings.server_url.trim().to_string();
            if server_url.is_empty() {
                return Err("尚未配置同步服务器地址".to_string());
            }
            let can_auto_login = settings.effective_server_auth_mode() == "password"
                && !settings.email.trim().is_empty()
                && !settings.server_password.is_empty();
            let mut token = settings.auth_token.clone();
            if token.trim().is_empty() {
                if can_auto_login {
                    let sess = SyncClient::login_with_net_options(
                        &server_url,
                        settings.email.trim(),
                        &settings.server_password,
                        &net,
                    )
                    .await
                    .map_err(|e| e.to_string())?;
                    token = sess.token.clone();
                    if let Ok(mut latest) = store.get_settings() {
                        latest.auth_token = sess.token;
                        let _ = store.set_settings(&latest);
                    }
                } else {
                    return Err("尚未登录同步服务器".to_string());
                }
            }
            let client = SyncClient::with_net_options(&server_url, &token, net.clone())
                .map_err(|e| e.to_string())?;
            match client.get_blob(id).await {
                Ok(opt) => opt,
                Err(CoreError::Unauthorized) if can_auto_login => {
                    let sess = SyncClient::login_with_net_options(
                        &server_url,
                        settings.email.trim(),
                        &settings.server_password,
                        &net,
                    )
                    .await
                    .map_err(|e| e.to_string())?;
                    if let Ok(mut latest) = store.get_settings() {
                        latest.auth_token = sess.token.clone();
                        let _ = store.set_settings(&latest);
                    }
                    let retry = SyncClient::with_net_options(&server_url, &sess.token, net)
                        .map_err(|e| e.to_string())?;
                    retry.get_blob(id).await.map_err(|e| e.to_string())?
                }
                Err(e) => return Err(e.to_string()),
            }
        }
        _ => return Err("尚未配置同步服务器，无法下载远程附件".to_string()),
    };

    let Some(raw_bytes) = raw_opt else {
        return Ok(false);
    };
    let plain = store
        .decode_incoming_blob(id, raw_bytes, false)
        .map_err(|e| e.to_string())?;
    store
        .write_resource_blob(id, &plain)
        .map_err(|e| e.to_string())?;
    Ok(true)
}

async fn fetch_android_apk_asset_urls(
    net: &NetOptions,
) -> Result<(Option<String>, Option<String>), String> {
    let client = net.build_http_client().map_err(|e| e.to_string())?;
    let resp = client
        .get("https://api.github.com/repos/feimao999/jotlite-android/releases/latest")
        .header("User-Agent", "JotLite-Android")
        .header("Accept", "application/vnd.github+json")
        .timeout(Duration::from_secs(12))
        .send()
        .await
        .map_err(|e| e.to_string())?;
    if !resp.status().is_success() {
        return Ok((None, None));
    }
    let val: Value = resp.json().await.map_err(|e| e.to_string())?;
    let mut arm64_url = None;
    let mut universal_url = None;
    if let Some(assets) = val.get("assets").and_then(Value::as_array) {
        for asset in assets {
            let name = asset
                .get("name")
                .and_then(Value::as_str)
                .unwrap_or("")
                .to_ascii_lowercase();
            let dl = asset
                .get("browser_download_url")
                .and_then(Value::as_str)
                .map(ToString::to_string);
            if !name.ends_with(".apk") {
                continue;
            }
            if name.contains("arm64") {
                arm64_url = dl;
            } else if name.contains("universal") || universal_url.is_none() {
                universal_url = dl;
            }
        }
    }
    Ok((arm64_url, universal_url))
}

fn req_str(params: &Value, key: &str) -> Result<String, String> {
    params
        .get(key)
        .and_then(Value::as_str)
        .map(ToString::to_string)
        .ok_or_else(|| format!("缺少参数: {key}"))
}

fn to_jstring(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s)
        .map(|js| js.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

// ============================================================================
// JNI Entrypoints (`io.github.feimao999.jotlite.bridge.NativeBridge`)
// ============================================================================

#[no_mangle]
pub extern "system" fn Java_io_github_feimao999_jotlite_bridge_NativeBridge_nativeIsVaultLocked(
    mut env: JNIEnv,
    _class: JClass,
    data_dir: JString,
) -> jboolean {
    let locked = catch_unwind(AssertUnwindSafe(|| -> bool {
        let Ok(dir_str) = env.get_string(&data_dir) else {
            return false;
        };
        let path_str: String = dir_str.into();
        is_vault_locked_dir(Path::new(&path_str))
    }))
    .unwrap_or(false);
    if locked {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_io_github_feimao999_jotlite_bridge_NativeBridge_nativeUnlockVault(
    mut env: JNIEnv,
    _class: JClass,
    data_dir: JString,
    passphrase: JString,
) -> jstring {
    let outcome = catch_unwind(AssertUnwindSafe(|| -> Result<Value, String> {
        let dir_str: String = env
            .get_string(&data_dir)
            .map_err(|e| format!("无效的数据目录参数: {e}"))?
            .into();
        let pass_str: String = env
            .get_string(&passphrase)
            .map_err(|e| format!("无效的口令参数: {e}"))?
            .into();
        unlock_vault_dir(Path::new(&dir_str), &pass_str)?;
        Ok(json!({ "unlocked": true }))
    }));

    let resp = match outcome {
        Ok(Ok(val)) => ok_envelope(val),
        Ok(Err(e)) => err_envelope(e),
        Err(_) => err_envelope("解锁本地加密数据库时发生内部异常"),
    };
    to_jstring(&mut env, &resp)
}

#[no_mangle]
pub extern "system" fn Java_io_github_feimao999_jotlite_bridge_NativeBridge_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
    data_dir: JString,
    listener: JObject,
) -> jstring {
    let outcome = catch_unwind(AssertUnwindSafe(|| -> Result<Value, String> {
        let dir_str: String = env
            .get_string(&data_dir)
            .map_err(|e| format!("无效的数据目录参数: {e}"))?
            .into();

        let sink: Arc<dyn EventSink> = if listener.is_null() {
            Arc::new(NoopEventSink)
        } else {
            let jvm = env
                .get_java_vm()
                .map_err(|e| format!("获取 JavaVM 失败: {e}"))?;
            let global = env
                .new_global_ref(&listener)
                .map_err(|e| format!("创建事件回调引用失败: {e}"))?;
            Arc::new(JniEventSink {
                jvm,
                callback: global,
            })
        };

        let mut guard = engine_slot().lock().map_err(|_| "引擎锁异常".to_string())?;
        if let Some(old) = guard.take() {
            shutdown_and_seal_engine(old);
        }
        let engine = Arc::new(MobileEngine::open(Path::new(&dir_str), sink)?);
        *guard = Some(engine);
        Ok(json!({ "initialized": true, "data_dir": dir_str }))
    }));

    let resp = match outcome {
        Ok(Ok(val)) => ok_envelope(val),
        Ok(Err(e)) => err_envelope(e),
        Err(_) => err_envelope("Rust 核心初始化发生内部异常"),
    };
    to_jstring(&mut env, &resp)
}

#[no_mangle]
pub extern "system" fn Java_io_github_feimao999_jotlite_bridge_NativeBridge_nativeSetForeground(
    mut env: JNIEnv,
    _class: JClass,
    active: jboolean,
) -> jstring {
    let is_active = active == JNI_TRUE;
    let outcome = catch_unwind(AssertUnwindSafe(|| -> Result<Value, String> {
        let eng = engine_slot()
            .lock()
            .map_err(|_| "引擎锁异常".to_string())?
            .clone()
            .ok_or_else(|| "核心尚未初始化".to_string())?;
        eng.set_foreground(is_active);
        Ok(json!({ "foreground": is_active }))
    }));

    let resp = match outcome {
        Ok(Ok(val)) => ok_envelope(val),
        Ok(Err(e)) => err_envelope(e),
        Err(_) => err_envelope("切换前后台同步状态异常"),
    };
    to_jstring(&mut env, &resp)
}

#[no_mangle]
pub extern "system" fn Java_io_github_feimao999_jotlite_bridge_NativeBridge_nativeDispatch(
    mut env: JNIEnv,
    _class: JClass,
    method: JString,
    params_json: JString,
) -> jstring {
    let outcome = catch_unwind(AssertUnwindSafe(|| -> Result<Value, String> {
        let method_str: String = env
            .get_string(&method)
            .map_err(|e| format!("无效的方法名: {e}"))?
            .into();
        let params_str: String = env
            .get_string(&params_json)
            .map_err(|e| format!("无效的 JSON 参数: {e}"))?
            .into();
        let params: Value = if params_str.trim().is_empty() {
            Value::Null
        } else {
            serde_json::from_str(&params_str).map_err(|e| format!("JSON 参数解析失败: {e}"))?
        };
        let eng = engine_slot()
            .lock()
            .map_err(|_| "引擎锁异常".to_string())?
            .clone()
            .ok_or_else(|| "核心尚未初始化".to_string())?;
        eng.dispatch(&method_str, params)
    }));

    let resp = match outcome {
        Ok(Ok(val)) => ok_envelope(val),
        Ok(Err(e)) => err_envelope(e),
        Err(_) => err_envelope("执行命令时发生内部异常"),
    };
    to_jstring(&mut env, &resp)
}

#[no_mangle]
pub extern "system" fn Java_io_github_feimao999_jotlite_bridge_NativeBridge_nativeShutdown(
    _env: JNIEnv,
    _class: JClass,
) {
    let _ = catch_unwind(AssertUnwindSafe(|| {
        let taken = engine_slot().lock().ok().and_then(|mut guard| guard.take());
        if let Some(eng) = taken {
            shutdown_and_seal_engine(eng);
        }
    }));
}

#[cfg(test)]
mod tests {
    use super::*;
    use tempfile::tempdir;

    #[test]
    fn mobile_engine_v041_features_pin_svg_links_and_vault_lock() {
        let dir = tempdir().unwrap();
        let engine = Arc::new(MobileEngine::open(dir.path(), Arc::new(NoopEventSink)).unwrap());

        // Mobile default resource mode should be `on_demand` ("自动按需下载")
        let settings = engine.dispatch("get_settings", json!({})).unwrap();
        assert_eq!(
            settings["sync_resource_download_mode"].as_str(),
            Some("on_demand")
        );
        assert_eq!(settings["clipper_enabled"].as_bool(), Some(false));

        // Create notebook and note
        let folder = engine
            .dispatch("create_folder", json!({ "title": "Study Notes" }))
            .unwrap();
        let fid = folder["id"].as_str().unwrap().to_string();

        let note = engine
            .dispatch(
                "create_note",
                json!({
                    "parent_id": fid,
                    "title": "Sample Table Note",
                    "body": "| Term | Meaning |\n| --- | --- |\n| **Rust** | ==Systems== language |"
                }),
            )
            .unwrap();
        let nid = note["id"].as_str().unwrap().to_string();

        // Pin note parity (v0.4.0+)
        let pin_res = engine
            .dispatch("toggle_pin_note", json!({ "note_id": nid }))
            .unwrap();
        assert_eq!(pin_res["pinned"].as_bool(), Some(true));
        let listed = engine.dispatch("list_notes", json!({})).unwrap();
        assert_eq!(listed[0]["is_pinned"].as_bool(), Some(true));

        // Format-agnostic FTS search parity (v0.3.13+)
        let hits = engine
            .dispatch("search", json!({ "query": "Systems language" }))
            .unwrap();
        assert_eq!(hits.as_array().unwrap().len(), 1);
        assert_eq!(hits[0]["note_id"].as_str(), Some(nid.as_str()));

        // Attach non-image PDF resource and test `resolve_internal_link`
        let res = engine
            .dispatch(
                "attach_bytes",
                json!({
                    "filename": "spec.pdf",
                    "mime": "application/pdf",
                    "bytes": [37, 80, 68, 70]
                }),
            )
            .unwrap();
        let rid = res["id"].as_str().unwrap().to_string();

        let resolved_res = engine
            .dispatch(
                "resolve_internal_link",
                json!({ "target": format!(":/{rid}") }),
            )
            .unwrap();
        assert_eq!(resolved_res["kind"].as_str(), Some("resource"));
        assert_eq!(resolved_res["filename"].as_str(), Some("spec.pdf"));

        let resolved_note = engine
            .dispatch(
                "resolve_internal_link",
                json!({ "target": format!(":/{nid}") }),
            )
            .unwrap();
        assert_eq!(resolved_note["kind"].as_str(), Some("note"));

        let resolved_wiki = engine
            .dispatch(
                "resolve_internal_link",
                json!({ "target": "wikilink:Sample Table Note|Alias" }),
            )
            .unwrap();
        assert_eq!(resolved_wiki["kind"].as_str(), Some("note"));
        assert_eq!(resolved_wiki["id"].as_str(), Some(nid.as_str()));

        // Native pure-Rust math & Mermaid SVG rendering (v0.4.0+)
        let math_svg = engine
            .dispatch(
                "render_math_svg",
                json!({ "expr": "E = mc^2", "display": true, "fg": "#222222", "font_size": 16.0 }),
            )
            .unwrap();
        assert!(math_svg.as_str().unwrap().contains("<svg"));

        let mermaid_svg = engine
            .dispatch(
                "render_mermaid_svg",
                json!({ "source": "graph LR\n  A-->B", "dark": false }),
            )
            .unwrap();
        assert!(mermaid_svg.as_str().unwrap().contains("<svg"));

        // Foreground sync lifecycle toggle
        engine.set_foreground(true);
        engine.set_foreground(false);

        // Enable local Vault Lock, seal on shutdown, verify locked guard, unlock and reopen
        let vl = engine
            .dispatch(
                "enable_vault_lock",
                json!({ "passphrase": "mobile-vault-pass" }),
            )
            .unwrap();
        assert_eq!(vl["enabled"].as_bool(), Some(true));
        shutdown_and_seal_engine(engine);

        assert!(is_vault_locked_dir(dir.path()));
        assert_eq!(
            MobileEngine::open(dir.path(), Arc::new(NoopEventSink)).err(),
            Some("VAULT_LOCKED".to_string())
        );

        unlock_vault_dir(dir.path(), "mobile-vault-pass").unwrap();
        let reopened = Arc::new(MobileEngine::open(dir.path(), Arc::new(NoopEventSink)).unwrap());
        let check_note = reopened.dispatch("get_note", json!({ "id": nid })).unwrap();
        assert_eq!(check_note["title"].as_str(), Some("Sample Table Note"));
        shutdown_and_seal_engine(reopened);
    }
}
