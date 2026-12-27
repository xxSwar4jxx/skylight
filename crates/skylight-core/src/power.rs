//! Tells what is news from one battery reading to the next.

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Change {
    Plugged(u8),
    Unplugged(u8),
    Low(u8),
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Reading {
    pub plugged: bool,
    pub percent: u8,
}

#[derive(Default)]
pub struct Power {
    last: Option<Reading>,
    warned: Option<u8>,
}

impl Power {
    pub fn look(&mut self, now: Reading, low: u8) -> Option<Change> {
        let last = self.last.replace(now)?;
        if now.plugged {
            self.warned = None;
        }
        if now.plugged != last.plugged {
            return Some(if now.plugged { Change::Plugged(now.percent) } else { Change::Unplugged(now.percent) });
        }
        let level = [5, 10, low].into_iter().filter(|l| *l <= low).find(|l| now.percent <= *l);
        if let Some(level) = level.filter(|l| !now.plugged && self.warned.is_none_or(|w| *l < w)) {
            self.warned = Some(level);
            return Some(Change::Low(now.percent));
        }
        None
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn charger_and_low_battery() {
        let mut p = Power::default();
        assert_eq!(p.look(Reading { plugged: false, percent: 80 }, 20), None);
        assert_eq!(p.look(Reading { plugged: true, percent: 80 }, 20), Some(Change::Plugged(80)));
        assert_eq!(p.look(Reading { plugged: false, percent: 80 }, 20), Some(Change::Unplugged(80)));
        assert_eq!(p.look(Reading { plugged: false, percent: 19 }, 20), Some(Change::Low(19)));
        assert_eq!(p.look(Reading { plugged: false, percent: 18 }, 20), None);
        assert_eq!(p.look(Reading { plugged: false, percent: 9 }, 20), Some(Change::Low(9)));
    }
}
