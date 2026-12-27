//! Island logic that does not belong to one system: which card is shown, how
//! the island sits under a camera, how a finger maps to the mouse, and the
//! cards that work without a desktop.
//!
//! The Windows, macOS and Linux island still lives in `skylight`. This crate
//! is the part an Android shell can share without taking on the compositor.

pub mod cards;
pub mod engine;
pub mod focus;
pub mod gesture;
pub mod layout;
pub mod power;
pub mod rest;
pub mod state;
pub mod theme;
pub mod todo;

#[cfg(target_os = "android")]
mod jni;

pub use engine::Engine;
pub use state::{Kind, State, View};
