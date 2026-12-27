//! Which cards the first Android island has, and what each one needs.

use crate::state::Kind;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Need {
    /// Draw over other apps. Asked once, when the island starts.
    Overlay,
    /// Keep a quiet notice while the island is up, on Android 13 and later.
    Foreground,
    /// Read what is playing, and show notifications. Asked when those cards are used.
    Listener,
    /// Names of devices that come and go. Asked when Bluetooth alerts are used.
    Bluetooth,
    /// Events on the calendar card. Asked when that card is opened.
    Calendar,
}

impl Need {
    pub fn as_i(self) -> i32 {
        match self {
            Self::Overlay => 0,
            Self::Foreground => 1,
            Self::Listener => 2,
            Self::Bluetooth => 3,
            Self::Calendar => 4,
        }
    }
}

/// Permission a card needs, if any. The rest of the island still works without it.
pub fn need(kind: Kind) -> Option<Need> {
    match kind {
        Kind::Music | Kind::Notice => Some(Need::Listener),
        Kind::Status => Some(Need::Bluetooth),
        Kind::Calendar => Some(Need::Calendar),
        Kind::Focus | Kind::Todo | Kind::Menu | Kind::Clips | Kind::Launcher | Kind::Shelf | Kind::Pet => None,
    }
}

/// Cards that ship in the first Android island.
pub fn initial() -> &'static [Kind] {
    &[
        Kind::Music, Kind::Notice, Kind::Status, Kind::Focus, Kind::Todo,
        Kind::Calendar, Kind::Clips, Kind::Launcher, Kind::Shelf, Kind::Pet,
    ]
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_some_cards_ask() {
        assert_eq!(need(Kind::Focus), None);
        assert_eq!(need(Kind::Todo), None);
        assert_eq!(need(Kind::Music), Some(Need::Listener));
        assert_eq!(need(Kind::Notice), Some(Need::Listener));
        assert_eq!(initial().len(), 10);
    }
}
