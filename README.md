# Cadence

**Cadence** is an Android app built with **Material 3 Expressive** design that automatically adjusts the playback speed of every song in your playlist so the beat stays locked to your exact running cadence (default **170 BPM**, customizable from **120–210 BPM**).

---

## Screenshots

### Phone (Compact Layout)

| Queue & Mini-Player | Target Cadence Player | Settings & Audio-Saver |
| :---: | :---: | :---: |
| <img src="docs/screenshots/phone-queue.png" alt="Cadence Queue tab with Now-Playing mini-player and full-width Import button" width="260" /> | <img src="docs/screenshots/phone-player.png" alt="Cadence Player tab with 170 BPM Target Cadence hero card and playback controls" width="260" /> | <img src="docs/screenshots/phone-settings.png" alt="Cadence Settings tab with Smart Half/Double-Time Match, Pitch Lock, and Audio-Saver 144p" width="260" /> |

### Tablet & Desktop (Adaptive Multi-Pane Layout)

<p align="center">
  <img src="docs/screenshots/tablet-desktop.png" alt="Cadence adaptive two-pane tablet and desktop workspace" width="840" />
</p>

---

## Features

### Dynamic Running Cadence Engine
- **Customizable Target BPM (120–210 BPM)**: Customize which quick preset buttons appear at the top of the Queue tab in **Settings** (defaults: `150`, `160`, `170`, `180`, `190`) or fine-tune step-by-step in real time.
- **Smart Half-Time / Double-Time Matching**: Automatically locks half-time or double-time songs naturally (for example, an `85 BPM` song locks to `170 BPM` at `1.00×` instead of sounding rushed at `2.00×`), with a toggle for **Strict Direct** scaling.
- **Pitch Preservation**: Keeps vocals sounding natural while speeding up or slowing down playback.
- **Configurable Speed Bounds & Adjusted Run Time**: Set custom min/max playback multipliers and see the recalculated total duration of your playlist at your target pace.

### Music Sources & Playlist Management
- **Any YouTube or YouTube Music Link**: Import full playlists (with pagination up to 500 tracks), single songs, videos, Shorts, `youtu.be` links, mixes, or share directly from the YouTube / YouTube Music app.
- **Local Audio Mode**: Import device audio files (MP3, M4A, WAV, FLAC, OGG) via file picker or drag-and-drop for offline, ultra-low-battery playback using Android's native pitch-preserving `MediaPlayer` Sonic engine.
- **Built-In Calibration Loops**: Generate on-device pulse tracks (`128`, `145`, `85`, `162 BPM`) to test cadence locking immediately with zero network access.
- **Queue Tools**: Drag-and-drop track reordering, multi-select removal, JSON playlist/BPM snapshot export & import, and printable **Pace Sheets**.

### Accurate BPM Detection & Manual Tuning
- **Automatic Multi-Stage BPM Detection**: Combines metadata lookup with on-device DSP audio analysis (512-pt FFT log-compressed multi-band Spectral Flux, power-of-2 harmonic comb tempogram, and direct pulse-train beat-grid alignment).
- **Single-Song Scan BPM**: Tap and hold (long-press or right-click) any song in the Queue tab and choose **Scan BPM** to run a fresh BPM detection for just that track.
- **Tap Tempo & Manual Override**: Tap any track's speed pill to enter a custom BPM or tap along to the beat.

### Running-Ready Playback & Battery Optimizations
- **Background & Screen-Off Playback**: Foreground `mediaPlayback` service with `MediaSession` lock-screen and notification controls (Previous, Play/Pause, Next).
- **Queue Tab Now-Playing Mini-Player**: Keeps audio playing cleanly while browsing the Queue, Library, or Settings tabs, with one-tap access back to the full Player deck.
- **Repeat Modes & Auto-Unmute**: Cycle between **Repeat 1** (loop a single song), **Repeat All**, and **Off**, with automatic unmuting on track start.
- **Cadence Metronome**: Optional synchronized rim-click metronome locked to your target BPM.
- **Battery Optimizations**: **Audio-Saver Mode** (144p YouTube video quality), automatic WebView timer sleep when paused, lifecycle- and Battery-Saver-aware animations, and low-priority background BPM scanning.

### Adaptive Large-Screen & Desktop Support
- **Material 3 Expressive Adaptive UI**:
  - **Phones (`< 600dp`)**: Bottom navigation bar with gesture-bar clearance, docked mini-player, and a full-width **Import YouTube Link** button above the navigation tabs.
  - **Tablets, Foldables & Desktop (`>= 600dp`)**: Navigation rail, resizable multi-pane layouts (2-pane and 3-pane), foldable tabletop posture, Picture-in-Picture mode, and full keyboard shortcuts (`F1` for shortcut reference, `Space`/`K` play/pause, `J`/`L` seek ±10s, `R` repeat mode, `Ctrl+I` import, `Ctrl+O` local audio).

---

## Install on Android 16+ (Sideload)

Download the latest `Cadence-<version>-DEBUG.apk` from [Releases / Tags](https://github.com/ducdao/Cadence-Android/tags) (or build from source below), then follow these 4 quick steps:

| 1. Pause Advanced Protection *(if enabled)* | 2. Allow Unknown Apps |
| :---: | :---: |
| <img src="docs/screenshots/install-step-1-advanced-protection.png" alt="Step 1: Pause Advanced Protection in Android 16 Security and privacy settings" width="300" /> | <img src="docs/screenshots/install-step-2-unknown-apps.png" alt="Step 2: Enable Allow from this source for Files or Chrome" width="300" /> |
| **Settings → Security & privacy → Advanced Protection** → pause/turn off temporarily *(skip if already off)*. | **Settings → Apps → Special app access → Install unknown apps** → pick **Files** (or **Chrome**) → toggle **ON**. |

| 3. Open APK & Install | 4. Confirm Play Protect *(if shown)* |
| :---: | :---: |
| <img src="docs/screenshots/install-step-3-install-apk.png" alt="Step 3: Open Cadence APK in Downloads and tap Install" width="300" /> | <img src="docs/screenshots/install-step-4-play-protect.png" alt="Step 4: Tap More details then Install anyway on Play Protect prompt" width="300" /> |
| Open **Files → Downloads**, tap `Cadence-1.7.0-DEBUG.apk`, and tap **Install**. | If Play Protect flags the local debug key, tap **More details → Install anyway**. |

> **After installing**: Allow **Notifications** on first launch for lock-screen controls. You can re-enable **Advanced Protection** and turn off **Install unknown apps** right afterward.

**Or install in one command via ADB** *(with USB/Wireless Debugging enabled and Advanced Protection paused)*:
```bash
adb install -r Cadence-1.7.0-DEBUG.apk
```

---

## Building from Source

### Requirements
- **JDK 17**
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`)

### Build & Test Commands
```bash
# Run all unit and Robolectric Compose UI tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew :app:lintDebug

# Build versioned debug APK -> app/build/outputs/apk/debug/Cadence-<version>-DEBUG.apk
./gradlew :app:assembleDebug
```

> **Note**: If building outside the original Android Terminal Linux VM, remove or update the `org.gradle.java.home` line in `gradle.properties` to match your local JDK 17 installation, and remove the optional `antigravity-bridge.aar` `debugImplementation` line in `app/build.gradle.kts` if that file is not present on your machine.

---

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for the full version history from `v1.0.0` to `v1.7.0`.
