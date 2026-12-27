//! To-do: what needs doing today. Same file form as the desktop island.

const MOST: usize = 200;

#[derive(Clone, Debug, PartialEq)]
pub struct Task {
    pub text: String,
    pub done: bool,
    pub daily: bool,
}

#[derive(Debug, Default, PartialEq)]
pub struct List {
    pub day: String,
    pub tasks: Vec<Task>,
}

impl List {
    pub fn parse(file: &str) -> Self {
        let mut list = Self::default();
        for line in file.lines() {
            if let Some(day) = line.strip_prefix("day = ") {
                list.day = day.trim().into();
                continue;
            }
            let done = line.starts_with("[x] ");
            let Some(rest) = line.strip_prefix("[ ] ").or(line.strip_prefix("[x] ")) else { continue };
            let Some((kind @ ("once" | "daily"), text)) = rest.split_once(' ') else { continue };
            let text = text.trim();
            if !text.is_empty() {
                list.tasks.push(Task { text: text.into(), done, daily: kind == "daily" });
            }
        }
        list
    }

    pub fn write(&self) -> String {
        let mut out = format!("day = {}\n", self.day);
        for t in &self.tasks {
            let mark = if t.done { 'x' } else { ' ' };
            let kind = if t.daily { "daily" } else { "once " };
            out += &format!("[{mark}] {kind} {}\n", t.text);
        }
        out
    }

    pub fn add(&mut self, text: &str) -> bool {
        let text: String = text.replace('\n', " ").trim().chars().take(MOST).collect();
        if text.is_empty() {
            return false;
        }
        self.tasks.push(Task { text, done: false, daily: false });
        true
    }

    pub fn tick(&mut self, at: usize) {
        match self.tasks.get_mut(at) {
            Some(t) if t.daily => t.done ^= true,
            Some(_) => {
                self.tasks.remove(at);
            }
            None => {}
        }
    }

    pub fn left(&self) -> usize {
        self.tasks.iter().filter(|t| !t.done).count()
    }

    pub fn roll(&mut self, today: &str) -> bool {
        if today.is_empty() || self.day == today {
            return false;
        }
        if !self.day.is_empty() {
            self.tasks.retain(|t| t.daily || !t.done);
            self.tasks.iter_mut().for_each(|t| t.done = false);
        }
        self.day = today.into();
        true
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_and_writes_the_desktop_file() {
        let mut list = List::parse("day = 2026-12-27\n[ ] once  Buy milk\n[x] daily Walk\n");
        assert_eq!(list.left(), 1);
        list.tick(0);
        assert_eq!(list.tasks.len(), 1);
        list.tick(0);
        assert!(!list.tasks[0].done);
        assert!(list.add("  Call  "));
        let again = List::parse(&list.write());
        assert_eq!(again.tasks.len(), 2);
        assert!(list.roll("2026-12-28"));
        assert!(!list.tasks[0].done);
    }
}
