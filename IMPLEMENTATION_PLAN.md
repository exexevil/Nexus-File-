# Implementation Plan — Aether Files

## Phase 1: Project Initialization & Design System
- Configure `com.aistudio.aetherfiles.kvnrxp` application ID, Compose Material 3 tokens, custom adaptive launcher icon, and local typography.
- Implement `Theme.kt` and `AetherTokens.kt` supporting independent Global UI and Audio Player themes, accent palettes, card appearances, glass intensity, and Performance Mode reductions.

## Phase 2: Domain, Persistence & Storage Layer
- Build `DomainLogic.kt` (`FileCategorizer`, `FileSorter`, `SearchFilterEngine`, `DuplicateGrouper`, `FormatUtils`).
- Implement `AetherDatabase` (Room) and `SettingsDataStore` (DataStore Preferences).
- Build real Android storage components: `StoragePermissionManager`, `MediaStoreScanner`, `SafStorageBrowser`, `FileOperationManager`, `CleanAnalyzer`, `TrashManager`, and `MediaIndexingWorker`.

## Phase 3: Media3 Audio & Video Playback Engines
- Implement `AudioPlaybackService` (`MediaSessionService`) with foreground notification support.
- Implement `AudioEngineController` with persistent queue restore, shuffle/repeat, speed/pitch, crossfade, and sleep timer.
- Implement `PcmVisualizerAudioProcessor` (AudioProcessor FFT/RMS without `RECORD_AUDIO`) and `AudioEffectController` (hardware EQ, BassBoost, Virtualizer).
- Implement `VideoPlayerController` with ExoPlayer, gesture controls, subtitle toggling, aspect modes, PiP support, and `AmbientLightExtractor`.

## Phase 4: Safe Folder Security & Performance Engine
- Implement `SafeFolderCryptoManager` using Android Keystore `AES/GCM/NoPadding` and salted PBKDF2-HMAC-SHA256 PIN verification.
- Implement `BiometricAuthHelper` (`BiometricPrompt`).
- Implement telemetry suite (`FrameMetricsReporter` using `JankStats`, `StartupMetrics`, `NavigationMetrics`, `StorageScanMetrics`, `ThumbnailMetrics`, `PlayerStartupMetrics`, `PerformanceModeController`, and `PerformanceMonitor`).

## Phase 5: Feature Screens & Type-Safe Navigation
- Implement Home, Storage Browser, Category Library, Apps Browser, Clean Dashboard, Collections, Starred, Safe Folder, Trash, Audio Player, Video Player, Audio Settings, Appearance, Settings, and Performance Diagnostics screens.
- Wire `@Serializable` routes and `AetherAppShell` with persistent `MiniAudioPlayerBar` and `ModalNavigationDrawer`.

## Phase 6: Macrobenchmarks, Automated Tests & CI/CD
- Create `:benchmark` module with `StartupBenchmark`, `NavigationScrollBenchmark`, and `BaselineProfileGenerator`.
- Build JVM unit & Robolectric Compose UI test suite (`21` tests across 7 classes).
- Verify `:app:testDebugUnitTest`, `:benchmark:compileDebugKotlin`, `:app:lintDebug`, and `:app:assembleDebug`.
- Configure GitHub Actions workflows (`.github/workflows/android-build.yml`, `.github/workflows/android-performance.yml`) and complete project documentation.
