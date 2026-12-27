//! Dragging out of the island is a desktop gesture. On a phone the item is copied instead.

use crate::sources::clips::What;

pub fn start(_: u32, what: &What) -> bool {
    match what {
        What::Text(text) => crate::window::copy(1, text),
        What::Picture(_) => {}
    }
    false
}

pub fn tidy() {}
