# Aether Files

**Aether Files** is a native Android file manager built from scratch with **Kotlin**, **Jetpack Compose**, **Material 3**, **Media3 (ExoPlayer + MediaSessionService)**, **Room**, **DataStore Preferences**, **WorkManager**, **Android Keystore + BiometricPrompt**, **JankStats**, and **Macrobenchmark / Baseline Profiles**.

- **Application ID**: `com.aistudio.aetherfiles.kvnrxp`
- **Package Namespace**: `com.example`
- **SDK Targets**: `minSdk 24` · `compileSdk 37` · `targetSdk 37`
- **Build Toolchain**: Gradle `9.3.1` · Android Gradle Plugin `9.1.1` · Kotlin `2.4.21` · Compose BOM `2026.06.01`

---

## Core Capabilities

1. **Files by Google–Inspired Storage Experience**
   - Home hub with live search bar, scoped history/chips, category summaries (`Downloads`, `Images`, `Videos`, `Audio`, `Documents`, `Apps`, `Folders`), Collections (`Starred`, `Safe Folder`, `Custom`), and storage volume usage cards.
   - Real MediaStore indexing + Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE` / `DocumentFile`) folder browsing and persistent URI permissions.
   - Conflict-aware copy, move, rename, share (`FileProvider`), multi-selection bar, internal PDF (`PdfRenderer`) & text/Markdown viewer, and 30-day soft-delete Trash bin with WorkManager auto-purge.
   - Smart Clean dashboard analyzing real caches, large files, old downloads, empty folders, and SHA-256 byte-verified duplicates.

2. **Dedicated Media3 Audio & Video Engines**
   - **Audio Player**: Background `MediaSessionService` (`AudioPlaybackService`) with persistent notification controls, interactive queue (add, play next, reorder, remove), shuffle/repeat, variable speed & pitch (`0.5x–2.5x`), sleep timer, gapless playback & crossfade, hardware `AudioEffect` (`Equalizer`, `BassBoost`, `Virtualizer` bound to audio session ID), and a PCM FFT/RMS spectrum visualizer (`PcmVisualizerAudioProcessor`) requiring zero `RECORD_AUDIO` permission.
   - **Video Player**: Hardware-accelerated ExoPlayer view with gesture controls (horizontal seek, left brightness, right volume, double-tap seek/pause), lock mode, aspect-ratio cycling (`Fit`, `Fill`, `Zoom`, `16:9`, `4:3`), subtitle track toggles, Picture-in-Picture (`PiP`), playback position resume in Room, and reactive ambient edge glow (`AmbientLightExtractor`).

3. **Safe Folder (AES-256-GCM + Android Keystore)**
   - Imports & encrypts user files and generated image thumbnails inside `context.noBackupFilesDir/safe_vault` using Android Keystore `AES/GCM/NoPadding` (`256-bit` key).
   - Protected by salted PBKDF2-HMAC-SHA256 PIN (`120,000` iterations) and optional `BiometricPrompt`, `FLAG_SECURE` screenshot blocking while unlocked, auto-lock on `ON_STOP` / screen leave, and verified restore/delete actions.

4. **Independent Theming & Performance Engine**
   - Separate Global Theme (`Light`, `Dark`, `AMOLED`, `Dynamic`, `Glass`, `Midnight`) and independent Audio Player Theme (`Dark Glass`, `Warm Vinyl`, `Neon Studio`, `Minimal Light`, `Classic Matte`), plus accent palettes, glass intensity, corner radius, and animation scaling.
   - Real-time telemetry via `StartupMetrics` (TTID/TTFD + `reportFullyDrawn()`), `FrameMetricsReporter` (AndroidX `JankStats`), `NavigationMetrics`, `StorageScanMetrics`, `ThumbnailMetrics`, `PlayerStartupMetrics`, and automatic `PerformanceModeController` degradation under sustained jank.
   - Built-in **Performance Diagnostics** screen displaying live measured host/device metrics and interactive stress checks.

---

## Local Build & Verification Commands

```bash
# Make Gradle wrapper executable (Linux/macOS)
chmod +x gradlew

# Run all 21 JVM unit and Robolectric Compose UI tests
./gradlew :app:testDebugUnitTest

# Compile the Macrobenchmark & Baseline Profile module
./gradlew :benchmark:compileDebugKotlin

# Run Android Lint on :app
./gradlew :app:lintDebug

# Build the signed debug APK (outputs app/build/outputs/apk/debug/app-debug.apk)
./gradlew :app:assembleDebug
```

> **Note on `debug.keystore`**: `.gitignore` excludes binary `debug.keystore` while tracking `debug.keystore.base64`. Before running `./gradlew :app:assembleDebug` on a fresh clone, decode `debug.keystore.base64` (`base64 -d debug.keystore.base64 > debug.keystore`), or let the included GitHub Actions workflows do this automatically.

---

## Documentation Index

- [`PROJECT_ARCHITECTURE.md`](PROJECT_ARCHITECTURE.md) — Clean modular layers, dependency graph, and component map
- [`IMPLEMENTATION_PLAN.md`](IMPLEMENTATION_PLAN.md) — Engineering phases and build milestones
- [`FEATURE_STATUS.md`](FEATURE_STATUS.md) — Honest status matrix of verified vs device-only features
- [`PERFORMANCE_TEST_PLAN.md`](PERFORMANCE_TEST_PLAN.md) — Frame pacing, startup, scan, thumbnail, and player test methodology
- [`SMOOTHNESS_TEST_REPORT.md`](SMOOTHNESS_TEST_REPORT.md) — Host-verified unit/Robolectric smoothness checks vs physical-device gaps
- [`PERFORMANCE_RESULTS.md`](PERFORMANCE_RESULTS.md) — Exact measured outputs and non-fabricated benchmark boundaries
- [`ANDROID_PERMISSIONS.md`](ANDROID_PERMISSIONS.md) — Manifest declarations, API-level scoping, and runtime flows
- [`KNOWN_LIMITATIONS.md`](KNOWN_LIMITATIONS.md) — Platform constraints, Safe Folder recovery limits, and emulator gaps
