//! Where the island sits on a phone or tablet, clear of the camera cutout.

/// Resting pill, in density-independent pixels, as on the desktop.
pub const PILL: f32 = 36.67;
pub const IDLE: f32 = 126.0;
pub const COMPACT: f32 = 204.0;
pub const CARD: f32 = 460.0;
pub const TABLET_CARD: f32 = 520.0;
pub const GAP: f32 = 8.0;
pub const SIDE: f32 = 12.0;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Screen {
    /// Size of the display, in dp.
    pub width: f32,
    pub height: f32,
    /// Camera or status cutout, in dp from each edge. Zero when there is none.
    pub cutout_left: f32,
    pub cutout_top: f32,
    pub cutout_right: f32,
    pub cutout_bottom: f32,
    pub tablet: bool,
}

impl Screen {
    pub fn landscape(self) -> bool {
        self.width > self.height
    }
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Frame {
    pub x: f32,
    pub y: f32,
    pub width: f32,
    pub height: f32,
}

/// Compact width of the card on the pill, as on the desktop.
pub fn compact_width(kind: Option<crate::state::Kind>) -> f32 {
    match kind {
        Some(crate::state::Kind::Notice) | Some(crate::state::Kind::Shelf) | None => IDLE,
        Some(crate::state::Kind::Status) => 168.0,
        _ => COMPACT,
    }
}

/// Open card width. Status is narrower, like the desktop alert.
pub fn card_width(screen: Screen, kind: Option<crate::state::Kind>) -> f32 {
    let max_w = (screen.width - SIDE * 2.0).max(IDLE);
    let want = match kind {
        Some(crate::state::Kind::Status) => 360.0,
        _ if screen.tablet => TABLET_CARD,
        _ => CARD,
    };
    want.min(max_w)
}

/// Size of the island for a form: idle, compact or expanded.
pub fn size(screen: Screen, form: i32, card_height: f32, kind: Option<crate::state::Kind>) -> (f32, f32) {
    let max_w = (screen.width - SIDE * 2.0).max(IDLE);
    match form {
        0 => (0.0, 0.0),
        1 => (IDLE.min(max_w), PILL),
        2 => (compact_width(kind).min(max_w), PILL),
        _ => {
            let width = card_width(screen, kind);
            let height = card_height.max(PILL + 24.0).min(screen.height * 0.72);
            (width, height)
        }
    }
}

/// Places an island of this size at the top, centred, and below the cutout.
pub fn place(screen: Screen, width: f32, height: f32) -> Frame {
    if width <= 0.0 || height <= 0.0 {
        return Frame { x: 0.0, y: 0.0, width: 0.0, height: 0.0 };
    }
    let mut y = screen.cutout_bottom.max(screen.cutout_top) + GAP;
    if screen.landscape() {
        y = y.max(GAP);
    }
    let mut x = (screen.width - width) / 2.0;
    let cut_left = screen.cutout_left;
    let cut_right = screen.width - screen.cutout_right;
    let has_cut = screen.cutout_bottom > 0.0 || screen.cutout_left > 0.0 || screen.cutout_right > 0.0;
    if has_cut && overlaps(x, width, cut_left, cut_right) && y < screen.cutout_bottom + GAP {
        y = screen.cutout_bottom + GAP;
    }
    // A cutout on one side of a landscape phone: keep the island out of it.
    if has_cut && screen.landscape() && overlaps(x, width, cut_left, cut_right) {
        let left_room = cut_left;
        let right_room = screen.width - cut_right;
        if left_room >= width + SIDE {
            x = ((cut_left - width) / 2.0).max(SIDE);
        } else if right_room >= width + SIDE {
            x = cut_right + ((screen.width - cut_right - width) / 2.0);
        } else {
            y = screen.cutout_bottom.max(y);
        }
    }
    x = x.clamp(SIDE.min((screen.width - width).max(0.0) / 2.0), (screen.width - width - SIDE).max(0.0));
    if x + width > screen.width {
        x = (screen.width - width).max(0.0);
    }
    Frame { x, y, width, height }
}

fn overlaps(x: f32, width: f32, cut_left: f32, cut_right: f32) -> bool {
    let left = x;
    let right = x + width;
    right > cut_left && left < cut_right && cut_right > cut_left
}

/// True when a point in dp sits on the island.
pub fn hit(frame: Frame, x: f32, y: f32) -> bool {
    x >= frame.x && y >= frame.y && x <= frame.x + frame.width && y <= frame.y + frame.height
}

#[cfg(test)]
mod tests {
    use super::*;

    fn phone() -> Screen {
        Screen {
            width: 390.0, height: 844.0, cutout_left: 150.0, cutout_top: 0.0, cutout_right: 90.0,
            cutout_bottom: 34.0, tablet: false,
        }
    }

    fn tablet() -> Screen {
        Screen {
            width: 800.0, height: 1280.0, cutout_left: 0.0, cutout_top: 0.0, cutout_right: 0.0,
            cutout_bottom: 24.0, tablet: true,
        }
    }

    #[test]
    fn sits_below_the_camera() {
        let s = phone();
        let (w, h) = size(s, 1, 0.0, None);
        let f = place(s, w, h);
        assert!(f.y >= s.cutout_bottom + GAP - 0.01);
        assert!((f.x + f.width / 2.0 - s.width / 2.0).abs() < 1.0);
        assert!(f.x >= 0.0 && f.x + f.width <= s.width);
    }

    #[test]
    fn a_card_fits_a_small_phone() {
        let s = Screen { width: 320.0, height: 640.0, cutout_left: 0.0, cutout_top: 0.0, cutout_right: 0.0, cutout_bottom: 28.0, tablet: false };
        let (w, h) = size(s, 3, 220.0, Some(crate::state::Kind::Music));
        assert!(w <= s.width - SIDE * 2.0 + 0.01);
        let f = place(s, w, h);
        assert!(f.x >= 0.0 && f.x + f.width <= s.width + 0.01);
        assert!(f.y + f.height <= s.height);
    }

    #[test]
    fn a_tablet_card_is_wider() {
        let phone_w = size(phone(), 3, 200.0, Some(crate::state::Kind::Music)).0;
        let tab_w = size(tablet(), 3, 200.0, Some(crate::state::Kind::Music)).0;
        assert!(tab_w > phone_w);
        assert!(tab_w <= TABLET_CARD);
    }

    #[test]
    fn landscape_stays_on_screen() {
        let s = Screen {
            width: 844.0, height: 390.0, cutout_left: 0.0, cutout_top: 0.0, cutout_right: 34.0,
            cutout_bottom: 34.0, tablet: false,
        };
        let (w, h) = size(s, 3, 200.0, Some(crate::state::Kind::Music));
        let f = place(s, w, h);
        assert!(f.x >= 0.0 && f.x + f.width <= s.width + 0.01);
        assert!(f.y >= GAP);
        assert!(f.y + f.height <= s.height);
    }
}
