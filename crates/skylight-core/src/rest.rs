//! Light on battery: draw and poll less, and rest while the screen is off.

use std::time::Duration;

/// How often the island looks around, and whether it draws.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Pace {
    pub draw: bool,
    pub poll: Duration,
    pub animate: bool,
}

pub fn pace(screen_on: bool, expanded: bool, live: bool) -> Pace {
    if !screen_on {
        return Pace { draw: false, poll: Duration::from_secs(60), animate: false };
    }
    if expanded {
        return Pace { draw: true, poll: Duration::from_millis(500), animate: true };
    }
    if live {
        return Pace { draw: true, poll: Duration::from_secs(2), animate: true };
    }
    Pace { draw: true, poll: Duration::from_secs(8), animate: false }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rests_while_the_screen_is_off() {
        let off = pace(false, true, true);
        assert!(!off.draw && !off.animate);
        assert!(off.poll >= Duration::from_secs(60));
        let open = pace(true, true, true);
        assert!(open.draw && open.animate);
        let idle = pace(true, false, false);
        assert!(idle.poll > open.poll);
    }
}
