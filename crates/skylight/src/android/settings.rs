//! The settings window on Android: the real settings tree, drawn into a pixel buffer.

use crate::android::hub;
use crate::ui::Ui;
use crate::window::RECT;
use std::cell::Cell;
use windows::core::Result;
use windows::Foundation::Numerics::Vector2;
use windows::UI::Composition::ContainerVisual;

/// The event loop knows the window by itself.
pub type Proc = ();

pub struct Frame {
    pub size: (u16, u16),
    pub root: ContainerVisual,
    /// Ctrl, Alt, Shift and Win during the last key.
    pub mods: Cell<[bool; 4]>,
}

impl Frame {
    pub fn open(ui: &Ui, _: Proc, size: (f32, f32), _: f32, content: &ContainerVisual) -> Result<Self> {
        let scale = hub::settings_scale();
        let px = |v: f32| (v * scale).round();
        let (w, h) = (px(size.0), px(size.1));
        let root = ui.c.CreateContainerVisual()?;
        root.SetSize(Vector2 { x: w, y: h })?;
        root.Children()?.InsertAtTop(content)?;
        hub::set_settings_open(true);
        hub::action("settings:open");
        Ok(Self { size: (w as u16, h as u16), root, mods: Cell::default() })
    }

    pub fn area(&self) -> Option<RECT> {
        None
    }

    pub fn front(&self) {
        hub::action("settings:open");
    }

    pub fn set_title(&self, _: &str) {}

    pub fn held(&self) -> [bool; 4] {
        self.mods.get()
    }

    /// Sends rows `from..to` of a picture of the window, as BGRA.
    pub fn present(&self, pixels: &[u8], width: u16, from: u16, to: u16) -> Result<()> {
        hub::paint(true, pixels, width, from, to, self.size);
        Ok(())
    }
}

impl Drop for Frame {
    fn drop(&mut self) {
        hub::clear_settings();
        hub::action("settings:close");
    }
}
