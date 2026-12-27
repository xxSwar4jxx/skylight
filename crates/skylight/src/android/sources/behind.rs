//! Glass on Android has no picture of the screen behind the island, so it stays clear.

use super::{post, Event, Pane};
use crate::window::RECT;
use std::cell::Cell;
use std::rc::Rc;

#[derive(Clone, PartialEq)]
pub struct Shot {
    pub pixels: Vec<u8>,
    pub size: (u32, u32),
    pub real: (u32, u32),
}

pub fn hides() -> bool {
    false
}

#[derive(Clone)]
pub struct Behind(Rc<Cell<Option<(u32, u32)>>>, Pane);

impl Behind {
    pub fn start(pane: Pane) -> Self {
        Self(Default::default(), pane)
    }

    pub fn watch(&self, area: Option<RECT>) {
        let size = area.map(|a| ((a.right - a.left).max(0) as u32, (a.bottom - a.top).max(0) as u32));
        if size != self.0.replace(size) {
            if let Some(real) = size {
                post(Event::Behind(self.1, Box::new(Shot { pixels: vec![], size: (0, 0), real })));
            }
        }
    }
}
