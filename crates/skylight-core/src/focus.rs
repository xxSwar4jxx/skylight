//! Focus timer: work, break, and round again. Lengths are in seconds.

/// Woken this late, the round is over rather than finished.
const MISSED: i64 = 120;

#[derive(Clone, Copy, Debug, PartialEq)]
enum State {
    Ready,
    Running(i64),
    Paused(i64),
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Change {
    Work,
    Break,
}

#[derive(Clone, Debug)]
pub struct Clock {
    work: i64,
    rest: i64,
    resting: bool,
    state: State,
}

impl Clock {
    pub fn new(work_min: u32, rest_min: u32) -> Self {
        Self { work: work_min.max(1) as i64 * 60, rest: rest_min.max(1) as i64 * 60, resting: false, state: State::Ready }
    }

    pub fn lengths(&mut self, work_min: u32, rest_min: u32) {
        self.work = work_min.max(1) as i64 * 60;
        self.rest = rest_min.max(1) as i64 * 60;
    }

    fn length(&self) -> i64 {
        if self.resting { self.rest } else { self.work }
    }

    pub fn left(&self, now: i64) -> i64 {
        match self.state {
            State::Ready => self.length(),
            State::Running(end) => (end - now).max(0),
            State::Paused(left) => left,
        }
    }

    pub fn live(&self) -> bool {
        self.state != State::Ready
    }

    pub fn running(&self) -> bool {
        matches!(self.state, State::Running(_))
    }

    pub fn resting(&self) -> bool {
        self.resting
    }

    pub fn toggle(&mut self, now: i64) {
        self.state = match self.state {
            State::Running(_) => State::Paused(self.left(now)),
            _ => State::Running(now + self.left(now)),
        };
    }

    pub fn stop(&mut self) {
        self.state = State::Ready;
        self.resting = false;
    }

    pub fn skip(&mut self, now: i64) -> Change {
        self.resting = !self.resting;
        self.state = State::Running(now + self.length());
        if self.resting { Change::Break } else { Change::Work }
    }

    pub fn tick(&mut self, now: i64) -> Option<Change> {
        let State::Running(end) = self.state else { return None };
        if now >= end + MISSED {
            self.stop();
            return None;
        }
        (now >= end).then(|| self.skip(now))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn counts_down_and_breaks() {
        let mut c = Clock::new(25, 5);
        assert_eq!(c.left(0), 25 * 60);
        c.toggle(1_000);
        assert!(c.running());
        assert_eq!(c.left(1_000), 25 * 60);
        assert_eq!(c.tick(1_000 + 25 * 60), Some(Change::Break));
        assert!(c.resting());
        c.stop();
        assert!(!c.live());
    }

    #[test]
    fn a_missed_round_stops() {
        let mut c = Clock::new(1, 1);
        c.toggle(0);
        assert_eq!(c.tick(60 + MISSED), None);
        assert!(!c.live());
    }
}
