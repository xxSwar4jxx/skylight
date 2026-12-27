//! Notifications the Android listener posts. The shell asks for access only
//! when the user turns notices on.

use super::Notices;

impl Notices {
    /// `side` is the icon size to decode, in pixels.
    pub fn start(allowed: Vec<String>, _side: u32) -> Self {
        let me = Self::default();
        me.allow(allowed);
        crate::android::hub::action("notices:watch");
        me
    }
}
