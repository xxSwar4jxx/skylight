//! Bluetooth devices the Android shell reports as they connect or leave.

use super::{here, Battery, Device, Kind};
use crate::sources::{post, Event};

pub fn start() {}

/// A device came or went, with a battery level when the phone knows it.
pub fn note(name: String, on: bool, percent: Option<u8>) {
    let kind = Kind::Other.named(&name);
    let mut device = Device::new(name, kind, None, on);
    if let Some(percent) = percent {
        device.battery = Battery::of(percent);
    }
    here(&device);
    post(Event::Device(device));
}
