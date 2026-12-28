//! The island canvas on Android: a pixel buffer the overlay blits.

use crate::android::hub;
use std::cell::Cell;
use std::sync::atomic::{AtomicU32, Ordering::Relaxed};
use windows::core::Result;

/// Canvas in DIPs. Large enough for the biggest view plus spring overshoot.
pub const CANVAS: (f32, f32) = (820.0, 400.0);
/// Air above the island when it floats. A notch has none.
const TOP: f32 = 8.0;

static SPACE: AtomicU32 = AtomicU32::new(640);

/// Tallest an island may get: down to the bottom of the screen, with some air.
pub fn tallest(_: f32) -> f32 {
    (SPACE.load(Relaxed) as f32 - TOP - 24.0).max(CANVAS.1 - 40.0)
}

pub fn failed(e: impl std::fmt::Display) -> windows::core::Error {
    windows::core::Error::new(format!("{e}"))
}

/// As in Windows, from which the shared code knows it. In pixels, from the
/// top left of the main display.
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct RECT {
    pub left: i32,
    pub top: i32,
    pub right: i32,
    pub bottom: i32,
}

pub fn meets(a: &RECT, b: &RECT) -> bool {
    a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
}

pub struct Windows {
    /// Window id, for the parts that need only that.
    pub input: u32,
    pub scale: f32,
    /// Height of the canvas now, in DIPs. Grows only for a tall view.
    pub room: f32,
    notch: bool,
    shown: Cell<bool>,
    listening: Cell<bool>,
    call: Cell<bool>,
    area: Cell<(i32, i32, i32, i32)>,
    screen: Cell<(i32, i32, i32, i32)>,
}

impl Windows {
    pub fn create() -> Result<Self> {
        let (w, h, _) = hub::screen();
        let scale = hub::scale();
        SPACE.store(((h as f32) / scale) as u32, Relaxed);
        let me = Self {
            input: 1,
            scale,
            room: CANVAS.1,
            notch: false,
            shown: Cell::new(false),
            listening: Cell::new(true),
            call: Cell::new(true),
            area: Cell::default(),
            screen: Cell::new((0, 0, w, h)),
        };
        me.place()?;
        me.show(true);
        Ok(me)
    }

    pub fn frame(&self) -> std::time::Duration {
        std::time::Duration::from_millis(16)
    }

    /// Pixel width of the phone, for cropping the canvas to the screen.
    pub fn view_width(&self) -> i32 {
        hub::screen().0
    }

    pub fn real_scale(&self) -> f32 {
        hub::scale()
    }

    pub fn screen(&self) -> (i32, i32, i32, i32) {
        self.screen.get()
    }

    pub fn camera(&self) -> Option<crate::views::Camera> {
        None
    }

    pub fn top(&self) -> f32 {
        if self.notch { 0.0 } else { TOP }
    }

    pub fn hang(&mut self, notch: bool) -> Result<()> {
        self.notch = notch;
        self.place()
    }

    pub fn on_screen(&self, left: f32, width: f32, height: f32) -> RECT {
        let (x, y) = (self.origin() + self.px(left), self.px(self.top()));
        RECT { left: x, top: y, right: x + self.px(width), bottom: y + self.px(height) }
    }

    pub fn covered(&self, area: RECT) -> bool {
        crate::launch::covered(&self.whole(area))
    }

    pub fn whole(&self, area: RECT) -> RECT {
        let (x, y, ..) = self.screen.get();
        RECT { left: area.left + x, top: area.top + y, right: area.right + x, bottom: area.bottom + y }
    }

    fn origin(&self) -> i32 {
        (self.screen.get().2 - self.px(CANVAS.0)) / 2
    }

    pub fn px(&self, v: f32) -> i32 {
        (v * self.scale).round() as i32
    }

    pub fn size(&self) -> (u16, u16) {
        (self.px(CANVAS.0) as u16, self.px(self.room + self.top()) as u16)
    }

    pub fn place(&self) -> Result<()> {
        let (w, h, _) = hub::screen();
        let width = self.px(CANVAS.0);
        self.screen.set((0, 0, width.max(1), h.max(1)));
        SPACE.store(((h as f32) / self.scale) as u32, Relaxed);
        let _ = w;
        Ok(())
    }

    pub fn fit_input(&self, left: f32, width: f32, height: f32, edge: bool) -> Result<()> {
        let (top, height) = match (height > 0.0, edge) {
            (false, _) => (0, 2),
            (true, true) => (0, self.px(self.top() + height)),
            (true, false) => (self.px(self.top()), self.px(height)),
        };
        let area = (self.px(left), top, self.px(width.max(0.0)), height);
        self.area.set(area);
        hub::set_hit(area);
        Ok(())
    }

    pub fn listen(&self, on: bool) {
        self.listening.set(on);
    }

    pub fn call(&self, on: bool) {
        self.call.set(on);
    }

    pub fn area(&self) -> (i32, i32, i32, i32) {
        self.area.get()
    }

    pub fn shown(&self) -> bool {
        self.shown.get()
    }

    pub fn private(&self, _: bool) {}

    pub fn show(&self, show: bool) {
        self.shown.set(show);
        hub::set_shown(show);
    }

    pub fn in_front(&self) -> bool {
        crate::launch::in_front(&[std::process::id()])
    }

    /// Sends rows `from..to` of a picture of the whole window, as BGRA.
    pub fn present(&self, pixels: &[u8], width: u16, from: u16, to: u16) -> Result<()> {
        hub::paint(false, pixels, width, from, to, self.size());
        Ok(())
    }
}

/// Text on the clipboard.
pub fn clipboard(_: u32) -> Option<String> {
    let text = hub::clipboard();
    (!text.is_empty()).then_some(text)
}

/// Puts text on the clipboard.
pub fn copy(_: u32, text: &str) {
    hub::action(format!("copy:{text}"));
    hub::set_clipboard(text.to_string());
}
