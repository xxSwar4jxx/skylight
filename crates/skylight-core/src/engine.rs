//! Ties state, themes, cards, layout and touch together for the Android shell.

use crate::cards::{self, Need};
use crate::focus::{Change, Clock};
use crate::gesture::{Action, Touch};
use crate::layout::{self, Frame, Screen};
use crate::power::{Power, Reading};
use crate::rest::{self, Pace};
use crate::state::{Kind, State, View};
use crate::theme::Theme;
use crate::todo::List;
use std::time::Duration;

pub struct Engine {
    pub state: State,
    pub theme: Theme,
    pub focus: Clock,
    pub todo: List,
    pub power: Power,
    pub screen: Screen,
    pub touch: Touch,
    pub screen_on: bool,
    pub music_on: bool,
    pub notices_on: bool,
    pub bluetooth_on: bool,
    pub focus_card: bool,
    pub todo_card: bool,
    pub battery: Reading,
    pub card_height: f32,
}

impl Default for Engine {
    fn default() -> Self {
        Self::new()
    }
}

impl Engine {
    pub fn new() -> Self {
        let mut engine = Self {
            state: State::new(),
            theme: Theme::default(),
            focus: Clock::new(25, 5),
            todo: List::default(),
            power: Power::default(),
            screen: Screen {
                width: 390.0, height: 844.0, cutout_left: 0.0, cutout_top: 0.0, cutout_right: 0.0,
                cutout_bottom: 28.0, tablet: false,
            },
            touch: Touch::default(),
            screen_on: true,
            music_on: true,
            notices_on: true,
            bluetooth_on: true,
            focus_card: true,
            todo_card: true,
            battery: Reading { plugged: false, percent: 100 },
            card_height: 220.0,
        };
        engine.sync_ready();
        engine
    }

    fn sync_ready(&mut self) {
        self.state.set_ready(Kind::Focus, self.focus_card);
        self.state.set_ready(Kind::Todo, self.todo_card);
        self.state.set_ready(Kind::Menu, true);
        self.state.set_ready(Kind::Music, self.music_on);
        self.state.set_ready(Kind::Notice, self.notices_on);
        self.state.set_ready(Kind::Status, true);
        self.state.set_ready(Kind::Calendar, true);
        self.state.set_ready(Kind::Clips, true);
        self.state.set_ready(Kind::Launcher, true);
        self.state.set_ready(Kind::Shelf, true);
        self.state.set_ready(Kind::Pet, true);
        self.state.set_live(Kind::Focus, self.focus.live());
        self.state.set_live(Kind::Todo, self.todo_card && self.todo.left() > 0);
    }

    pub fn set_screen(&mut self, screen: Screen) {
        self.screen = screen;
    }

    pub fn set_card_height(&mut self, height: f32) {
        self.card_height = height;
    }

    pub fn apply_theme(&mut self, preset: usize) {
        self.theme.apply(preset);
    }

    pub fn set_music_live(&mut self, live: bool) {
        self.state.set_live(Kind::Music, live && self.music_on);
    }

    pub fn set_notice_live(&mut self, live: bool) {
        self.state.set_live(Kind::Notice, live && self.notices_on);
        if live && self.notices_on && self.screen_on {
            self.state.alert(Kind::Notice);
        }
        if !live {
            self.state.alert_over();
        }
    }

    pub fn battery(&mut self, reading: Reading, low: u8) -> Option<crate::power::Change> {
        self.battery = reading;
        let change = self.power.look(reading, low);
        if change.is_some() && self.screen_on {
            self.state.set_live(Kind::Status, true);
            self.state.alert(Kind::Status);
        }
        change
    }

    pub fn device_alert(&mut self) {
        if self.bluetooth_on && self.screen_on {
            self.state.set_live(Kind::Status, true);
            self.state.alert(Kind::Status);
        }
    }

    pub fn alert_over(&mut self) {
        self.state.alert_over();
        if !self.focus.live() {
            self.state.set_live(Kind::Status, false);
        }
    }

    pub fn view(&self) -> View {
        self.state.view()
    }

    pub fn frame(&self) -> Frame {
        let view = self.view();
        let (w, h) = layout::size(self.screen, view.form(), self.card_height, view.main());
        layout::place(self.screen, w, h)
    }

    pub fn pace(&self) -> Pace {
        let expanded = matches!(self.view(), View::Expanded(_));
        let live = !matches!(self.view(), View::Idle | View::Hidden);
        rest::pace(self.screen_on, expanded, live)
    }

    pub fn set_screen_on(&mut self, on: bool) {
        self.screen_on = on;
        if !on {
            self.state.close();
        }
    }

    pub fn tap(&mut self, under: Option<Kind>) {
        match self.view() {
            View::Expanded(_) => self.state.close(),
            View::Hidden => self.state.reveal(),
            _ => self.state.expand(under),
        }
    }

    pub fn swipe(&mut self, forward: bool) {
        if matches!(self.view(), View::Idle | View::Hidden) {
            return;
        }
        if !matches!(self.view(), View::Expanded(_)) {
            self.state.expand(None);
        }
        self.state.swipe(forward);
    }

    pub fn long_press(&mut self) {
        self.state.open(Kind::Menu);
    }

    pub fn close(&mut self) {
        self.state.close();
    }

    pub fn hide(&mut self) {
        self.state.hide();
    }

    pub fn reveal(&mut self) {
        self.state.reveal();
    }

    pub fn pointer_down(&mut self, x: f32, y: f32, now_ms: u64) {
        self.touch.down(x, y, now_ms);
    }

    pub fn pointer_move(&mut self, x: f32, y: f32) {
        self.touch.moved(x, y);
    }

    pub fn pointer_hold(&mut self, now_ms: u64) -> Action {
        let action = self.touch.hold(now_ms);
        if action == Action::LongPress {
            self.long_press();
        }
        action
    }

    pub fn pointer_up(&mut self, x: f32, y: f32, under: Option<Kind>) -> Action {
        let action = self.touch.up(x, y);
        match action {
            Action::Tap => self.tap(under),
            Action::SwipeLeft => self.swipe(true),
            Action::SwipeRight => self.swipe(false),
            Action::SwipeDown => self.close(),
            _ => {}
        }
        action
    }

    pub fn focus_toggle(&mut self, now: i64) {
        self.focus.toggle(now);
        self.sync_ready();
        if self.focus.live() {
            self.state.open(Kind::Focus);
        }
    }

    pub fn focus_stop(&mut self) {
        self.focus.stop();
        self.sync_ready();
    }

    pub fn focus_skip(&mut self, now: i64) -> Change {
        let change = self.focus.skip(now);
        self.sync_ready();
        change
    }

    pub fn focus_tick(&mut self, now: i64) -> Option<Change> {
        let change = self.focus.tick(now);
        self.sync_ready();
        change
    }

    pub fn todo_add(&mut self, text: &str) -> bool {
        let added = self.todo.add(text);
        self.sync_ready();
        added
    }

    pub fn todo_tick(&mut self, at: usize) {
        self.todo.tick(at);
        self.sync_ready();
    }

    pub fn load_todo(&mut self, text: &str, today: &str) {
        self.todo = List::parse(text);
        self.todo.roll(today);
        self.sync_ready();
    }

    pub fn save_todo(&self) -> String {
        self.todo.write()
    }

    pub fn set_focus_card(&mut self, on: bool) {
        self.focus_card = on;
        if !on {
            self.focus.stop();
        }
        self.sync_ready();
    }

    pub fn set_todo_card(&mut self, on: bool) {
        self.todo_card = on;
        self.sync_ready();
    }

    pub fn need_for(&self, kind: Kind) -> Option<Need> {
        cards::need(kind)
    }

    pub fn poll(&self) -> Duration {
        self.pace().poll
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::layout::Screen;

    #[test]
    fn tap_opens_and_hold_opens_settings() {
        let mut e = Engine::new();
        e.set_music_live(true);
        assert_eq!(e.view().form(), 2);
        e.tap(None);
        assert_eq!(e.view(), View::Expanded(Kind::Music));
        e.long_press();
        assert_eq!(e.view(), View::Expanded(Kind::Menu));
        e.close();
        assert_eq!(e.view().form(), 2);
    }

    #[test]
    fn swipe_moves_between_cards() {
        let mut e = Engine::new();
        e.set_music_live(true);
        e.tap(None);
        e.swipe(true);
        assert_eq!(e.view(), View::Expanded(Kind::Notice));
        e.swipe(true);
        assert_eq!(e.view(), View::Expanded(Kind::Status));
        e.swipe(true);
        assert_eq!(e.view(), View::Expanded(Kind::Focus));
        e.swipe(true);
        assert_eq!(e.view(), View::Expanded(Kind::Todo));
    }

    #[test]
    fn screen_off_closes_and_rests() {
        let mut e = Engine::new();
        e.set_music_live(true);
        e.tap(None);
        e.set_screen_on(false);
        assert!(!e.pace().draw);
        assert_ne!(e.view(), View::Expanded(Kind::Music));
    }

    #[test]
    fn layout_clears_the_cutout() {
        let mut e = Engine::new();
        e.set_screen(Screen {
            width: 390.0, height: 844.0, cutout_left: 140.0, cutout_top: 0.0, cutout_right: 140.0,
            cutout_bottom: 36.0, tablet: false,
        });
        let f = e.frame();
        assert!(f.y >= 36.0);
    }
}
