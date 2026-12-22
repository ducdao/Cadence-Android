# Changelog

All notable changes to **Cadence** are documented in this file.

## [v1.10.8] (versionCode 46) — 2026-12-21
### Fixed
- **Eliminated intermittent black screen on launch**: Deferred Chromium `WebView` initialization in `MainActivity` until after Frame 1 commits (`window.decorView.post`) and deferred YouTube stage mounting until playback, Live BPM scan, or the Player tab is activated.
- **Activity resume & visibility lifecycle**: Defaulted `BackgroundCapableWebView.keepPlayingInBackground` to `false` when paused, woke and invalidated the WebView in `onAppForegrounded()` / `onWindowResumed()`, invalidated `window.decorView` in `onResume()`, and reset stale fullscreen state on launcher relaunch.
- **Themed window backgrounds**: Added explicit light (`#FFF1EC`) and night (`#231917`) `android:windowBackground` themes so cold launches never flash black before Compose renders.

## [v1.10.7] (versionCode 45) — 2026-12-21
### Fixed
- **Seamless zero-reparent tab switching**: Moved the compact phone YouTube `WebView` into a single permanently keyed `160dp`-tall dock host shared across all 4 tabs (`Queue`, `Player`, `Library`, `Settings`) so switching tabs never calls `removeView`/`addView` or triggers Chromium `onDetachedFromWindow()` audio cutouts.
- Removed full-screen tab-switch `expressiveEnter` `graphicsLayer` animations from `Library`, `Settings`, and the Player hero card.

## [v1.10.6] (versionCode 44) — 2026-12-21
### Fixed
- **Smooth Queue-tab steady-state audio**: Upgraded `YouTubeMiniPlayerStage` from `128dp × 72dp` to a full-width, unclipped `160dp`-tall `FrameLayout` stage above Chromium and YouTube mobile web's `200×140` visible-video threshold, and disabled idle `LazyColumn` fade `GraphicsLayer`s (`fadeInSpec = null, fadeOutSpec = null`).

## [v1.10.5] (versionCode 43) — 2026-12-21
### Fixed
- Stripped idle `graphicsLayer`, `AnimatedContent`, and `AnimatedVisibility` layers from Queue song rows, preset chips, and `CompactNowPlayingMiniBar`, suppressed non-interactive YouTube player chrome overlays in mini-mode, and relaxed off-tab JS watchdog polling to `4s`.

## [v1.10.4] (versionCode 42) — 2026-12-21
### Fixed
- Removed ancestor Compose `graphicsLayer` and rounded-clip `Surface` wrappers above both `YouTubeMiniPlayerStage` and `YouTubeMusicWebPlayerStage`, detached `expressiveEnter`'s layer once settled, and skipped redundant steady-state 2-second YouTube telemetry recompositions.

## [v1.10.3] (versionCode 41) — 2026-12-21
### Added
- **Snappy Material 3 Expressive motion** (`CadenceMotion`): High-stiffness spring and effect tokens (~130–200ms) powering the Play/Pause circle-to-squircle shape morph, directional rolling BPM counter, morphing toggle/preset pills, tactile icon press-squish, and animated Settings icon badges.

## [v1.10.2] (versionCode 40) — 2026-12-21
### Added
- **Expanded Material Design iconography**: Added 17 Material Design 24dp vector icons to `CadenceIcons` and wired icons across Queue menus/pills/rows, Player Deck transport & toggle controls, Library cards/menus, Settings cards/tools, Offline banner, and every dialog.

## [v1.10.1] (versionCode 39) — 2026-12-21
### Changed
- **Launcher icon refresh**: Updated the adaptive launcher icon (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`) to match the README banner (`#445E91` tile + centered white `PulseWave` mark with Android themed monochrome support).

## [v1.10.0] (versionCode 38) — 2026-12-21
### Added
- **Rename Playlist**: Added **Rename Playlist** to both the Queue and Library 3-dot (`⋮`) menus with `RenamePlaylistDialog` and persistent SQLite updates.

## [v1.9.13] (versionCode 37) — 2026-12-21
### Fixed / Added
- **Pace Sheet PDF & In-App Preview**: Rewrote `CadencePrintHelper` to use Android's `PrintedPdfDocument` with an explicit opaque white page background, multi-page pagination, and aligned table columns, and added an instant in-app **Run Pace Sheet** preview dialog from Queue **⋮ → Pace Sheet** with a **Print / Save PDF** action.

## [v1.9.12] (versionCode 36) — 2026-12-21
### Changed
- Cleaned up Queue song row secondary text by removing `"YT Music"` and duplicate BPM readouts so rows show `Artist · Original → Adjusted Duration`.

## [v1.9.11] (versionCode 35) — 2026-12-21
### Added / Improved
- **Full-width Queue rows on phone**: Removed the extra `12.dp` desktop scrollbar gutter on compact viewports so song rows span the full width of the Queue pane.
- **Animated live drag-to-reorder on Queue**: Grabbing any song's left drag handle immediately lifts the card with haptic feedback and swaps songs live while displaced rows smoothly spring-animate (`Modifier.animateItem`).

## [v1.9.10] (versionCode 34) — 2026-12-21
### Changed
- Moved the full-width **Import YouTube Link** button from the Queue tab to the **Library** tab right above **Export** and **Restore**, and removed the standalone `"YouTube"` header button from Library.

## [v1.9.9] (versionCode 33) — 2026-12-21
### Changed
- Raised the default **Max Speed Multiplier** from `1.60×` to **`1.75×`** (including SQLite `DB_VERSION` 7 → 8 migration upgrading legacy `1.60×` defaults while preserving custom user settings).

## [v1.9.8] (versionCode 32) — 2026-12-21
### Changed
- Updated the Queue tab's multiplier bubble to show each song's **original BPM** (e.g., `140 BPM`, `½× · 85 BPM`) instead of repeating the target BPM.

## [v1.9.7] (versionCode 31) — 2026-12-21
### Added / Improved
- **Animated live drag-to-reorder on Library**: Added smooth spring placement animations (`Modifier.animateItem`) when moving playlists up/down and live tap-and-hold drag reordering (`detectDragGesturesAfterLongPress` + grip handle drag) with visual lift, haptic feedback, and edge auto-scroll.

## [v1.9.6] (versionCode 30) — 2026-12-21
### Changed
- Standardized `"re-scan"` / `"Re-scan"` wording across UI, docs, and comments to `"rescan"` / `"Rescan"`.

## [v1.9.5] (versionCode 29) — 2026-12-21
### Added
- **Sequential Live-Listening Rescan All BPMs**: Tapping **Rescan All BPMs** now opens a confirmation dialog showing song count and estimated duration, then listens through each song one at a time down the playlist at `1.0×` speed with live `(N/Total)` banner progress and an `isPageLoading` handoff guard.

## [v1.9.4] (versionCode 28) — 2026-12-21
### Added
- **Library Playlist Reordering**: Added persistent `sort_order` in SQLite (`DB_VERSION` 6 → 7 migration), JSON snapshot order preservation, and **Move Up / Move Down** overflow controls on Library playlists.

## [v1.9.3] (versionCode 27) — 2026-12-21
### Fixed / Improved
- **Live BPM Scan DSP Upgrades** (benchmarked against 140 BPM Vinahouse remix `sSO-0fvKCQQ`):
  - Switched WebView Web Audio listener from clipped `getByteFrequencyData` (`-30 dB` cap) to unclipped `getFloatFrequencyData` converted to linear amplitude.
  - Upgraded `Visualizer(0)` native listener to callback-driven `OnDataCaptureListener` to eliminate duplicate-frame polling aliasing.
  - Added tempo-altering variant matching (`remix` / `sped up` / `nightcore` / `vinahouse`) so remix links don't fall back to slow ballads.

## [v1.9.2] (versionCode 26) — 2026-12-21
### Added
- **Customizable BPM Scan Listen Duration** (`5s–30s`, default **`15s`**): Adjustable directly inside the Live Listening Banner, BPM Editor dialog, and Settings tab, persisted in SQLite (`DB_VERSION` 5 → 6 migration) and JSON snapshots.

## [v1.9.1] (versionCode 25) — 2026-12-21
### Fixed / Improved
- **CJK & 170 BPM Accuracy Fixes** (benchmarked against 170 BPM track `dy90tA3TT1c` — YOASOBI - Monster):
  - Fixed `foldForMatch` to preserve Unicode/CJK characters, extract Japanese quoted titles (`「...」`) and bilingual parentheticals, and reject empty substring matches.
  - Extended 3:2 dotted-quarter subharmonic disambiguation up to `126 BPM` so fast 170 BPM songs aren't pulled down to `113.3 BPM`.

## [v1.9.0] (versionCode 24) — 2026-12-21
### Added
- **Live-Listening BPM Detection**: **Scan BPM (Listen)** now plays YouTube songs at unmodified `1.00×` speed to hear the real beat before setting BPM, using 3-tier audio capture (read-only WebView `captureStream()` Web Audio → Android `Visualizer(0)` digital output mix → `AudioRecord` 22.05 kHz microphone fallback) feeding the shared `AudioBpmAnalyzer` harmonic comb & beat-grid engine.

## [v1.8.4] (versionCode 23) — 2026-12-21
### Added
- **Delete Playlist** action inside the Queue tab's 3-dot (`⋮`) overflow menu with a confirmation dialog.

## [v1.8.3] (versionCode 22) — 2026-12-21
### Fixed
- **Queue → Player tab playback continuity**: Guarded against Chromium `AwContents.onDetachedFromWindow()` pausing HTML5 `<video>` during tab reparenting with a `2.5s` `__cadenceLastReparentAt` protection window plus immediate and `180ms` safety resume.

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
