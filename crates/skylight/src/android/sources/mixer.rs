//! Apps making sound. Android does not list them to other apps.

pub struct Sound {
    pub stem: String,
    pub path: String,
    pub volume: f32,
    pub active: bool,
}

impl Sound {
    pub fn set(&mut self, to: f32) {
        self.volume = to.clamp(0.0, 1.0);
    }
}

pub fn sounds() -> Vec<Sound> {
    vec![]
}
