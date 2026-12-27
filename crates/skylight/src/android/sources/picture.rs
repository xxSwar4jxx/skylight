//! Pictures through the `image` crate, and the Android file picker.

use super::Pixels;
use image::{DynamicImage, ImageDecoder, ImageReader};
use std::io::Cursor;
use std::path::PathBuf;
use std::time::{Duration, Instant};
use windows::core::{Error, Result};

/// Nothing to prepare here.
pub(super) fn ready(_: bool) {}

pub(super) fn ask(theme: bool) -> Result<PathBuf> {
    crate::android::hub::set_picture(None);
    crate::android::hub::action(if theme { "picture:theme" } else { "picture:ask" });
    let until = Instant::now() + Duration::from_secs(120);
    while Instant::now() < until {
        if let Some(path) = crate::android::hub::take_picture() {
            return Ok(path);
        }
        std::thread::sleep(Duration::from_millis(80));
    }
    Err(Error::new("nothing was chosen"))
}

/// No side of the result is longer than `side`.
pub(super) fn decode(bytes: &[u8], side: u32) -> Result<Pixels> {
    let mut decoder = ImageReader::new(Cursor::new(bytes)).with_guessed_format()?.into_decoder()?;
    let turn = decoder.orientation()?;
    let mut image = DynamicImage::from_decoder(decoder)?;
    if image.width().max(image.height()) > side {
        image = image.resize(side, side, image::imageops::FilterType::Triangle);
    }
    image.apply_orientation(turn);
    let image = image.into_rgba8();
    let size = image.dimensions();
    let mut pixels = image.into_raw();
    for p in pixels.as_chunks_mut::<4>().0 {
        let [r, g, b, a] = p.map(u16::from);
        let part = |v: u16| (v * a / 255) as u8;
        *p = [part(b), part(g), part(r), a as u8];
    }
    Ok((pixels, size))
}
