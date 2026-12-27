//! Now playing, as the Android media sessions report it.

use super::{accent, Art, Command, Player, Track};
use crate::android::hub;
use crate::sources::{post, Event};
use std::sync::mpsc::{channel, Sender};
use std::sync::Arc;
use std::time::Instant;
use windows::core::{Error, Result};

/// `side` and `icon` are the artwork and app icon sizes to decode, in pixels.
pub fn start(_side: u32, _icon: u32, _favourite: Option<String>) -> Sender<Command> {
    let (send, receive) = channel();
    crate::sources::work("media", move || {
        publish();
        while let Ok(command) = receive.recv() {
            act(command);
        }
    });
    send
}

fn act(command: Command) {
    match command {
        Command::Toggle | Command::ToggleIn(_) => hub::action("media:toggle"),
        Command::Next | Command::ShowNext => hub::action("media:next"),
        Command::Previous => hub::action("media:prev"),
        Command::Seek(seconds) => hub::action(format!("media:seek:{seconds}")),
        Command::Show(id) => hub::action(format!("launch:{id}")),
        Command::Favour(_) | Command::SetFavourite(_, _) | Command::Refresh(_, _) | Command::Sessions => publish(),
    }
}

/// Posts the session the shell last sent.
pub fn publish() {
    let now = hub::media();
    let track = now.live.then(|| {
        Box::new(Track {
            title: now.title.clone(),
            artist: now.artist.clone(),
            app: now.app.clone(),
            playing: now.playing,
            seekable: now.length > 0.0,
            length: now.length,
            position: now.position,
            at: Instant::now(),
            public: true,
            art: now.art.clone(),
        })
    });
    let players = if now.live {
        vec![Player {
            id: now.app.clone(),
            name: now.app.clone(),
            icon: None,
            title: now.title.clone(),
            playing: now.playing,
            shown: true,
            favourite: false,
        }]
    } else {
        vec![]
    };
    post(Event::Media(track, players, None, Default::default()));
}

/// Decodes at display size, cropped to a centred square.
pub fn decode(bytes: &[u8], side: u32) -> Result<Art> {
    use image::imageops::FilterType;
    let full = image::load_from_memory(bytes).map_err(Error::new)?;
    let square = full.resize_to_fill(side.max(1), side.max(1), FilterType::CatmullRom).into_rgba8();
    Ok(art(square.into_raw(), side.max(1), false))
}

/// Makes `Art` of square RGBA pixels.
pub fn art(mut pixels: Vec<u8>, side: u32, premultiplied: bool) -> Art {
    for p in pixels.chunks_exact_mut(4) {
        p.swap(0, 2);
        if !premultiplied {
            let a = p[3] as u32;
            for c in &mut p[..3] {
                *c = ((*c as u32 * a + 127) / 255) as u8;
            }
        }
    }
    let accent = accent(&pixels);
    Art { pixels, side, accent }
}

/// Artwork the shell already decoded, as a square of `side`.
pub fn from_rgba(pixels: Vec<u8>, width: u32, height: u32, side: u32) -> Option<Arc<Art>> {
    if width == 0 || height == 0 || pixels.len() < (width * height * 4) as usize {
        return None;
    }
    let mut img = image::RgbaImage::from_raw(width, height, pixels)?;
    if width != side || height != side {
        img = image::imageops::resize(&img, side, side, image::imageops::FilterType::Triangle);
    }
    Some(Arc::new(art(img.into_raw(), side, false)))
}
