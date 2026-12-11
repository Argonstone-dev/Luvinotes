# Build Instructions

## Lewat GitHub Actions (disarankan)

Push ke `main` / `master` atau jalankan workflow **Build APK** manual.
Hasilnya ada di Artifacts: `app-debug-apk`, `app-release-apk`.

Urutan yang dijalankan workflow (`.github/workflows/build.yml`):

1. Build library Rust: `cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release`
2. Generate binding Kotlin dari `.so` (UniFFI library mode)
3. `gradle assembleDebug`, lalu `gradle assembleRelease`

## Build lokal

Butuh: JDK 17, Android SDK 34 + NDK 26.1.10909125, Rust stable, Gradle 8.7+.

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked

cd player-core
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/26.1.10909125"
cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release

# Binding Kotlin. 'uniffi-bindgen' di-build dari crate ini (feature "cli"),
# BUKAN `cargo install uniffi-bindgen` -- crate itu tidak ada di crates.io.
cargo run --features cli --bin uniffi-bindgen -- generate \
  --library target/aarch64-linux-android/release/libplayer_core.so \
  --language kotlin --out-dir ../app/src/main/java --no-format
cd ..

gradle assembleDebug
```

> Repo ini tidak menyertakan `gradle-wrapper.jar`. Pakai `gradle` terpasang, atau
> jalankan `gradle wrapper --gradle-version 8.7` sekali untuk membuat wrapper.
