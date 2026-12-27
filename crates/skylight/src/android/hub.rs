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
}

struct Inner {
    cmds: Vec<Cmd>,
    actions: Vec<String>,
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
    let (w, h, density) = screen();
    let by_width = w as f32 / 820.0;
    let by_settings = h as f32 / 600.0;
    density.min(by_width).min(by_settings).clamp(0.5, 4.0)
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
    hub().lock().unwrap().actions.push(what.into());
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
    hub().lock().unwrap().media = now;
    crate::sources::media::publish();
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
