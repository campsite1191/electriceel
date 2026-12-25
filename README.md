# Cove

Cove (`com.campsite1191.cove`) is a personal Android TV YouTube client built with Jetpack Compose, Material 3 Expressive, Navigation Compose, Media3, SABR, and Cronet.

## Architecture

- **Single `:app` module, 100% Kotlin**: package-by-feature layout (`browse`, `playback`, `media`, `config`, `ui`, `util`, `di`).
- **Single-activity Compose UI**: `CoveActivity` hosts `CoveNavHost` (Home, Subscriptions, Search, Channel, Library, History, Settings, Playback, Sign-in) with Material 3 Expressive TV styling, 4K-ready vector assets, and D-pad-first focus handling.
- **Playback & Networking**: Media3 ExoPlayer with SABR chunked streaming, Cronet (QUIC / HTTP/2 / Brotli) with OkHttp fallback, and memory-only Coil image loading.
- **Privacy & Storage**: No telemetry, no flash media cache, no background playback service, and sideload-only updates.

## Features

- **Browse & Search**: Home, Subscriptions, History, Playlists, Channel, Search (with built-in Android voice search and filters), and Library.
- **Playback**: SABR video/audio, live streams, captions, playback speed, auto frame rate (AFR), and quality selection.
- **Community & Filtering**: SponsorBlock, DeArrow (community titles and thumbnails), Return YouTube Dislike, AiSList channel labels, and clickbait thumbnail removal.
- **Accounts**: YouTube sign-in and account switching.

## Requirements

- Android 12+ (`minSdk 31`, English-only).
- JDK 26 and Android SDK (`compileSdk 37.1`).

## Build & Test

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 26)
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export ANDROID_SDK_ROOT=$ANDROID_HOME

# Compile Kotlin
./gradlew :app:compileDebugKotlin

# Run hermetic unit tests
./gradlew :app:testDebugUnitTest

# Run static checks (Kotlin idiom debt + ktlint)
./gradlew :app:kotlinDebt :app:ktlintCheck

# Assemble APK (default armeabi-v7a; pass -Pabi=arm64-v8a for arm64)
./gradlew :app:assembleDebug
```
