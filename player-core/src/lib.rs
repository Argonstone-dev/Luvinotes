//! Rust playback core using FFmpeg
//! Exposed to Kotlin via UniFFI

mod player;
mod subtitle;
mod ffi;

use uniffi::export;
use player::PlayerEngine;

#[export]
fn create_player_engine() -> PlayerEngine {
    PlayerEngine::new()
}
