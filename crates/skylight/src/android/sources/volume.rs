//! Master volume of the music stream.

use crate::android::hub;
use windows::core::Result;

pub struct Output {
    pub id: u32,
    pub name: String,
    pub current: bool,
}

pub struct Volume;

impl Volume {
    pub fn new() -> Result<Self> {
        Ok(Self)
    }

    pub fn open(&mut self) {}

    pub fn close(&mut self) {}

    pub fn get(&self) -> f32 {
        hub::volume()
    }

    pub fn set(&self, to: f32) {
        let to = to.clamp(0.0, 1.0);
        hub::set_volume_local(to);
        hub::action(format!("volume:{to}"));
    }

    pub fn outputs(&self) -> Result<Vec<Output>> {
        Ok(vec![Output { id: 0, name: "Phone".into(), current: true }])
    }

    pub fn choose(&mut self, _: &Output) -> Result<()> {
        Ok(())
    }
}
