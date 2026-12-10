# RustVideoPlayer

Lightweight Android video player with Rust playback core (FFmpeg) and Material 3 Jetpack Compose UI.

## Architecture

- **Core**: Rust crate (`player-core`) using `ffmpeg-next` for decoding, exposed via UniFFI
- **Bridge**: Auto-generated Kotlin bindings from UniFFI
- **UI**: Kotlin + Jetpack Compose Material 3 (dynamic color, edge-to-edge)
- **Build**: Gradle + Cargo, arm64-v8a only, R8/minify enabled

## Features

- Plays MP4, MKV, AVI, WebM, MOV, FLV, TS, HEVC, VP9, AV1
- Hardware decoding with software fallback
- Subtitles: embedded + external (.srt, .ass, .vtt)
- Multiple audio/subtitle track selection
- Playback speed 0.25x–4x
- Gesture controls (brightness, volume, seek, zoom, 2x long-press)
- Aspect ratio modes
- Resume playback, PiP, background audio
- Open from storage, intent, network URLs
- Screen lock, sleep timer
- Folder library with thumbnails, search
- Settings: theme, dynamic color, decoder, subtitle style

## Building

### Prerequisites

- Rust 1.75+ (`rustup target add aarch64-linux-android`)
- Android SDK/NDK (API 24+)
- JDK 17
- `cargo install cargo-ndk uniffi-bindgen`

### Debug Build

```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

### Release Build

```bash
./gradlew assembleRelease
```

## Project Structure

```
RustVideoPlayer/
├── player-core/           # Rust crate (UniFFI)
│   ├── src/
│   │   ├── lib.rs
│   │   ├── player.rs
│   │   ├── subtitle.rs
│   │   └── ffi.rs
│   ├── Cargo.toml
│   └── player.udl         # UniFFI interface definition
├── app/                   # Android app
│   ├── src/main/
│   │   ├── java/com/rustvideoplayer/
│   │   │   ├── MainActivity.kt
│   │   │   ├── player/
│   │   │   │   ├── PlayerEngine.kt
│   │   │   │   ├── PlayerViewModel.kt
│   │   │   │   └── GestureDetector.kt
│   │   │   ├── ui/
│   │   │   │   ├── home/
│   │   │   │   ├── player/
│   │   │   │   └── settings/
│   │   │   └── model/
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── .github/workflows/build.yml
```

## License

MIT