//! The loop that takes touches, timers and news, and publishes frames.

use super::{with, App, Timer};
use crate::android::hub::{self, Cmd};
use crate::boot;
use crate::settings::ESCAPE;
use crate::sources::Desktop;
use crate::window::{Windows, CANVAS};
use std::cell::{Cell, RefCell};
use std::collections::HashMap;
use std::io::{Read, Write};
use std::os::fd::AsRawFd;
use std::os::unix::net::UnixStream;
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};
use std::sync::Arc;
use std::time::{Duration, Instant};
use tiny_skia::Pixmap;
use windows::core::{Error, Result};
use windows::Foundation::Numerics::Vector3;
use windows::UI::Composition::{Compositor, ContainerVisual};

pub(super) const FONTS: [(&str, Option<&str>); 5] = [
    ("Inter", None),
    ("Noto Sans", Some("Noto Sans")),
    ("Roboto", Some("Roboto")),
    ("Serif", Some("Noto Serif")),
    ("Mono", Some("Droid Sans Mono")),
];
pub(super) const STARTUP: &str = "Start when you sign in";
pub(super) const LIKE_SYSTEM: &str = "Like the system";
pub(super) const UNANIMATED: &str = "Animations are switched off in the system settings";
const STILL: u32 = 60;

static QUIT: AtomicBool = AtomicBool::new(false);

thread_local! {
    static POINTER: Cell<Option<(i32, i32)>> = const { Cell::new(None) };
    static BUTTON: Cell<(bool, bool)> = const { Cell::new((false, false)) };
}

pub(super) struct Before;

pub(super) struct Host {
    c: Compositor,
    root: RefCell<Option<ContainerVisual>>,
    top: Cell<f32>,
    gone: Cell<bool>,
    timers: RefCell<HashMap<usize, (Duration, Instant)>>,
    news: UnixStream,
    wake: Arc<UnixStream>,
}

impl Host {
    pub(super) fn show(&self, root: &ContainerVisual) -> Result<()> {
        *self.root.borrow_mut() = Some(root.clone());
        Ok(())
    }

    fn settle(&self, top: f32) {
        if self.top.replace(top) != top {
            if let Some(root) = self.root.borrow().as_ref() {
                let _ = root.SetOffset(Vector3 { x: 0.0, y: top, z: 0.0 });
            }
        }
    }

    pub(super) fn waker(&self, _: &Windows) -> Box<dyn Fn() + Send + Sync> {
        let wake = self.wake.clone();
        Box::new(move || {
            let _ = (&*wake).write(&[1]);
        })
    }
}

pub(super) fn open() -> Result<(Windows, Compositor, Host)> {
    let windows = Windows::create()?;
    let compositor = Compositor::new()?;
    let (news, wake) = UnixStream::pair()?;
    news.set_nonblocking(true)?;
    wake.set_nonblocking(true)?;
    let host = Host {
        c: compositor.clone(),
        root: RefCell::new(None),
        top: Cell::new(0.0),
        gone: Cell::new(false),
        timers: RefCell::default(),
        news,
        wake: Arc::new(wake),
    };
    let wake = host.wake.clone();
    hub::set_wake(Arc::new(move || {
        let _ = (&*wake).write(&[1]);
    }));
    Ok((windows, compositor, host))
}

pub(super) fn quit() {
    QUIT.store(true, Relaxed);
}

pub(super) fn settings_proc() {}

pub(super) fn pointer() -> Option<(i32, i32)> {
    POINTER.get()
}

pub(super) fn let_go() {
    BUTTON.set((false, false));
}

pub(super) fn clicked() -> bool {
    let (down, was) = BUTTON.get();
    BUTTON.set((down, false));
    down || was
}

pub(super) fn watch_leave(_: &Windows) -> Result<()> {
    Ok(())
}

pub(super) fn touchpad_flipped() -> bool {
    true
}

pub(super) fn animations_on() -> bool {
    true
}

impl App {
    pub(super) fn start(&self, timer: Timer, after: Duration) {
        self.host.timers.borrow_mut().insert(timer as usize, (after, Instant::now() + after));
    }

    pub(super) fn stop(&self, timer: Timer) {
        self.host.timers.borrow_mut().remove(&(timer as usize));
    }

    pub(super) fn follow_keys(&mut self) {
        let typing = self.typing() || self.settings.as_ref().is_some_and(|s| s.writing());
        hub::set_typing(typing);
        if typing && self.keys.is_none() {
            self.keys = Some(Before);
        } else if !typing && self.keys.take().is_some() {
            let _ = self.unfocused();
        }
    }

    pub(super) fn desktop(&mut self, news: Desktop) -> Result<()> {
        match news {
            Desktop::Key(id) => self.key(id),
            Desktop::Again => self.open_settings(crate::views::menu::Page::Look),
            Desktop::Power => self.powered(),
            Desktop::Windows => Ok(()),
        }
    }

    pub(super) fn cursor(&self) -> Option<(f32, f32)> {
        let (x, y) = self.inside(POINTER.get()?)?;
        Some((x as f32 / self.ui.scale, y as f32 / self.ui.scale))
    }

    fn inside(&self, (x, y): (i32, i32)) -> Option<(i32, i32)> {
        let size = self.windows.size();
        (x >= 0 && x < size.0 as i32 && y >= 0 && y < size.1 as i32).then_some((x, y))
    }

    fn at(&self, (x, y): (f32, f32)) -> (f32, f32) {
        (x / self.ui.scale - self.start_x, y / self.ui.scale - self.windows.top())
    }

    fn draw(&mut self, screens: &mut Screens) -> Result<()> {
        let c = &self.host.c;
        self.host.settle(self.windows.px(self.windows.top()) as f32);
        screens.moving = c.advance();
        let island = &mut screens.island;
        let size = self.windows.size();
        match self.host.root.borrow().as_ref() {
            Some(root) if self.windows.shown() => {
                if island.stale(size, c.version(root)) {
                    island.draw(c, root, size, |p, from, to| self.windows.present(p, size.0, from, to))?;
                }
            }
            _ => island.same = island.same.saturating_add(1),
        }
        match &self.settings {
            Some(s) => {
                let f = &s.frame;
                if screens.settings.stale(f.size, c.version(&f.root)) {
                    screens.settings.draw(c, &f.root, f.size, |p, from, to| f.present(p, f.size.0, from, to))?;
                }
            }
            None if screens.settings.size != (0, 0) => {
                screens.settings = Screen::new()?;
                crate::thrift::rest();
            }
            None => {}
        }
        screens.drawn = c.clock();
        Ok(())
    }

    fn pace(&self, screens: &Screens, frame: Duration) -> u32 {
        let calm = (Duration::from_millis(33).as_secs_f32() / frame.as_secs_f32()).round().max(1.0) as u32;
        match (screens.island.same.min(screens.settings.same) > STILL, self.host.c.lively()) {
            (true, _) if screens.drawn == self.host.c.clock() => 6,
            (_, false) => calm,
            _ => 1,
        }
    }
}

struct Screens {
    island: Screen,
    settings: Screen,
    moving: bool,
    drawn: u64,
}

struct Screen {
    picture: Pixmap,
    sent: Vec<u8>,
    size: (u16, u16),
    again: bool,
    same: u32,
    version: u64,
    lit: usize,
}

impl Screen {
    fn new() -> Result<Self> {
        let picture = Pixmap::new(1, 1).ok_or_else(|| Error::new("no memory"))?;
        Ok(Self { picture, sent: vec![], size: (0, 0), again: true, same: STILL + 1, version: 0, lit: 0 })
    }

    fn stale(&mut self, size: (u16, u16), version: u64) -> bool {
        let new = std::mem::replace(&mut self.version, version) != version;
        self.same = if new { 0 } else { self.same.saturating_add(1) };
        new || self.again || self.size != size
    }

    fn draw(
        &mut self, c: &Compositor, root: &ContainerVisual, size: (u16, u16), send: impl FnOnce(&[u8], u16, u16) -> Result<()>,
    ) -> Result<()> {
        let (width, height) = size;
        if self.size != size {
            self.sent = vec![0; width as usize * height as usize * 4];
            self.size = size;
            self.again = true;
        }
        let row = width as usize * 4;
        const AIR: usize = 24;
        let full = height as usize;
        let mut rows = if self.again { full } else { (self.lit + AIR).next_multiple_of(64).min(full) };
        loop {
            if (self.picture.width(), self.picture.height()) != (width.into(), rows as u32) {
                let new = Pixmap::new(width.into(), rows as u32);
                self.picture = new.ok_or_else(|| Error::new("window too large"))?;
            } else {
                self.picture.fill(tiny_skia::Color::TRANSPARENT);
            }
            c.render(root, &mut self.picture);
            let last = self.picture.data().chunks_exact(row).rposition(|r| r.iter().any(|v| *v != 0));
            self.lit = last.map_or(0, |l| l + 1);
            if rows == full || self.lit < rows {
                break;
            }
            rows = full;
        }
        for p in self.picture.data_mut().chunks_exact_mut(4) {
            p.swap(0, 2);
        }
        let new = self.picture.data();
        let differs = |y: &usize| new[y * row..][..row] != self.sent[y * row..][..row];
        let span = if self.again {
            Some((0, rows - 1))
        } else {
            let first = (0..rows).find(differs);
            first.map(|a| (a, (0..rows).rfind(differs).unwrap_or(a)))
        };
        self.again = false;
        if let Some((from, to)) = span {
            send(new, from as u16, to as u16 + 1)?;
            self.sent[from * row..(to + 1) * row].copy_from_slice(&new[from * row..(to + 1) * row]);
        }
        Ok(())
    }
}

fn report(done: Option<Result<()>>) {
    if let Some(Err(_e)) = done {
        #[cfg(debug_assertions)]
        eprintln!("{_e:?}");
    }
}

fn apply(cmd: Cmd) {
    match cmd {
        Cmd::Screen { width, height, density } => {
            hub::set_screen(width, height, density);
            report(with(|a| {
                a.windows.scale = hub::scale();
                a.windows.place()?;
                a.display_changed()
            }));
        }
        Cmd::SettingsView { width, height } => {
            hub::set_settings_view(width, height);
            report(with(|a| a.refit_settings()));
        }
        Cmd::Back => report(with(|a| a.settings_back())),
        Cmd::OpenSettings => report(with(|a| {
            if a.settings.is_some() {
                a.settings.as_ref().unwrap().front();
                Ok(())
            } else {
                a.open_settings(crate::views::menu::Page::Look)
            }
        })),
        Cmd::CloseSettings => report(with(App::close_settings)),
        Cmd::Pointer { settings: true, kind, x, y } => report(with(|a| {
            let s = hub::settings_scale();
            let (x, y) = (x / s, y / s);
            match kind {
                0 => a.adjust(|settings, ui| settings.down(ui, x, y)),
                1 => a.adjust(|settings, ui| settings.moved(ui, x, y)),
                2 => a.adjust(|settings, ui| settings.up(ui, x)),
                3 => a.adjust(|settings, ui| settings.left(ui).map(|_| None)),
                _ => Ok(()),
            }
        })),
        Cmd::Pointer { settings: false, kind, x, y } => {
            POINTER.set(Some((x as i32, y as i32)));
            report(with(|a| {
                let (x, y) = a.at((x, y));
                match kind {
                    0 => {
                        BUTTON.set((true, true));
                        a.down(x, y)
                    }
                    1 => a.moved(x, y),
                    2 => {
                        BUTTON.set((false, BUTTON.get().1));
                        a.up(x, y)
                    }
                    3 => {
                        POINTER.set(None);
                        a.left_island()
                    }
                    4 => a.settings(),
                    _ => Ok(()),
                }
            }));
        }
        Cmd::Wheel { settings: true, delta, .. } => {
            report(with(|a| a.adjust(|s, ui| s.wheel(ui, delta).map(|_| None))));
        }
        Cmd::Wheel { settings: false, delta, sideways } => report(with(|a| a.wheel(delta, sideways))),
        Cmd::Text { settings: true, unit } => report(with(|a| a.adjust(|s, _| Ok(s.typed(unit))))),
        Cmd::Text { settings: false, unit } => report(with(|a| a.typed(unit))),
        Cmd::Key { settings: true, key } => report(with(|a| {
            a.adjust(|s, _| Ok(if s.hears(key) || key == ESCAPE { s.key(key) } else { None }))
        })),
        Cmd::Key { settings: false, key } if key == ESCAPE => report(with(App::unfocused)),
        Cmd::Key { .. } => {}
    }
}

fn sleep(news: i32, time: Option<Duration>) {
    let mut all = [libc::pollfd { fd: news, events: libc::POLLIN, revents: 0 }];
    let time = time.map(|t| libc::timespec {
        tv_sec: t.as_secs() as libc::time_t,
        tv_nsec: t.subsec_nanos() as _,
    });
    let time = time.as_ref().map_or(std::ptr::null(), |t| t as *const _);
    unsafe { libc::ppoll(all.as_mut_ptr(), 1, time, std::ptr::null()) };
}

pub(super) fn listen() -> Result<()> {
    let mut screens = Screens { island: Screen::new()?, settings: Screen::new()?, moving: false, drawn: 0 };
    let mut frame = with(|a| a.windows.frame()).unwrap_or(Duration::from_millis(16));
    let mut due_at = Instant::now();
    let mut last = due_at;
    while !QUIT.load(Relaxed) && !boot::asked_to_quit() {
        for cmd in hub::take_cmds() {
            apply(cmd);
        }
        let woken = with(|a| {
            let mut bytes = [0u8; 64];
            let mut any = false;
            while (&a.host.news).read(&mut bytes).is_ok_and(|n| n > 0) {
                any = true;
            }
            any
        });
        if woken == Some(true) {
            report(with(App::drain));
        }
        let now = Instant::now();
        let due = with(|a| {
            let mut timers = a.host.timers.borrow_mut();
            let due: Vec<usize> = timers.iter().filter(|(_, t)| t.1 <= now).map(|(id, _)| *id).collect();
            for id in &due {
                if let Some(t) = timers.get_mut(id) {
                    t.1 = now + t.0;
                }
            }
            due
        });
        for id in due.into_iter().flatten() {
            report(with(|a| a.timer(id)));
        }
        report(with(|a| {
            a.follow_keys();
            Ok(())
        }));
        if hub::paused() {
            // Screen off: wait until something wakes us.
        } else if screens.moving && Instant::now() >= due_at {
            report(with(|a| a.draw(&mut screens)));
            last = Instant::now();
            let pace = frame * with(|a| a.pace(&screens, frame)).unwrap_or(1);
            due_at = (due_at + pace).max(last + pace / 2);
            frame = with(|a| a.windows.frame()).unwrap_or(frame);
        } else if !screens.moving {
            // One draw after the last change, then sleep until input, a timer, or news.
            report(with(|a| a.draw(&mut screens)));
        }
        let wait = with(|a| {
            let next = a.host.timers.borrow().values().map(|t| t.1).min();
            let next = next.map(|t| t.saturating_duration_since(Instant::now()));
            let beat = (!hub::paused() && screens.moving).then(|| due_at.saturating_duration_since(Instant::now()));
            (next.into_iter().chain(beat).min(), a.host.news.as_raw_fd())
        });
        if hub::paused() {
            if let Some((_, news)) = wait {
                sleep(news, Some(Duration::from_millis(500)));
            } else {
                std::thread::sleep(Duration::from_millis(500));
            }
        } else if let Some((time, news)) = wait {
            // Idle: sleep until the next timer or a wake, never a 16 ms poll.
            let idle = (!screens.moving).then_some(Duration::from_millis(400));
            sleep(news, time.or(idle));
        } else {
            std::thread::sleep(Duration::from_millis(if screens.moving { 16 } else { 400 }));
        }
    }
    crate::drag::tidy();
    Ok(())
}

// Keep the canvas constant in scope for the same layout the desktop uses.
const _: (f32, f32) = CANVAS;
