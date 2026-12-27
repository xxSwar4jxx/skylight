//! The same sixteen themes as the desktop island. What is on them is white,
//! unless the theme is paper.

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Back {
    Solid,
    /// On a phone this is a tinted pane. Live blur of other apps is not used.
    Glass,
    Picture,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Corner {
    Round,
    Cut,
    Slash,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Kit {
    Edgerunners,
    Spider,
    Hunter,
}

impl Kit {
    pub const ALL: [Self; 3] = [Self::Edgerunners, Self::Spider, Self::Hunter];

    pub fn picture(self) -> &'static str {
        match self {
            Self::Edgerunners => "edgerunners.jpg",
            Self::Spider => "spider.jpg",
            Self::Hunter => "hunter.jpg",
        }
    }
}

pub const PAPER: [u8; 3] = [255, 250, 250];
pub const LIGHT: f32 = 0.45;

pub struct Preset {
    pub name: &'static str,
    pub back: Back,
    pub tint: [u8; 3],
    pub cover: u32,
    pub line: [u8; 3],
    pub kit: Option<Kit>,
    pub snow: bool,
    pub tree: bool,
    pub ribbon: bool,
    pub angel: bool,
    pub pen: u32,
    pub corners: Option<(Corner, u32)>,
}

const fn plain(name: &'static str, back: Back, tint: [u8; 3], cover: u32) -> Preset {
    Preset {
        name, back, tint, cover, line: [255; 3], kit: None, snow: false, tree: false, ribbon: false, angel: false,
        pen: 1, corners: None,
    }
}

pub const PRESETS: [Preset; 16] = [
    plain("Black", Back::Solid, [0, 0, 0], 100),
    plain("Glass", Back::Glass, [16, 17, 22], 42),
    plain("Frosted", Back::Glass, [30, 34, 42], 64),
    plain("Clear", Back::Glass, [0, 0, 0], 26),
    plain("Graphite", Back::Solid, [30, 30, 33], 100),
    plain("Midnight", Back::Solid, [10, 18, 48], 100),
    plain("Plum", Back::Solid, [38, 14, 52], 100),
    plain("Forest", Back::Solid, [9, 36, 26], 100),
    plain("Ember", Back::Solid, [54, 16, 12], 100),
    plain("Picture", Back::Picture, [0, 0, 0], 38),
    Preset {
        name: "Edgerunners", back: Back::Picture, tint: [36, 13, 3], cover: 60, line: [252, 238, 10],
        kit: Some(Kit::Edgerunners), snow: false, tree: false, ribbon: false, angel: false, pen: 2,
        corners: Some((Corner::Cut, 42)),
    },
    Preset {
        name: "Spider-Man", back: Back::Picture, tint: [6, 3, 18], cover: 48, line: [255, 36, 60],
        kit: Some(Kit::Spider), snow: false, tree: false, ribbon: false, angel: false, pen: 2,
        corners: Some((Corner::Slash, 42)),
    },
    Preset {
        name: "Hunter x Hunter", back: Back::Picture, tint: [4, 14, 5], cover: 54, line: [168, 255, 32],
        kit: Some(Kit::Hunter), snow: false, tree: false, ribbon: false, angel: false, pen: 2,
        corners: Some((Corner::Cut, 42)),
    },
    Preset {
        name: "Christmas", back: Back::Solid, tint: [98, 10, 22], cover: 100, line: [255, 205, 110],
        kit: None, snow: true, tree: true, ribbon: false, angel: false, pen: 1, corners: None,
    },
    Preset {
        name: "Ribbon", back: Back::Solid, tint: PAPER, cover: 100, line: [218, 16, 40],
        kit: None, snow: false, tree: false, ribbon: true, angel: false, pen: 3, corners: None,
    },
    Preset {
        name: "Angel", back: Back::Solid, tint: PAPER, cover: 100, line: [132, 178, 236],
        kit: None, snow: false, tree: false, ribbon: false, angel: true, pen: 3, corners: None,
    },
];

#[derive(Clone, Debug, PartialEq)]
pub struct Theme {
    pub preset: usize,
    pub back: Back,
    pub tint: [u8; 3],
    pub cover: u32,
    pub line: [u8; 3],
    pub pen: u32,
    pub corner: Corner,
    pub round: u32,
    pub kit: Option<Kit>,
    pub snow: bool,
    pub tree: bool,
    pub ribbon: bool,
    pub angel: bool,
}

impl Default for Theme {
    fn default() -> Self {
        let mut theme = Self {
            preset: 0,
            back: Back::Solid,
            tint: [0, 0, 0],
            cover: 100,
            line: [255; 3],
            pen: 1,
            corner: Corner::Round,
            round: 42,
            kit: None,
            snow: false,
            tree: false,
            ribbon: false,
            angel: false,
        };
        theme.apply(0);
        theme
    }
}

impl Theme {
    pub fn apply(&mut self, preset: usize) {
        let i = preset.min(PRESETS.len() - 1);
        let p = &PRESETS[i];
        self.preset = i;
        self.back = p.back;
        self.tint = p.tint;
        self.cover = p.cover;
        self.line = p.line;
        self.pen = p.pen;
        self.kit = p.kit;
        self.snow = p.snow;
        self.tree = p.tree;
        self.ribbon = p.ribbon;
        self.angel = p.angel;
        match p.corners {
            Some((corner, round)) => {
                self.corner = corner;
                self.round = round;
            }
            None => {
                self.corner = Corner::Round;
                self.round = 42;
            }
        }
    }

    pub fn paper(&self) -> bool {
        self.back == Back::Solid && self.tint == PAPER
    }

    pub fn ink(&self) -> [u8; 3] {
        if self.paper() { [43, 23, 28] } else { [255, 255, 255] }
    }

    pub fn name(&self) -> &'static str {
        PRESETS[self.preset.min(PRESETS.len() - 1)].name
    }

    pub fn picture(&self) -> Option<&'static str> {
        self.kit.map(Kit::picture)
    }

    /// Fill colour with the theme's cover, as 0xAARRGGBB.
    pub fn fill_argb(&self) -> u32 {
        let a = ((self.cover.min(100) as f32 / 100.0) * 255.0).round() as u32;
        argb(a as u8, self.tint)
    }

    pub fn line_argb(&self) -> u32 {
        argb(255, self.line)
    }

    pub fn ink_argb(&self) -> u32 {
        argb(255, self.ink())
    }
}

pub fn argb(a: u8, [r, g, b]: [u8; 3]) -> u32 {
    u32::from_be_bytes([a, r, g, b])
}

pub fn names() -> Vec<&'static str> {
    PRESETS.iter().map(|p| p.name).collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sixteen_themes_match_the_desktop_names() {
        assert_eq!(PRESETS.len(), 16);
        assert_eq!(PRESETS[0].name, "Black");
        assert_eq!(PRESETS[10].name, "Edgerunners");
        assert_eq!(PRESETS[14].name, "Ribbon");
        assert_eq!(PRESETS[15].name, "Angel");
    }

    #[test]
    fn paper_themes_use_dark_writing() {
        let mut t = Theme::default();
        t.apply(14);
        assert!(t.paper());
        assert_eq!(t.ink(), [43, 23, 28]);
        t.apply(0);
        assert!(!t.paper());
        assert_eq!(t.ink(), [255, 255, 255]);
    }

    #[test]
    fn a_kit_brings_its_own_corners() {
        let mut t = Theme::default();
        t.apply(10);
        assert_eq!((t.corner, t.round, t.picture()), (Corner::Cut, 42, Some("edgerunners.jpg")));
        t.apply(11);
        assert_eq!(t.corner, Corner::Slash);
        t.apply(1);
        assert_eq!((t.corner, t.back), (Corner::Round, Back::Glass));
    }
}
