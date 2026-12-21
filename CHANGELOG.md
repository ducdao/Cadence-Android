# Changelog

All notable changes to **Cadence** are documented in this file.

## [v1.8.2] (versionCode 21) — 2026-12-21
### Fixed / Changed
- **Live-audio-only soundwave**: Wired `ExpressiveCadencePulseBar` to `isAudioActivelyPlaying` (reporting `!v.paused && !v.ended && v.readyState >= 3` immediately on `playing`, `pause`, `waiting`, and `ended` events) with a lightweight ~20fps animation loop so the waveform only animates when music is genuinely playing.

## [v1.8.1] (versionCode 20) — 2026-12-21
### Fixed
- Kept the phone's top status bar and bottom gesture navigation bar permanently visible with high-contrast light/dark icons across all modes (including the expanded YouTube player view).

## [v1.8.0] (versionCode 19) — 2026-12-21
### Fixed / Improved
- **Smooth audio in all player sizes**: Injected full-bleed player-only CSS (`100vw × 100vh`, hiding `m.youtube.com`'s topbar, comments, and related shelves) so 100% of `<video>` stays inside the viewport even in compact and mini-player stages.
- Removed Compose `.clip(RoundedCornerShape)` and offscreen `LAYER_TYPE_HARDWARE` / `scaleX` FBO overhead on `AndroidView(WebView)`, upgraded Audio-Saver quality floor to reliable `240p` (`small`), and added a true expanded YouTube player view.

## [v1.7.1] (versionCode 18) — 2026-12-21
### Changed
- Fresh verified debug build (`Cadence-1.7.1-DEBUG.apk`).

## [v1.7.0] (versionCode 17) — 2026-12-21
### Added
- **Customizable Queue BPM Presets** in Settings: add custom quick-select BPM buttons (120–210 BPM, up to 10 presets), tap any preset pill to remove it, or reset back to defaults (`150, 160, 170, 180, 190`).
- Persisted custom presets in SQLite (`DB_VERSION` 4 → 5 migration) and JSON snapshot export/import backups, updating the Queue tab's top preset row live.

## [v1.6.4] (versionCode 16) — 2026-12-21
### Changed
- Automatically include app version in debug APK filenames (`Cadence-<versionName>-DEBUG.apk`, e.g., `Cadence-1.6.4-DEBUG.apk`).

## [v1.6.3] (versionCode 15) — 2026-12-21
### Changed
- Moved the Queue tab's **Import YouTube Link** button to a full-width pill docked directly above the bottom navigation bar (inside `Scaffold`'s `bottomBar` so snackbars never overlap it).
- Automatically clear the Import dialog's URL text field after a successful import (while preserving the draft if an import fails or is cancelled).

## [v1.6.2] (versionCode 14) — 2026-12-21
### Added
- **Scan BPM** action in each song's tap-and-hold (long-press / right-click) menu on the Queue tab to run fresh single-song BPM detection with `"Scanning…"` row feedback and immediate playback speed recalculation.

## [v1.6.1] (versionCode 13) — 2026-12-21
### Fixed
- Eliminated Queue-tab audio dropouts by replacing the occluded WebView host behind `Scaffold` with a visible foreground **Now-Playing Mini-Player** docked above the bottom navigation bar (GPU-scaling the full `320×180dp` WebView into a live `112×63dp` preview).
- Configured `WebView.setRendererPriorityPolicy(RENDERER_PRIORITY_IMPORTANT, false)` and a dedicated `LAYER_TYPE_HARDWARE` layer so Android never downgrades or throttles the WebView renderer off-tab.
- Silenced unnecessary 2-second JNI telemetry ticks while off the Player tab and lowered background BPM analysis threads to `Process.THREAD_PRIORITY_BACKGROUND`.

## [v1.6.0] (versionCode 12) — 2026-12-21
### Changed
- Renamed the app, Android package (`com.droid.cadence`), composables (`CadenceApp`, `CadenceTheme`), themes, service actions, SQLite database (`cadence.db`), export filenames, and print jobs from `CadenceRun` to **Cadence**.

## [v1.5.1] (versionCode 11) — 2026-12-21
### Fixed
- Updated the compact bottom `NavigationBar` window insets to union `navigationBars`, `mandatorySystemGestures`, and `systemGestures` plus `8.dp` bottom clearance so navigation tabs stay clear of the system gesture bar.

## [v1.5.0] (versionCode 10) — 2026-12-20
### Added / Changed
- **Battery optimizations**: Audio-Saver 144p YouTube quality mode (DB v3→v4 migration), paused WebView timer sleep, zero background telemetry with a 5-second watchdog, lifecycle- and Battery-Saver-gated pulse visualizer, 250ms debounced settings persistence, and 2-way concurrent BPM scanning with an 18-second decode cap.

## [v1.4.3] (versionCode 9) — 2026-12-20
### Fixed
- Prevented video/audio auto-stopping when the app is minimized by overriding `View.onVisibilityAggregated` on `BackgroundCapableWebView`, wiring `MainActivity.onStart()`/`onStop()` hooks, and loading direct watch URLs without `&list=`.

## [v1.4.2] (versionCode 8) — 2026-12-20
### Fixed
- Upgraded off-tab YouTube WebView container from `1×1dp` to full `320×180dp` 16:9 dimensions to avoid tiny-viewport media throttling.

## [v1.4.1] (versionCode 7) — 2026-12-20
### Fixed
- Resolved audio cut-in/cut-out stuttering caused by `AudioFocus` contention between `CadencePlaybackService` and Chromium WebView, removed duplicate JS enforcement loops, and relaxed `playbackRate` drift tolerance.

## [v1.4.0] (versionCode 6) — 2026-12-20
### Added
- Background and screen-off audio playback via `BackgroundCapableWebView`, Page Visibility API shim, and `CadencePlaybackService` (`mediaPlayback` foreground service with `MediaSession` and lock-screen/notification controls).

## [v1.3.1] (versionCode 5) — 2026-12-20
### Fixed
- Added automatic 3-layer unmute for YouTube WebView playback on playback start and track switches.

## [v1.3.0] (versionCode 4) — 2026-12-20
### Fixed / Improved
- Overhauled BPM detection accuracy with 512-pt FFT log-compressed perceptual multi-band Spectral Flux, power-of-2 harmonic comb tempogram, and direct beat-grid pulse-train alignment.
- Fixed `MediaCodec.INFO_OUTPUT_FORMAT_CHANGED` sample-rate/channel handling, added NFC diacritic normalization, rejected mismatched/remix lookup hits, and cleared stale cached BPMs (DB v2→v3 migration).

## [v1.2.0] (versionCode 3) — 2026-12-20
### Added
- Support for importing any YouTube link (single songs, videos, Shorts, live streams, `youtu.be`, radio/mixes, playlists, and Android Share intents).
- Repeat modes (`REPEAT_ONE`, `REPEAT_ALL`, `OFF`) with DB v1→v2 migration.

## [v1.1.0] (versionCode 2) — 2026-12-20
### Fixed / Improved
- Added support for modern YouTube playlist JSON (`lockupViewModel`) and `/youtubei/v1/browse` continuation pagination up to 500 tracks.

## [v1.0.0] (versionCode 1) — 2026-12-20
### Added
- Initial release of **Cadence** with Material 3 Expressive adaptive layouts (phone, tablet, foldable tabletop, and desktop multi-pane).
- Customizable target running cadence (default **170 BPM**, range 120–210 BPM) with Smart Half-Time/Double-Time matching, pitch preservation, and Strict Direct scaling.
- YouTube Music WebView player and native Local Audio mode (`MediaPlayer` Sonic time-stretching), metronome click track, on-device calibration loops, SQLite persistence, JSON snapshot export/import, and printable Pace Sheets.
