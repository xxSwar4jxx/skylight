//! Decides which activity is shown and in which form. Pure logic, no system.

/// Things that can occupy the island on a phone, in default order of importance.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub enum Kind {
    Music,
    Notice,
    /// Charger, battery or a Bluetooth device.
    Status,
    /// The focus timer.
    Focus,
    /// Tasks for today.
    Todo,
    /// Quick settings.
    Menu,
    /// The month.
    Calendar,
    /// What was copied lately.
    Clips,
    /// Installed apps, to start one.
    Launcher,
    /// Files, links and texts put down for a moment.
    Shelf,
    /// The pet on the bar. Only as an alert, or when chosen.
    Pet,
}

impl Kind {
    pub const ALL: [Self; 11] = [
        Self::Music, Self::Notice, Self::Status, Self::Focus, Self::Todo, Self::Menu,
        Self::Calendar, Self::Clips, Self::Launcher, Self::Shelf, Self::Pet,
    ];

    pub fn from_i(n: i32) -> Option<Self> {
        Self::ALL.get(n as usize).copied()
    }

    pub fn as_i(self) -> i32 {
        self as i32
    }

    pub fn name(self) -> &'static str {
        match self {
            Self::Music => "Music",
            Self::Notice => "Notifications",
            Self::Status => "Battery",
            Self::Focus => "Focus",
            Self::Todo => "To-do",
            Self::Menu => "Settings",
            Self::Calendar => "Calendar",
            Self::Clips => "Clipboard",
            Self::Launcher => "Apps",
            Self::Shelf => "Shelf",
            Self::Pet => "Pet",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum View {
    /// Put away by the user.
    Hidden,
    /// Nothing to show.
    Idle,
    /// Main pill, plus a detached bubble when a second activity is live.
    Compact { main: Kind, bubble: Option<Kind> },
    Expanded(Kind),
}

impl View {
    /// 0 hidden, 1 idle, 2 compact, 3 expanded.
    pub fn form(self) -> i32 {
        match self {
            Self::Hidden => 0,
            Self::Idle => 1,
            Self::Compact { .. } => 2,
            Self::Expanded(_) => 3,
        }
    }

    pub fn main(self) -> Option<Kind> {
        match self {
            Self::Compact { main, .. } => Some(main),
            Self::Expanded(kind) => Some(kind),
            _ => None,
        }
    }

    pub fn bubble(self) -> Option<Kind> {
        match self {
            Self::Compact { bubble, .. } => bubble,
            _ => None,
        }
    }
}

#[derive(Default)]
pub struct State {
    /// Live activities, kept sorted by importance.
    live: Vec<Kind>,
    /// Not running, but has something to show when asked.
    ready: Vec<Kind>,
    /// Activity the user swiped to.
    picked: Option<Kind>,
    expanded: Option<Kind>,
    /// Briefly expanded without the user asking.
    alert: Option<Kind>,
    hidden: bool,
}

impl State {
    pub fn new() -> Self {
        Self::default()
    }

    fn seen<'a>(&self, from: &'a [Kind]) -> impl Iterator<Item = Kind> + Clone + use<'a> {
        from.iter().copied()
    }

    pub fn view(&self) -> View {
        if let Some(kind) = self.alert.or(self.expanded) {
            return View::Expanded(kind);
        }
        if self.hidden {
            return View::Hidden;
        }
        match self.main() {
            None => View::Idle,
            Some(main) => View::Compact {
                main,
                bubble: self.seen(&self.live).find(|k| *k != main),
            },
        }
    }

    fn main(&self) -> Option<Kind> {
        self.picked.filter(|k| self.live.contains(k) || self.ready.contains(k)).or(self.seen(&self.live).next())
    }

    pub fn set_live(&mut self, kind: Kind, live: bool) {
        self.live.retain(|k| *k != kind);
        if live {
            self.live.push(kind);
            self.live.sort();
            return;
        }
        if self.ready.contains(&kind) {
            self.picked = self.picked.filter(|k| *k != kind);
            return;
        }
        for slot in [&mut self.picked, &mut self.expanded, &mut self.alert] {
            if *slot == Some(kind) {
                *slot = None;
            }
        }
    }

    pub fn set_ready(&mut self, kind: Kind, ready: bool) {
        self.ready.retain(|k| *k != kind);
        if ready {
            self.ready.push(kind);
            self.ready.sort();
        }
    }

    /// Opens the activity under the finger.
    pub fn expand(&mut self, under: Option<Kind>) {
        match self.view() {
            View::Compact { main, .. } => self.expanded = under.or(Some(main)),
            View::Idle => self.expanded = self.seen(&self.ready).next().or(Some(Kind::Menu)),
            _ => {}
        }
    }

    pub fn collapse(&mut self) {
        self.expanded = None;
        self.alert = None;
    }

    /// Back to the pill after the user is done. Alerts end on their own.
    pub fn close(&mut self) {
        self.expanded = None;
    }

    /// Puts the island away until `reveal`. Alerts still show, briefly.
    pub fn hide(&mut self) {
        self.collapse();
        self.hidden = true;
    }

    pub fn reveal(&mut self) {
        self.hidden = false;
    }

    /// Open because the user wanted it, not for an alert.
    pub fn wanted(&self) -> bool {
        self.expanded.is_some() && self.alert.is_none()
    }

    /// True when swiping sideways leads anywhere.
    pub fn can_swipe(&self) -> bool {
        let mut copy = Self { live: self.live.clone(), ready: self.ready.clone(), ..*self };
        copy.swipe(true);
        copy.view() != self.view()
    }

    /// Moves to the next live activity, keeping the current form.
    pub fn swipe(&mut self, forward: bool) {
        let Some(now) = self.expanded.or(self.main()) else { return };
        let mut all: Vec<Kind> = self.seen(&self.live).collect();
        if self.expanded.is_some() {
            all.extend(self.seen(&self.ready).filter(|k| !self.live.contains(k)));
            all.sort();
        }
        let Some(at) = all.iter().position(|k| *k == now) else { return };
        let n = all.len();
        if n == 0 {
            return;
        }
        let next = all[(at + if forward { 1 } else { n - 1 }) % n];
        if self.live.contains(&next) {
            self.picked = Some(next);
        }
        if self.expanded.is_some() {
            self.expanded = Some(next);
        }
    }

    /// Expands on its own. Ends with `alert_over` or `collapse`.
    pub fn alert(&mut self, kind: Kind) {
        self.alert = Some(kind);
    }

    /// Opens `kind`, wherever it is now.
    pub fn open(&mut self, kind: Kind) {
        self.hidden = false;
        self.expanded = Some(kind);
    }

    /// Keeps what an alert shows open, as if the user had opened it.
    pub fn adopt(&mut self) {
        self.expanded = self.alert.take().or(self.expanded);
    }

    pub fn alert_over(&mut self) {
        self.alert = None;
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use Kind::*;

    fn with(kinds: &[Kind]) -> State {
        let mut s = State::default();
        kinds.iter().for_each(|k| s.set_live(*k, true));
        s
    }

    #[test]
    fn idle_until_something_is_live() {
        let mut s = State::default();
        assert_eq!(s.view(), View::Idle);
        s.expand(None);
        assert_eq!(s.view(), View::Expanded(Menu));
        s.swipe(true);
        s.close();
        assert_eq!(s.view(), View::Idle);
    }

    #[test]
    fn the_to_do_card_is_only_reached_when_open() {
        let mut s = with(&[Music]);
        s.set_ready(Todo, true);
        assert_eq!(s.view(), View::Compact { main: Music, bubble: None });
        s.expand(None);
        s.swipe(true);
        assert_eq!(s.view(), View::Expanded(Todo));
        s.close();
        assert_eq!(s.view(), View::Compact { main: Music, bubble: None });
        s.open(Todo);
        s.set_ready(Todo, false);
        s.set_live(Todo, false);
        assert_eq!(s.view(), View::Compact { main: Music, bubble: None });
    }

    #[test]
    fn music_is_main_whatever_started_first() {
        let s = with(&[Focus, Music]);
        assert_eq!(s.view(), View::Compact { main: Music, bubble: Some(Focus) });
    }

    #[test]
    fn swipe_wraps_and_survives_collapse() {
        let mut s = with(&[Music, Focus]);
        s.expand(None);
        s.swipe(true);
        assert_eq!(s.view(), View::Expanded(Focus));
        s.collapse();
        assert_eq!(s.view(), View::Compact { main: Focus, bubble: Some(Music) });
        s.swipe(false);
        assert_eq!(s.view(), View::Compact { main: Music, bubble: Some(Focus) });
    }

    #[test]
    fn alert_returns_to_what_was_open() {
        let mut s = with(&[Music]);
        s.expand(None);
        s.alert(Notice);
        assert_eq!(s.view(), View::Expanded(Notice));
        s.alert_over();
        assert_eq!(s.view(), View::Expanded(Music));
    }

    #[test]
    fn hidden_survives_new_activity_but_not_reveal() {
        let mut s = with(&[Music]);
        s.expand(None);
        s.hide();
        s.set_live(Focus, true);
        s.expand(None);
        assert_eq!(s.view(), View::Hidden);
        s.alert(Notice);
        assert_eq!(s.view(), View::Expanded(Notice));
        s.alert_over();
        assert_eq!(s.view(), View::Hidden);
        s.reveal();
        assert_eq!(s.view(), View::Compact { main: Music, bubble: Some(Focus) });
    }

    #[test]
    fn ending_an_activity_clears_every_trace() {
        let mut s = with(&[Music, Focus]);
        s.swipe(true);
        s.expand(None);
        s.set_live(Focus, false);
        assert_eq!(s.view(), View::Compact { main: Music, bubble: None });
        s.set_live(Music, false);
        assert_eq!(s.view(), View::Idle);
    }
}
