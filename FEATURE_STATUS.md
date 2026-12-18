# Feature Status — Aether Files

This document strictly separates features **implemented & verified in host JVM/Robolectric builds** from capabilities that **require a physical Android device or booted Android emulator** for full runtime/hardware validation.

---

## Verification Legend

- **Host-Verified**: Implemented in Kotlin/Compose and verified by compilation, Lint, Debug APK assembly, and passing JVM/Robolectric unit or Compose UI tests.
- **Compiled / Requires Device or Emulator**: Implemented using real Android SDK / Media3 / Keystore / Hardware APIs and verified to compile, but runtime execution depends on physical device hardware, real media codecs, OS consent prompts, or an Android emulator.

---

## Feature Matrix

| Feature Area | Capability | Status | Notes |
| --- | --- | --- | --- |
| **File Categorization & Search** | Category classification, sorting, hidden filter, scoped search, non-conflicting names | Host-Verified | Verified in `DomainAndStorageUnitTest` |
| **Duplicate Detection** | SHA-256 byte-content duplicate grouping (never filename-only) | Host-Verified | Verified in `DomainAndStorageUnitTest` |
| **Room Persistence** | Indexed files, search history, starred, recent, custom collections, trash, audio queue, video positions | Host-Verified | Verified in `DatabaseAndTrashTest` |
| **Trash / Soft Delete** | 30-day retention tracking, restore, permanent delete, WorkManager cleanup | Host-Verified (Trash metadata/restore) / Device-only (MediaStore URI deletion consent) | `DatabaseAndTrashTest` verifies file staging/restore/purge; OS `createTrashRequest` requires Android 11+ device UI |
| **MediaStore, All Files Access & SAF Browser** | `MANAGE_EXTERNAL_STORAGE` status check (`Environment.isExternalStorageManager()`), scoped-media fallback, `ACTION_OPEN_DOCUMENT_TREE` persistent tree management & revocation, shared-storage root browsing (skipping `/Android/data` & `/Android/obb`) | Compiled / Requires Device or Emulator | Requires live MediaStore provider, Android 11+ OS All Files Access toggle, and SAF folder picker |
| **Unified Thumbnail Pipeline** | Shared `FileThumbnail` across List/Grid/Recent/Search using Coil + `VideoFrameDecoder` (`videoFramePercent(0.15)`), content/SAF/`file://` URI support, versioned cache keys (`uri\|dateModified\|size\|maxPx\|type`), quality & toggle settings, fallback icons | Host-Verified (component rendering, image/video candidate classification, settings persistence, failure telemetry) / Device-only (live hardware image/video frame decode) | Verified in `DomainAndStorageUnitTest` and `AetherUiRobolectricTest` |
| **File Operations & Gestures** | Copy, move, rename, share (`FileProvider`), PDF (`PdfRenderer`) & text viewer, non-destructive horizontal swipe-to-reveal actions, long-press multi-select, configurable double-tap, pull-to-refresh | Host-Verified (swipe-reveal non-destructive behavior & settings) / Device-only (`ContentResolver`/`DocumentFile` I/O & `PdfRenderer`) | Verified in `AetherUiRobolectricTest` (`fileListRow_swipeRevealsActionWithoutAutoTriggering`) |
| **Smart Clean Analyzer** | App cache analysis, large files, old downloads, empty folders, duplicate review with explicit confirmation | Compiled / Requires Device or Emulator | Confirmation dialogs enforced; real filesystem scan runs on device |
| **Audio Player Engine** | `AudioPlaybackService` (`MediaSessionService`), persistent queue restore, speed/pitch, shuffle/repeat, sleep timer, crossfade | Host-Verified (queue restore & speed/pitch) / Device-only (foreground audio & MediaSession notification) | Verified in `AudioAndVideoPlayerTest` (Robolectric) |
| **PCM Visualizer** | `PcmVisualizerAudioProcessor` 16-band FFT/RMS without `RECORD_AUDIO` | Host-Verified | Verified with direct PCM sine wave in `AudioAndVideoPlayerTest` |
| **Hardware Audio Effects** | `Equalizer`, `BassBoost`, `Virtualizer` via audio session ID | Compiled / Requires Device or Emulator | Hardware DSP session availability varies by OEM device |
| **Video Player Engine** | ExoPlayer, gestures (seek/brightness/volume/double-tap), lock mode, aspect cycling, subtitles, PiP, `AmbientLightExtractor` | Host-Verified (aspect/repeat state) / Device-only (hardware surface decode & PiP window) | Verified in `AudioAndVideoPlayerTest` |
| **Safe Folder Security** | PBKDF2-HMAC-SHA256 PIN setup/verify, AES-256-GCM encryption/decryption, wrong PIN rejection, auto-lock on `ON_STOP` | Host-Verified (PIN + AES-GCM round-trip + Lock UI) / Device-only (Hardware Keystore TEE & `BiometricPrompt`) | Verified in `SafeFolderCryptoTest` and `AetherUiRobolectricTest` |
| **Independent Themes** | Global theme (`Light`/`Dark`/`AMOLED`/`Dynamic`/`Glass`/`Midnight`) decoupled from Audio Player theme | Host-Verified | Verified in `AetherUiRobolectricTest` |
| **Navigation Customization** | Layout styles (Bottom Bar / Navigation Rail / Drawer-Only), destination reordering & visibility with `"More"` overflow, label modes, compact bar, drawer/tab swipe toggles, Restore Defaults | Host-Verified | Verified in `AetherUiRobolectricTest` (`navigationCustomizationScreen_reordersTogglesAndRestoresDefaults` & DataStore test) |
| **Performance Telemetry** | `FrameMetricsReporter` (`JankStats`), `PerformanceModeController` jank auto-degradation, `NavigationMetrics`, `ThumbnailMetrics` (cache hits, errors, failure count) | Host-Verified (telemetry aggregation & degradation logic) / Device-only (live `JankStats` GPU frame timings & Macrobenchmark) | Verified in `DomainAndStorageUnitTest`; `:benchmark` compiles via `:benchmark:compileDebugKotlin` |
| **APK Build & CI** | Debug APK build, Android Lint, and GitHub Actions CI & Performance workflows | Host-Verified (`testDebugUnitTest`, `lintDebug`, `assembleDebug`) | CI workflows ready in `.github/workflows/` |
