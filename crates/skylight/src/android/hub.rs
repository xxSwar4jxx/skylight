//! Shared state between the JNI shell and the engine thread.

use crate::sources::media::Art;
use crate::sources::notices::Notice;
use crate::views::due::{days, Repeat};
use std::collections::HashMap;
use std::sync::atomic::{AtomicBool, AtomicU32, Ordering::Relaxed};
use std::sync::{Arc, Mutex, OnceLock};

#[derive(Clone, Default)]
pub struct Frame {
    pub width: u16,
    pub height: u16,
    pub pixels: Vec<u8>,
    pub gen: u64,
}

#[derive(Clone, Default)]
pub struct MediaNow {
    pub title: String,
    pub artist: String,
    pub app: String,
    pub playing: bool,
    pub position: f64,
    pub length: f64,
    pub art: Option<Arc<Art>>,
    pub live: bool,
}

#[derive(Clone)]
pub struct AppEntry {
    pub id: String,
    pub name: String,
    pub icon: Vec<u8>,
}

pub enum Cmd {
    Pointer { settings: bool, kind: u8, x: f32, y: f32 },
    Wheel { settings: bool, delta: f32, sideways: bool },
    Text { settings: bool, unit: u16 },
    Key { settings: bool, key: u32 },
    OpenSettings,
    CloseSettings,
    Screen { width: i32, height: i32, density: f32 },
    SettingsView { width: i32, height: i32 },
    Back,
}

struct Inner {
    cmds: Vec<Cmd>,
    actions: Vec<String>,
    phone: Vec<String>,
    island: Frame,
    settings: Frame,
    hit: (i32, i32, i32, i32),
    shown: bool,
    media: MediaNow,
    apps: Vec<AppEntry>,
    icons: HashMap<String, Vec<u8>>,
    battery: Option<(bool, u8, bool)>,
    volume: f32,
    clipboard: String,
    calendar: Vec<(i32, u32, u32)>,
    screen: (i32, i32, f32),
    picture: Option<std::path::PathBuf>,
    wake: Option<Arc<dyn Fn() + Send + Sync>>,
}

impl Default for Inner {
    fn default() -> Self {
        Self {
            cmds: vec![],
            actions: vec![],
            phone: vec![],
            island: Frame::default(),
            settings: Frame::default(),
            hit: (0, 0, 0, 0),
            shown: true,
            media: MediaNow::default(),
            apps: vec![],
            icons: HashMap::new(),
            battery: None,
            volume: 0.5,
            clipboard: String::new(),
            calendar: vec![],
            screen: (1080, 2400, 2.0),
            picture: None,
            wake: None,
        }
    }
}

static HUB: OnceLock<Mutex<Inner>> = OnceLock::new();
static STARTED: AtomicBool = AtomicBool::new(false);
static TYPING: AtomicBool = AtomicBool::new(false);
static SETTINGS: AtomicBool = AtomicBool::new(false);
static PAUSED: AtomicBool = AtomicBool::new(false);
static OVERLAY: AtomicBool = AtomicBool::new(false);
static ISLAND: AtomicBool = AtomicBool::new(false);
static INSET_TOP: AtomicU32 = AtomicU32::new(0);
static INSET_BOTTOM: AtomicU32 = AtomicU32::new(0);
static VIEW_W: AtomicU32 = AtomicU32::new(0);
static VIEW_H: AtomicU32 = AtomicU32::new(0);
static UPDATE: Mutex<String> = Mutex::new(String::new());
static GEN: AtomicU32 = AtomicU32::new(1);

fn hub() -> &'static Mutex<Inner> {
    HUB.get_or_init(|| Mutex::new(Inner::default()))
}

pub fn started() -> bool {
    STARTED.load(Relaxed)
}

pub fn mark_started() {
    STARTED.store(true, Relaxed);
}

pub fn set_screen(width: i32, height: i32, density: f32) {
    let mut h = hub().lock().unwrap();
    h.screen = (width.max(1), height.max(1), density.max(0.5));
}

pub fn screen() -> (i32, i32, f32) {
    hub().lock().unwrap().screen
}

pub fn scale() -> f32 {
    let (w, _, density) = screen();
    // Cap software raster cost. The island card is 460 DIPs, so this still
    // fills a phone once the canvas is cropped to the screen.
    let card = ((w as f32) - 16.0 * density.min(2.0)) / 460.0;
    density.min(2.0).min(card.max(1.0)).clamp(1.0, 2.0)
}

pub fn portrait() -> bool {
    let (w, h, density) = screen();
    h > w || (w as f32) / density.max(0.5) < 640.0
}

/// Pixel size of the settings view. Falls back to the screen under the system bars.
pub fn settings_view() -> (i32, i32) {
    let w = VIEW_W.load(Relaxed) as i32;
    let h = VIEW_H.load(Relaxed) as i32;
    if w > 0 && h > 0 {
        return (w, h);
    }
    let (sw, sh, _) = screen();
    let top = INSET_TOP.load(Relaxed) as i32;
    let bottom = INSET_BOTTOM.load(Relaxed) as i32;
    (sw.max(320), (sh - top - bottom).max(480))
}

pub fn set_settings_view(width: i32, height: i32) {
    VIEW_W.store(width.max(1) as u32, Relaxed);
    VIEW_H.store(height.max(1) as u32, Relaxed);
}

/// Layout scale for settings dips. Matches the previous phone sizing so
/// controls stay finger-sized, while the raster itself can be cheaper.
fn settings_basis() -> f32 {
    scale().max(1.0)
}

/// Software raster scale for settings. Width stays at most 720 pixels so
/// tiny-skia stays cheap; Android scales the bitmap up uniformly.
pub fn settings_scale() -> f32 {
    let dips_w = settings_dips().0.max(1.0);
    settings_basis().min(720.0 / dips_w).max(0.85)
}

pub fn settings_dips() -> (f32, f32) {
    let (w, h) = settings_view();
    let s = settings_basis();
    ((w as f32 / s).max(320.0), (h as f32 / s).max(480.0))
}

pub fn set_insets(top: i32, bottom: i32) {
    INSET_TOP.store(top.max(0) as u32, Relaxed);
    INSET_BOTTOM.store(bottom.max(0) as u32, Relaxed);
}

pub fn set_phone(overlay: bool, island: bool) {
    OVERLAY.store(overlay, Relaxed);
    ISLAND.store(island, Relaxed);
}

pub fn overlay() -> bool {
    OVERLAY.load(Relaxed)
}

pub fn island_on() -> bool {
    ISLAND.load(Relaxed)
}

pub fn set_update_note(note: String) {
    *UPDATE.lock().unwrap() = note;
}

pub fn update_note() -> String {
    UPDATE.lock().unwrap().clone()
}

pub fn paused() -> bool {
    PAUSED.load(Relaxed)
}

pub fn set_paused(on: bool) {
    PAUSED.store(on, Relaxed);
    if !on {
        push(Cmd::Screen { width: screen().0, height: screen().1, density: screen().2 });
    }
}

pub fn push(cmd: Cmd) {
    let wake = {
        let mut h = hub().lock().unwrap();
        h.cmds.push(cmd);
        h.wake.clone()
    };
    if let Some(wake) = wake {
        wake();
    }
}

pub fn take_cmds() -> Vec<Cmd> {
    std::mem::take(&mut hub().lock().unwrap().cmds)
}

pub fn set_wake(wake: Arc<dyn Fn() + Send + Sync>) {
    hub().lock().unwrap().wake = Some(wake);
}

pub fn action(what: impl Into<String>) {
    let what = what.into();
    let mut h = hub().lock().unwrap();
    if what.starts_with("android:") {
        h.phone.push(what);
    } else {
        h.actions.push(what);
    }
}

pub fn take_phone() -> String {
    hub().lock().unwrap().phone.drain(..).collect::<Vec<_>>().join("\n")
}

pub fn take_actions() -> String {
    hub().lock().unwrap().actions.drain(..).collect::<Vec<_>>().join("\n")
}

pub fn paint(settings: bool, pixels: &[u8], width: u16, from: u16, to: u16, size: (u16, u16)) {
    let mut h = hub().lock().unwrap();
    let frame = if settings { &mut h.settings } else { &mut h.island };
    let need = size.0 as usize * size.1 as usize * 4;
    if frame.width != size.0 || frame.height != size.1 || frame.pixels.len() != need {
        frame.width = size.0;
        frame.height = size.1;
        frame.pixels = vec![0; need];
    }
    let row = width as usize * 4;
    let from = from as usize;
    let to = (to as usize).min(size.1 as usize);
    if to > from && pixels.len() >= to * row {
        let dest = from * row;
        let src = from * row;
        let len = (to - from) * row;
        if dest + len <= frame.pixels.len() && src + len <= pixels.len() {
            frame.pixels[dest..dest + len].copy_from_slice(&pixels[src..src + len]);
        }
    }
    frame.gen = GEN.fetch_add(1, Relaxed) as u64;
}

pub fn clear_settings() {
    let mut h = hub().lock().unwrap();
    h.settings = Frame::default();
    SETTINGS.store(false, Relaxed);
}

pub fn frame(settings: bool) -> Frame {
    let h = hub().lock().unwrap();
    if settings { h.settings.clone() } else { h.island.clone() }
}

pub fn with_pixels(settings: bool, f: impl FnOnce(u16, u16, &[u8])) {
    let h = hub().lock().unwrap();
    let frame = if settings { &h.settings } else { &h.island };
    f(frame.width, frame.height, &frame.pixels);
}

/// Size and generation without copying the pixels.
pub fn frame_meta(settings: bool) -> (u16, u16, u64) {
    let h = hub().lock().unwrap();
    let frame = if settings { &h.settings } else { &h.island };
    (frame.width, frame.height, frame.gen)
}

pub fn copy_frame(settings: bool, into: &mut [u8]) -> usize {
    let h = hub().lock().unwrap();
    let frame = if settings { &h.settings } else { &h.island };
    let n = frame.pixels.len().min(into.len());
    into[..n].copy_from_slice(&frame.pixels[..n]);
    n
}

pub fn set_hit(hit: (i32, i32, i32, i32)) {
    hub().lock().unwrap().hit = hit;
}

pub fn hit() -> (i32, i32, i32, i32) {
    hub().lock().unwrap().hit
}

pub fn set_shown(on: bool) {
    hub().lock().unwrap().shown = on;
}

pub fn shown() -> bool {
    hub().lock().unwrap().shown
}

pub fn set_typing(on: bool) {
    if TYPING.swap(on, Relaxed) != on {
        action(if on { "ime:show" } else { "ime:hide" });
    }
}

pub fn typing() -> bool {
    TYPING.load(Relaxed)
}

pub fn set_settings_open(on: bool) {
    SETTINGS.store(on, Relaxed);
}

pub fn settings_open() -> bool {
    SETTINGS.load(Relaxed)
}

pub fn set_media(now: MediaNow) {
    let same = {
        let mut h = hub().lock().unwrap();
        let mut now = now;
        if now.art.is_none() && h.media.title == now.title && h.media.artist == now.artist {
            now.art = h.media.art.clone();
        }
        let same = h.media.title == now.title
            && h.media.artist == now.artist
            && h.media.app == now.app
            && h.media.playing == now.playing
            && h.media.live == now.live
            && (h.media.position - now.position).abs() < 0.8
            && h.media.art.as_ref().map(|a| a.pixels.len()) == now.art.as_ref().map(|a| a.pixels.len());
        if !same {
            h.media = now;
        }
        same
    };
    if !same {
        crate::sources::media::publish();
    }
}

pub fn media() -> MediaNow {
    hub().lock().unwrap().media.clone()
}

pub fn set_apps(apps: Vec<AppEntry>) {
    let mut h = hub().lock().unwrap();
    h.icons.clear();
    for app in &apps {
        if !app.icon.is_empty() {
            h.icons.insert(app.id.clone(), app.icon.clone());
        }
    }
    h.apps = apps;
}

pub fn apps() -> Vec<AppEntry> {
    hub().lock().unwrap().apps.clone()
}

pub fn app_name(id: &str) -> Option<String> {
    hub().lock().unwrap().apps.iter().find(|a| a.id == id).map(|a| a.name.clone())
}

pub fn app_icon_png(id: &str) -> Option<Vec<u8>> {
    hub().lock().unwrap().icons.get(id).cloned()
}

pub fn set_battery(plugged: bool, percent: u8, saver: bool) {
    let reading = (plugged, percent.min(100), saver);
    let changed = {
        let mut h = hub().lock().unwrap();
        let changed = h.battery != Some(reading);
        h.battery = Some(reading);
        changed
    };
    if changed {
        crate::sources::post(crate::sources::Event::Desktop(crate::sources::Desktop::Power));
    }
}

pub fn battery() -> Option<(bool, u8, bool)> {
    hub().lock().unwrap().battery
}

pub fn set_volume(level: f32) {
    hub().lock().unwrap().volume = level.clamp(0.0, 1.0);
    crate::sources::post(crate::sources::Event::Volume);
}

pub fn set_volume_local(level: f32) {
    hub().lock().unwrap().volume = level.clamp(0.0, 1.0);
}

pub fn volume() -> f32 {
    hub().lock().unwrap().volume
}

pub fn set_clipboard(text: String) {
    hub().lock().unwrap().clipboard = text;
}

pub fn clipboard() -> String {
    hub().lock().unwrap().clipboard.clone()
}

pub fn set_calendar(marks: Vec<(i32, u32, u32)>) {
    hub().lock().unwrap().calendar = marks;
}

pub fn calendar_marks() -> Vec<(i64, Repeat)> {
    hub()
        .lock()
        .unwrap()
        .calendar
        .iter()
        .map(|&(y, m, d)| (days(y, m, d), Repeat::Once))
        .collect()
}

pub fn post_notice(id: String, title: String, body: String, icon: Option<Art>) {
    crate::sources::post(crate::sources::Event::Notice(Box::new(Notice {
        id,
        title,
        body,
        icon,
        round: false,
    })));
}

pub fn post_device(name: String, on: bool, percent: Option<u8>) {
    crate::sources::bluetooth::note(name, on, percent);
}

pub fn post_shelf(text: String) {
    if text.trim().is_empty() {
        return;
    }
    let thing = if text.starts_with("https://") || text.starts_with("http://") {
        crate::sources::shelf::Thing::Link { url: text.clone(), title: text }
    } else {
        crate::sources::shelf::Thing::Text(text)
    };
    crate::sources::post(crate::sources::Event::Shelf(crate::sources::shelf::News::Dropped(vec![thing])));
}

pub fn set_picture(path: Option<std::path::PathBuf>) {
    hub().lock().unwrap().picture = path;
}

pub fn take_picture() -> Option<std::path::PathBuf> {
    hub().lock().unwrap().picture.take()
}
