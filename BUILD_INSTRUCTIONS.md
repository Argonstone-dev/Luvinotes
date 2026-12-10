# Build Instructions

## Prerequisites

1. **JDK 17** - Temurin or Oracle JDK
2. **Android SDK** - API 34, Build Tools 34.0.0, NDK r26c
3. **Rust** - Stable toolchain with `aarch64-linux-android` target
4. **Gradle 8.5+** (or use wrapper)

## Setup

```bash
# Install Rust target
rustup target add aarch64-linux-android

# Install cargo tools
cargo install cargo-ndk uniffi-bindgen

# Generate Gradle wrapper (if not present)
gradle wrapper --gradle-version 8.5
```

## Building

### Debug APK

```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

### Release APK

```bash
./gradlew assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk` (signed with debug key)

### Manual Rust Build

```bash
cd player-core
cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release
```

### Generate UniFFI Bindings

```bash
cd player-core
cargo run --release --bin uniffi-bindgen generate \
  --library ./target/aarch64-linux-android/release/libplayer_core.so \
  --language kotlin \
  --out-dir ../app/src/main/java
```

## Project Structure Details

### Rust Core (`player-core/`)

- `src/lib.rs` - Entry point, exports `create_player_engine`
- `src/player.rs` - Main playback engine using FFmpeg
- `src/subtitle.rs` - SRT/VTT subtitle parsing
- `src/ffi.rs` - FFI type definitions matching UDL
- `player.udl` - UniFFI interface definition
- `Cargo.toml` - Dependencies: ffmpeg-next, uniffi, parking_lot

### Android App (`app/`)

- `MainActivity.kt` - Edge-to-edge setup, navigation
- `player/PlayerEngine.kt` - Bridges ExoPlayer + Rust player
- `player/PlayerViewModel.kt` - State management, gestures, PiP
- `player/GestureDetector.kt` - Touch handling (seek, volume, brightness, zoom)
- `ui/theme/Theme.kt` - Material 3 themes (Light/Dark/Amoled + Dynamic)
- `ui/home/HomeScreen.kt` - Video library with grid/list, search
- `ui/player/PlayerScreen.kt` - Full-screen player with controls
- `ui/settings/SettingsScreen.kt` - Settings with M3 components
- `model/MediaLibrary.kt` - Room database for video metadata

## Key Features Implementation

### Hardware Decoding with Fallback

`PlayerEngine.kt` tries ExoPlayer first (uses MediaCodec), falls back to Rust/FFmpeg on error.

### Subtitle Support

- Embedded: FFmpeg demuxer extracts subtitle streams
- External: `subtitle.rs` parses SRT/VTT files
- Styling: `SubtitleStyle` data class with size, color, outline, background

### Gesture Controls

`GestureDetector.kt` handles:
- Horizontal swipe → seek
- Vertical swipe left → brightness
- Vertical swipe right → volume
- Double-tap left/right → ±10s
- Long press → 2x speed
- Pinch → zoom

### Background Playback & PiP

- `MediaPlaybackService` (to implement) for foreground service
- `PlayerViewModel.enterPictureInPicture()` for PiP
- MediaSession integration for lock screen controls

### Resume Playback

`PlayerViewModel.savePlaybackPosition()` stores position in SharedPreferences per URI.

## APK Size Optimization

- `arm64-v8a` only in `defaultConfig.ndk.abiFilters`
- `isMinifyEnabled = true`, `isShrinkResources = true`
- ProGuard rules keep only necessary classes
- No heavy dependencies (no Glide, no Retrofit, minimal ExoPlayer modules)

## Testing

```bash
# Unit tests
./gradlew test

# Instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest
```

## CI/CD

GitHub Actions workflow (`.github/workflows/build.yml`) builds on every push and uploads APKs as artifacts.

## License

MIT License - see LICENSE file