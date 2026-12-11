<div align="center">

# PixcleTube

**Monochromatic Liquid Glass Native Android YouTube Client**

Built with **Kotlin**, **Jetpack Compose**, **Media3 (ExoPlayer + MediaSessionService)**, **Room**, **WorkManager**, **NewPipeExtractor**, and **Haze**

[![Build PixcleTube APK](https://github.com/Yesd0/glasstube/actions/workflows/build-apk.yml/badge.svg)](https://github.com/Yesd0/glasstube/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/Yesd0/glasstube?label=APK%20Release&color=111114)](https://github.com/Yesd0/glasstube/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-18181c)](https://developer.android.com)
[![License: All Rights Reserved](https://img.shields.io/badge/License-All%20Rights%20Reserved-222228)](LICENSE)

[Download Latest APK](https://github.com/Yesd0/glasstube/releases/latest) · [Actions Builds](https://github.com/Yesd0/glasstube/actions)

</div>

---

## Screenshots

| Home Feed | Shorts | Subscriptions | Watch & Details | Fullscreen Player |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home-feed.jpg" width="180" alt="Home Feed" /> | <img src="docs/screenshots/shorts-player.jpg" width="180" alt="Shorts Player" /> | <img src="docs/screenshots/subscriptions.jpg" width="180" alt="Subscriptions" /> | <img src="docs/screenshots/watch-details.jpg" width="180" alt="Watch Details" /> | <img src="docs/screenshots/landscape-player.jpg" width="220" alt="Landscape Player" /> |

---

## Key Features

### Monochromatic Liquid Glass Design
- Deep obsidian (`#000000`) backdrop with real-time **Haze** backdrop blur, transparent edge-refractive floating pills, and crisp monochrome typography.
- **Launcher Icon Switcher:** Switch between built-in minimalist Pixel YT icons or upload a custom icon image directly from device storage in **Settings**.
- Animated **PixcleTube** launch splash (`Aditya / Om`) and customizable edge refraction levels.

### Adaptive Video Player (`Media3`)
- **Auto Quality & Manual Resolution Selector:** Automatically selects the best resolution based on live network bandwidth/transport (`Wi-Fi` vs `Cellular`), adapts smoothly on buffering stalls, and lets you manually choose any stream up to **4K (2160p)**.
- **Multi-Track Audio & Background Playback:** Switch audio tracks/languages, toggle **Audio-Only** mode, use **Picture-in-Picture (PiP)**, or cast video streams. Runs cleanly inside `MediaSessionService` with lockscreen/notification media controls and seek support.
- **Gestures & Controls:** Hold for `2x` speed (releases back to normal), fine-tune speed from **`0.1x` to `10.0x`**, pinch-to-zoom (`Original Ratio`, `Fill Screen`, up to **`10x` zoom**), optional **Landscape Ambient Lighting**, and unified categorized player settings.
- **Live Streams & Past Lives:** Watch active live broadcasts (with stream fallback) and browse **Past Live** replays on channel pages.

### Smooth Isolated Shorts Engine
- Dedicated single-`TextureView` Shorts architecture for smooth vertical paging with instant thumbnail-to-frame handoff.
- In-player **Short Settings** for **Auto/Manual Quality**, **Audio Track** switching, and **Playback Speed** (`0.5x–2.0x`).
- Personalized feed combining signed-in YouTube Shorts, subscribed/watched creators, and search interests with persisted seen-history deduplication.

### Optional YouTube Account Sync & Local Privacy
- **Works With or Without Sign-In:** Stream, search with live suggestions, subscribe locally, build custom playlists (`Watch Later` included), and resume watch history privately on-device via **Room**.
- **Optional WebView YouTube Sync:** Sign in with YouTube directly inside the built-in WebView to sync subscriptions, switch between multiple YouTube channels under one account, like videos, read/post comments, and participate in **Live Chat**.
- **Offline Downloads:** Download video + audio or audio-only tracks in the background via **WorkManager** and export saved media to device storage.

---

## Project Structure

```text
app/src/main/java/com/glasstube/app/
├── data/
│   ├── account/        # Local profiles & optional YouTube WebView session / Live Chat / Like / Sub sync
│   ├── extractor/      # NewPipeExtractor streams, channels, comments & search suggestions
│   └── local/          # Room database (History, Subscriptions, Playlists, Downloads, App Settings)
├── download/           # WorkManager background downloader & device storage export
├── player/             # Media3 PlayerManager, MediaSessionService, ChunkedRangeDataSource & StreamMediaSourceFactory
├── shorts/             # Isolated ShortsRepository & smooth VerticalPager ShortsScreen
├── ui/
│   ├── components/     # Video cards & search UI
│   ├── screens/        # Home, Search, Subscriptions, Library/Account, Settings, Channel & PlayerOverlay
│   └── theme/          # Monochrome Liquid Glass palette, refraction & ambient effects
├── GlassTubeApplication.kt
└── MainActivity.kt
```

---

## Building the APK

### GitHub Actions (Automatic CI — Phone & TV APKs)
The workflow in [build-apk.yml](.github/workflows/build-apk.yml) automatically builds and signs both APKs on every push to `main`:
1. Open the **Actions** tab → **Build PixcleTube APK**.
2. Wait for the build and `apksigner` verification steps to finish.
3. Download **`PixcleTube-phone-apk`** / **`PixcleTube-tv-apk`** from **Artifacts** or install both APKs from [Releases](https://github.com/Yesd0/glasstube/releases).

### Local Build (Android Studio / Gradle)
```bash
git clone https://github.com/Yesd0/glasstube.git
cd glasstube
gradle assemblePhoneDebug assembleTvDebug
```
- **Requirements:** JDK 21, Gradle `9.6.0`, Android SDK Platform `37.1`, Build-Tools `37.0.0`.
- **Phone APK:** `app/build/outputs/apk/phone/debug/app-phone-debug.apk`.
- **Android TV APK:** `app/build/outputs/apk/tv/debug/app-tv-debug.apk`.

---

## Disclaimer & Copyright

PixcleTube is a personal YouTube client and is not affiliated with YouTube or Google LLC.  
Copyright © 2026 Aditya / Om ([Yesd0](https://github.com/Yesd0)). All Rights Reserved — see [LICENSE](LICENSE).
