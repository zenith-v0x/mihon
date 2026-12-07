//! JNI bridge: app.cfsolve.Native.clear(profilePath, url) -> JSON string.
use cfsolve::{Browser, Options};
use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use std::sync::OnceLock;
use tokio::runtime::Runtime;

fn runtime() -> &'static Runtime {
    static RT: OnceLock<Runtime> = OnceLock::new();
    RT.get_or_init(|| Runtime::new().expect("tokio runtime"))
}

fn clear(profile: &str, url: &str) -> Result<serde_json::Value, String> {
    let browser = Browser::read(profile).map_err(|e| e.to_string())?;
    let url: cfsolve::Url = url.parse().map_err(|e: url_parse::Error| e.to_string())?;
    let cleared = runtime()
        .block_on(browser.clear(&url, &Options::default()))
        .map_err(|e| e.to_string())?;
    let cookies: Vec<String> = cleared
        .cookies
        .iter()
        .map(|c| format!("{}={}", c.name(), c.value()))
        .collect();
    Ok(serde_json::json!({ "ok": true, "cookies": cookies }))
}

mod url_parse {
    pub use cfsolve::Url as _Unused;
    pub type Error = <cfsolve::Url as std::str::FromStr>::Err;
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_cfsolve_Native_clear<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    profile: JString<'l>,
    url: JString<'l>,
) -> jstring {
    let profile: String = env.get_string(&profile).map(Into::into).unwrap_or_default();
    let url: String = env.get_string(&url).map(Into::into).unwrap_or_default();
    let result = std::panic::catch_unwind(|| clear(&profile, &url))
        .unwrap_or_else(|_| Err("panic in solver".into()));
    let json = match result {
        Ok(v) => v,
        Err(e) => serde_json::json!({ "ok": false, "error": e }),
    };
    env.new_string(json.to_string())
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}
