# RustVideoPlayer

Pemutar video Android: UI Jetpack Compose + Material 3, playback lewat Media3 (ExoPlayer),
dan **Rust core** (UniFFI) untuk parsing subtitle eksternal (.srt / .vtt).

## Arsitektur

- **UI**: Kotlin + Jetpack Compose Material 3 (dynamic color, edge-to-edge)
- **Playback**: Media3 ExoPlayer (HLS, DASH, RTSP, file lokal, stream http/https)
- **Rust core** (`player-core/`): parser SRT/VTT, diekspos ke Kotlin lewat UniFFI proc-macro
- **Build**: Gradle + cargo-ndk, arm64-v8a saja

## Fitur

- Library video dari MediaStore (grid/list, thumbnail, filter folder, search)
- Buka file lewat file picker, intent VIEW, atau URL stream
- Gesture: tap, double-tap +/-10 detik, geser kiri = brightness, kanan = volume, horizontal = seek
- Kecepatan 0.25x - 4x, aspect ratio (Fit / Fill / Zoom), rotate, screen lock
- Pilih audio track & subtitle embedded, load subtitle eksternal (.srt / .vtt) lewat Rust core
- Sleep timer, Picture-in-Picture, resume posisi terakhir
- Pengaturan: tema (System / Light / Dark / Amoled), dynamic color, PiP, ukuran subtitle

## Build

Lihat `BUILD_INSTRUCTIONS.md`. Di GitHub Actions cukup push ke `main`, APK ada di Artifacts.
