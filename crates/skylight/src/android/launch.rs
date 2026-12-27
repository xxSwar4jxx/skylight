//! Opens apps, links and system pages by asking the Android shell.

use crate::android::hub;
use crate::window::RECT;

pub enum Place {
    Power,
    Bluetooth,
    Tasks,
}

pub fn settings(place: Place) {
    let page = match place {
        Place::Power => "power",
        Place::Bluetooth => "bluetooth",
        Place::Tasks => "tasks",
    };
    hub::action(format!("settings-page:{page}"));
}

pub fn start(id: &str) {
    hub::action(format!("launch:{id}"));
}

pub fn web(address: &str) {
    hub::action(format!("web:{address}"));
}

pub fn focus(id: &str) {
    hub::action(format!("launch:{id}"));
}

pub fn focus_process(_: &[u32]) {}

pub fn in_front(_: &[u32]) -> bool {
    false
}

pub fn show(_: u32) {}

pub fn covered(_: &RECT) -> bool {
    false
}

pub fn width() -> Option<i32> {
    Some(hub::screen().0)
}

pub fn front() -> Option<u32> {
    None
}
