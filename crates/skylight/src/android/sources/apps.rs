//! Installed Android apps, as the launcher and notice cards name them.

use super::{Browsers, Face};
use crate::android::hub;
use crate::sources::media::Art;
use std::sync::Arc;

/// Program file of a running process. Android apps are not looked up this way.
pub fn exe(pid: u32) -> Option<String> {
    (pid == std::process::id()).then(|| "skylight".into())
}

/// Name and icon of an app, from what the shell last sent.
pub(super) fn find(id: &str, path: Option<&str>, side: u32) -> Option<Face> {
    let key = path.unwrap_or(id);
    let name = hub::app_name(id).or_else(|| hub::app_name(key)).unwrap_or_else(|| plain(id));
    let icon = hub::app_icon_png(id).or_else(|| hub::app_icon_png(key)).and_then(|png| decode(&png, side)).map(Arc::new);
    Some(Face { name, icon })
}

impl Browsers {
    pub fn load() -> Self {
        Self(vec![])
    }
}

fn plain(id: &str) -> String {
    let name = id.rsplit(['.', '/']).next().unwrap_or(id);
    name.chars().take(1).flat_map(char::to_uppercase).chain(name.chars().skip(1)).collect()
}

/// Square premultiplied BGRA, cropped to the middle.
pub fn decode(bytes: &[u8], side: u32) -> Option<Art> {
    use image::imageops::FilterType;
    let full = image::load_from_memory(bytes).ok()?;
    let square = full.resize_to_fill(side.max(1), side.max(1), FilterType::Triangle).into_rgba8();
    let mut pixels = square.into_raw();
    for p in pixels.chunks_exact_mut(4) {
        p.swap(0, 2);
        let a = p[3] as u32;
        for c in &mut p[..3] {
            *c = ((*c as u32 * a + 127) / 255) as u8;
        }
    }
    let accent = crate::sources::media::accent(&pixels);
    Some(Art { pixels, side: side.max(1), accent })
}
