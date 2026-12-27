//! The Android shell installs a newer APK. This only names the package.

use crate::boot;
use sha2::{Digest, Sha256};
use std::fs;
use std::io::{Read, Result};
use std::path::{Path, PathBuf};

pub const SETUP: &str = "skylight-android-release.apk";

/// The Kotlin updater looks at GitHub Releases. The Rust tar installer does not run here.
pub fn installed() -> bool {
    false
}

pub fn folder() -> PathBuf {
    boot::folder("XDG_CACHE_HOME", ".cache").join("Skylight/update")
}

pub fn sum(file: &Path) -> Result<String> {
    let mut file = fs::File::open(file)?;
    let mut part = vec![0u8; 64 << 10];
    let mut hash = Sha256::new();
    loop {
        let read = file.read(&mut part)?;
        if read == 0 {
            return Ok(hash.finalize().iter().map(|b| format!("{b:02x}")).collect());
        }
        hash.update(&part[..read]);
    }
}

pub fn run(package: &Path, _version: super::Version) -> Result<()> {
    crate::android::hub::action(format!("install:{}", package.display()));
    Ok(())
}
