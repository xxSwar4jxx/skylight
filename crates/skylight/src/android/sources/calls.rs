//! Microphone use is not listed on Android. Calls stay quiet.

pub fn start(_side: u32) {}

pub fn running() -> Vec<(u32, String)> {
    vec![]
}

/// The microphones an app listens to.
pub struct Mic {
    muted: bool,
}

impl Mic {
    pub fn of(_path: &str) -> Self {
        Self { muted: false }
    }

    pub fn found(&self) -> bool {
        false
    }

    pub fn muted(&self) -> bool {
        self.muted
    }

    pub fn mute(&mut self, on: bool) {
        self.muted = on;
    }
}
