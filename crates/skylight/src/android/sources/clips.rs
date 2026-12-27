//! What the user copies. Android does not say when the clipboard changes, so
//! this looks on a timer while watching is on.

use super::{tell, wanted, What};
use crate::android::hub;
use std::sync::atomic::{AtomicU32, Ordering::SeqCst};
use std::sync::Mutex;
use std::time::Duration;

pub const LOOKS: Option<Duration> = Some(Duration::from_millis(700));

static TURN: AtomicU32 = AtomicU32::new(0);
static LAST: Mutex<String> = Mutex::new(String::new());

pub fn look() {
    let turn = TURN.load(SeqCst);
    if turn == 0 || !wanted(turn) {
        return;
    }
    let text = hub::clipboard();
    let mut last = LAST.lock().unwrap();
    if text.is_empty() || *last == text {
        return;
    }
    *last = text.clone();
    drop(last);
    tell(turn, What::Text(text.into()));
}

pub fn watch(turn: u32) {
    TURN.store(turn, SeqCst);
    *LAST.lock().unwrap() = hub::clipboard();
    hub::action("clipboard:watch");
}

pub fn unwatch() {
    TURN.store(0, SeqCst);
}

pub fn put(_: u32, what: &What) {
    if let What::Text(text) = what {
        hub::set_clipboard(text.to_string());
        hub::action(format!("copy:{text}"));
    }
}
