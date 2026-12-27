//! The apps that are installed, as the Android package manager listed them.

use super::App;
use crate::android::hub;
use crate::sources::media::Art;
use crate::sources::shelf::Thumb;

pub fn ready() {}

pub fn all() -> Vec<App> {
    hub::apps().into_iter().map(|a| App { name: a.name, id: a.id.clone(), icon: a.id }).collect()
}

pub fn icon(what: &str, side: u32) -> Option<Thumb> {
    let png = hub::app_icon_png(what)?;
    decode(&png, side).map(|art| (art.pixels, art.side))
}

fn decode(bytes: &[u8], side: u32) -> Option<Art> {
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
