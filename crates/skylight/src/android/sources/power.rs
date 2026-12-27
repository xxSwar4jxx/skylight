//! Battery and charger, as the Android shell last reported them.

use super::Reading;
use windows::core::Result;

/// None until the shell has sent a reading.
pub fn read() -> Option<Reading> {
    crate::android::hub::battery().map(|(plugged, percent, saver)| Reading { plugged, percent, saver })
}

/// From now on changes arrive as events from the shell.
pub fn start(_: u32) -> Result<()> {
    Ok(())
}
