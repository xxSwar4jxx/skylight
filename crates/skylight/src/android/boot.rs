//! Starting the engine inside the Android app. Settings live in the app folder.

use crate::app;
use std::path::PathBuf;
use windows::core::Result;

/// One of the user's folders: as `name` says, or in its usual place.
pub fn folder(name: &str, usual: &str) -> PathBuf {
    let set = std::env::var_os(name).map(PathBuf::from).filter(|p| p.is_absolute());
    set.unwrap_or_else(|| PathBuf::from(std::env::var_os("HOME").unwrap_or_default()).join(usual))
}

/// The listening socket, for the thread that serves it. Android has no hook program.
pub fn socket() -> Option<std::os::unix::net::UnixListener> {
    None
}

pub fn asked_to_quit() -> bool {
    false
}

pub fn command(_: &[u8]) -> bool {
    false
}

pub fn main() -> Result<()> {
    crate::config::adopt();
    app::run()
}

/// Points config and language at the app's own folder, then runs the island.
pub fn prepare(files: &str, locale: &str) {
    let home = PathBuf::from(files);
    let _ = std::fs::create_dir_all(home.join(".config"));
    let _ = std::fs::create_dir_all(home.join(".local/share"));
    let _ = std::fs::create_dir_all(home.join(".cache"));
    unsafe {
        std::env::set_var("HOME", &home);
        std::env::set_var("XDG_CONFIG_HOME", home.join(".config"));
        std::env::set_var("XDG_DATA_HOME", home.join(".local/share"));
        std::env::set_var("XDG_CACHE_HOME", home.join(".cache"));
        std::env::set_var("XDG_RUNTIME_DIR", home.join(".cache"));
        if !locale.is_empty() {
            std::env::set_var("LANG", locale);
            std::env::set_var("LC_ALL", locale);
        }
    }
}
