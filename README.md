<p align="center">
  <img src="docs/screenshots/cadence-banner.png" alt="Cadence — 170 BPM Running Cadence Music Player" width="880" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026–36)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.3" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose Material 3 Expressive" />
  <img src="https://img.shields.io/badge/Version-v1.9.13-3F5AA9?style=for-the-badge" alt="Version v1.9.13" />
</p>

<p align="center">
  <a href="#app-tour"><b>App Tour</b></a> ·
  <a href="#how-it-works"><b>How It Works</b></a> ·
  <a href="#features-at-a-glance"><b>Features</b></a> ·
  <a href="#install-on-android-16-sideload"><b>Install (Android 16+)</b></a> ·
  <a href="#build-from-source"><b>Build</b></a> ·
  <a href="CHANGELOG.md"><b>Changelog</b></a>
</p>

---

## App Tour

### Phone Experience

| Queue & Mini-Player | Target Cadence Player | Custom Presets & Settings |
| :---: | :---: | :---: |
| <img src="docs/screenshots/phone-queue.png" alt="Queue tab with custom BPM presets, speed pills, Now-Playing mini-player, and full-width Import button" width="265" /> | <img src="docs/screenshots/phone-player.png" alt="Player tab with 170 BPM hero card, live soundwave, quick pills, and playback controls" width="265" /> | <img src="docs/screenshots/phone-settings.png" alt="Settings tab with customizable Queue BPM presets, Pitch Lock, and Audio-Saver 240p" width="265" /> |
| *Custom BPM presets, per-song speed pills, docked mini-player & thumb-friendly Import button* | *170 BPM hero card, active-audio soundwave, `Smart ½×`, `Pitch`, `Repeat 1` & `Click` pills* | *Customize Queue BPM pills, vocal pitch lock, Audio-Saver 240p & speed bounds* |

### Import Any Link & Fine-Tune BPM

| Import Any YouTube Link | Manual & Tap-Tempo BPM Editor |
| :---: | :---: |
| <img src="docs/screenshots/phone-import-dialog.png" alt="Import any YouTube or YouTube Music song, video, Shorts, or playlist link" width="280" /> | <img src="docs/screenshots/phone-bpm-editor.png" alt="Set Song BPM dialog with live 128 BPM to 170 BPM multiplier preview and Tap Along to Beat" width="280" /> |
| *Paste playlists (up to 500 tracks), songs, Shorts, `youtu.be`, or share directly from YouTube* | *Tap any speed pill to edit BPM, tap along to the beat, or long-press a row to **Scan BPM*** |

### Adaptive Tablet & Desktop Workspace

<p align="center">
  <img src="docs/screenshots/tablet-desktop.png" alt="Adaptive two-pane tablet and desktop workspace with Navigation Rail and draggable split divider" width="840" />
</p>

<p align="center"><em>Navigation Rail · Resizable 2-pane & 3-pane layouts · Foldable tabletop posture · Picture-in-Picture · Full keyboard shortcuts (<code>F1</code>)</em></p>

---

## How It Works

```mermaid
flowchart LR
    A["YouTube Link / Local Audio"] --> B["Playlist & Track Parser"]
    B --> C["Multi-Stage BPM Detector<br/>Metadata + 512-pt FFT Spectral Flux<br/>+ Beat-Grid Alignment"]
    C --> D["Smart Tempo Engine<br/>Target 120–210 BPM<br/>Half/Double-Time Lock"]
    D --> E["Pitch-Preserved Playback<br/>Full-Bleed WebView or<br/>Native MediaPlayer Sonic"]
```

### Smart Half-Time Lock Example (Target: `170 BPM`)

| Original Track BPM | Smart `½×` Mode *(Default)* | Strict Direct Mode | Feel on a Run |
| :---: | :---: | :---: | :--- |
| **85 BPM** | **`1.00×`** *(2 steps / beat)* | `2.00×` | Natural groove without chipmunk rush |
| **128 BPM** | **`1.33×`** *(Direct)* | `1.33×` | Upbeat tempo lock |
| **140 BPM** | **`1.21×`** *(Direct)* | `1.21×` | Smooth cadence lift |
| **170 BPM** | **`1.00×`** *(Exact)* | `1.00×` | Native stride match |

---

## Features at a Glance

| Area | Capabilities |
| :--- | :--- |
| **Tempo Engine** | Customizable target **120–210 BPM** (default **170**), **Smart ½×/2×** or **Strict Direct** scaling, **Vocal Pitch Lock**, min/max speed clamps, adjusted run-time totals, and synced **Metronome Click**. |
| **Music Sources** | **YouTube / YouTube Music** (playlists up to 500 tracks, single songs, videos, Shorts, `youtu.be`, Share intents), **Local Audio** (MP3/M4A/WAV/FLAC/OGG via picker or drag-and-drop), and on-device **Calibration Loops**. |
| **BPM Detection** | Automatic metadata + **512-pt FFT Spectral Flux** DSP analysis, long-press **Scan BPM** for a single song, full-playlist rescan, and **Tap Tempo** manual override. |
| **Playback & Battery** | Screen-off **Foreground Service** with lock-screen controls, auto-unmute, **Repeat 1 / All / Off**, live-audio-only soundwave, **Audio-Saver (240p)**, paused WebView sleep, and low-priority background BPM scanning. |
| **Queue & Backup** | Customizable **Queue BPM Presets** in Settings, drag-and-drop track reorder, multi-select delete, **JSON backup/restore**, and printable **PDF Pace Sheets**. |

<details>
<summary><b>Keyboard Shortcuts (Tablet & Desktop — press <code>F1</code> in app)</b></summary>

| Shortcut | Action |
| :--- | :--- |
| `Space` / `K` | Play / Pause |
| `J` / `L` | Seek `-10s` / `+10s` |
| `R` | Cycle Repeat Mode (`Repeat 1` / `All` / `Off`) |
| `Ctrl` + `↑` / `↓` | Step Target BPM `+5` / `-5` |
| `Ctrl` + `I` / `O` | Import YouTube Link / Open Local Audio |
| `F1` | Open Shortcuts Reference |

</details>

---

## Install on Android 16+ (Sideload)

Download the latest `Cadence-<version>-DEBUG.apk` from [Releases / Tags](https://github.com/ducdao/Cadence-Android/tags) (or build from source below), then follow these 4 steps:

| 1. Pause Advanced Protection *(if enabled)* | 2. Allow Unknown Apps |
| :---: | :---: |
| <img src="docs/screenshots/install-step-1-advanced-protection.png" alt="Step 1: Pause Advanced Protection in Android 16 Security and privacy settings" width="300" /> | <img src="docs/screenshots/install-step-2-unknown-apps.png" alt="Step 2: Enable Allow from this source for Files or Chrome" width="300" /> |
| **Settings → Security & privacy → Advanced Protection** → pause/turn off temporarily *(skip if already off)*. | **Settings → Apps → Special app access → Install unknown apps** → pick **Files** (or **Chrome**) → toggle **ON**. |

| 3. Open APK & Install | 4. Confirm Play Protect *(if shown)* |
| :---: | :---: |
| <img src="docs/screenshots/install-step-3-install-apk.png" alt="Step 3: Open Cadence APK in Downloads and tap Install" width="300" /> | <img src="docs/screenshots/install-step-4-play-protect.png" alt="Step 4: Tap More details then Install anyway on Play Protect prompt" width="300" /> |
| Open **Files → Downloads**, tap `Cadence-1.9.13-DEBUG.apk`, and tap **Install**. | If Play Protect flags the local debug key, tap **More details → Install anyway**. |

> **After installing**: Allow **Notifications** on first launch for lock-screen controls. You can re-enable **Advanced Protection** and turn off **Install unknown apps** immediately afterward.

**One-command ADB install** *(with USB/Wireless Debugging enabled and Advanced Protection paused)*:
```bash
adb install -r Cadence-1.9.13-DEBUG.apk
```

---

## Build from Source

Requires **JDK 17** and **Android SDK 36** (`minSdk = 26`).

```bash
./gradlew testDebugUnitTest   # 47 unit + Compose UI tests
./gradlew :app:lintDebug      # Android Lint (0 errors)
./gradlew :app:assembleDebug  # -> app/build/outputs/apk/debug/Cadence-<version>-DEBUG.apk
```

> **Note**: Outside the original Android Terminal Linux VM, update or remove `org.gradle.java.home` in `gradle.properties` for your local JDK 17, and remove the optional `antigravity-bridge.aar` `debugImplementation` line in `app/build.gradle.kts` if absent.

---

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for the complete version history (`v1.0.0` → `v1.9.13`).
