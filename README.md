# GlassTube

A personal, native Android YouTube client built with **Kotlin**, **Jetpack Compose**, **Media3 (ExoPlayer + MediaSessionService)**, **Room**, **WorkManager**, and **NewPipeExtractor** — styled in a **Monochromatic Liquid Glass** design using **Haze**.

## Features

- **No Official API Key or Google Login Required:** Fetches explore/trending feeds, paginated search results, channel pages, and direct media streams via `NewPipeExtractor`.
- **Native Adaptive Video & Quality Selector:** Uses Media3 `MergingMediaSource` to play adaptive HD video + audio streams as well as progressive and HLS live streams.
- **Background Playback & Audio-Only Mode:** Runs inside a `MediaSessionService` foreground service for lockscreen/notification media controls, audio-only streaming, and Picture-in-Picture (PiP).
- **Local Subscriptions & Watch History:** Stored privately on-device in Room (`glasstube.db`), including resume-where-you-left-off timestamps and a local subscriptions uploads feed.
- **Offline Video & Audio Downloads:** Downloads video+audio or audio-only `.m4a`/`.webm` files in the background via WorkManager and plays them offline from the Library tab.
- **Monochromatic Liquid Glass UI:** Obsidian background (`#000000`), muted monochrome surfaces, diagonal specular glass borders, and hardware-accelerated backdrop refraction via `dev.chrisbanes.haze`.

## Building the APK with GitHub Actions

This repository includes [build-apk.yml](.github/workflows/build-apk.yml) to build `app-debug.apk` on GitHub Actions (`ubuntu-latest`) automatically on every push or manual workflow run:

1. Create a new repository on GitHub (private or public).
2. Push this project directory to the `main` branch.
3. Open the **Actions** tab on GitHub -> **Build GlassTube APK** -> wait for the run to finish -> download **`GlassTube-debug-apk`** from **Artifacts**, extract `app-debug.apk`, and install it on your Android device.

## Building Locally (Android Studio / Gradle)

1. Open this directory in **Android Studio** (or generate `gradlew` with `gradle wrapper` and run `./gradlew assembleDebug`).
2. Requires Android SDK Platform 37.1 (`platforms;android-37.1`) and Build-Tools `37.0.0`.
3. Output APK path: `app/build/outputs/apk/debug/app-debug.apk`.
