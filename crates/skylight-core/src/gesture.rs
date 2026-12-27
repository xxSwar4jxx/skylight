//! Turns a finger into what the mouse does on a computer: tap to open, swipe
//! to switch cards, press and hold for quick settings.

pub const TAP_SLOP: f32 = 14.0;
pub const SWIPE: f32 = 48.0;
pub const LONG_MS: u64 = 450;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Action {
    None,
    Tap,
    SwipeLeft,
    SwipeRight,
    SwipeDown,
    LongPress,
}

#[derive(Clone, Copy, Debug, Default)]
pub struct Touch {
    start_x: f32,
    start_y: f32,
    last_x: f32,
    last_y: f32,
    start_ms: u64,
    down: bool,
    long: bool,
}

impl Touch {
    pub fn down(&mut self, x: f32, y: f32, now_ms: u64) {
        *self = Self { start_x: x, start_y: y, last_x: x, last_y: y, start_ms: now_ms, down: true, long: false };
    }

    pub fn moved(&mut self, x: f32, y: f32) {
        if self.down {
            self.last_x = x;
            self.last_y = y;
        }
    }

    /// Call while the finger is still down. Fires once.
    pub fn hold(&mut self, now_ms: u64) -> Action {
        if !self.down || self.long {
            return Action::None;
        }
        let dx = (self.last_x - self.start_x).abs();
        let dy = (self.last_y - self.start_y).abs();
        if now_ms.saturating_sub(self.start_ms) >= LONG_MS && dx < TAP_SLOP && dy < TAP_SLOP {
            self.long = true;
            return Action::LongPress;
        }
        Action::None
    }

    pub fn up(&mut self, x: f32, y: f32) -> Action {
        if !self.down {
            return Action::None;
        }
        self.last_x = x;
        self.last_y = y;
        self.down = false;
        if self.long {
            return Action::None;
        }
        let dx = self.last_x - self.start_x;
        let dy = self.last_y - self.start_y;
        if dx.abs() >= SWIPE && dx.abs() > dy.abs() {
            return if dx < 0.0 { Action::SwipeLeft } else { Action::SwipeRight };
        }
        if dy >= SWIPE && dy.abs() > dx.abs() {
            return Action::SwipeDown;
        }
        if dx.abs() < TAP_SLOP && dy.abs() < TAP_SLOP {
            return Action::Tap;
        }
        Action::None
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn tap_opens() {
        let mut t = Touch::default();
        t.down(10.0, 10.0, 0);
        assert_eq!(t.up(12.0, 11.0), Action::Tap);
    }

    #[test]
    fn swipe_changes_card() {
        let mut t = Touch::default();
        t.down(80.0, 20.0, 0);
        t.moved(20.0, 22.0);
        assert_eq!(t.up(10.0, 21.0), Action::SwipeLeft);
        t.down(10.0, 20.0, 0);
        assert_eq!(t.up(80.0, 18.0), Action::SwipeRight);
    }

    #[test]
    fn hold_is_quick_settings() {
        let mut t = Touch::default();
        t.down(10.0, 10.0, 0);
        assert_eq!(t.hold(200), Action::None);
        assert_eq!(t.hold(450), Action::LongPress);
        assert_eq!(t.hold(800), Action::None);
        assert_eq!(t.up(10.0, 10.0), Action::None);
    }

    #[test]
    fn swipe_down_closes() {
        let mut t = Touch::default();
        t.down(20.0, 10.0, 0);
        assert_eq!(t.up(22.0, 80.0), Action::SwipeDown);
    }
}
