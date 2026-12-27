//! "Start when you sign in", kept as a flag in the app folder.

use std::path::PathBuf;

fn file() -> PathBuf {
    crate::boot::folder("XDG_CONFIG_HOME", ".config").join("Skylight/autostart")
}

pub fn enabled() -> bool {
    file().exists()
}

pub fn set(on: bool) {
    let file = file();
    if on {
        if let Some(folder) = file.parent() {
            let _ = std::fs::create_dir_all(folder);
        }
        let _ = std::fs::write(file, "1");
    } else {
        let _ = std::fs::remove_file(file);
    }
    crate::android::hub::action(if on { "autostart:on" } else { "autostart:off" });
}
