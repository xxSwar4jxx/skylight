//! Android does not expose mixed output samples. The bars stay still.

use super::Levels;

impl Levels {
    pub fn start() -> Self {
        Self::default()
    }
}
