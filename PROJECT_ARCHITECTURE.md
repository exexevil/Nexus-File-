# Project Architecture — Aether Files

## 1. Module Structure

Aether Files is organized as a multi-module Gradle Android project:

- **`:app`** (`com.aistudio.aetherfiles.kvnrxp`, namespace `com.example`)
  - Production application module built with Jetpack Compose, Material 3, Room, DataStore, WorkManager, Media3, Biometric, and JankStats.
- **`:benchmark`** (`com.example.benchmark`, `com.android.test` module targeting `:app`)
  - Instrumented Macrobenchmark & Baseline Profile tests (`StartupBenchmark`, `NavigationScrollBenchmark`, `BaselineProfileGenerator`).

---

## 2. Package & Layer Architecture (`app/src/main/java/com/example/`)

```
com.example/
├── AetherApplication.kt           # StartupMetrics clock start, AppContainer & WorkManager scheduling
├── MainActivity.kt                # Edge-to-edge host, JankStats observer, PiP, audio/video lifecycle hooks
├── core/
│   ├── AppContainer.kt            # Manual constructor-injection graph across storage, DB, players, telemetry
│   ├── designsystem/              # AetherTokens, Theme (independent Global & Audio themes), Type
│   ├── permissions/               # StoragePermissionManager (API-tiered Media & SAF state)
│   └── ui/                        # Reusable M3 components & dialogs (MiniAudioPlayerBar, FileListRow, etc.)
├── data/preferences/              # AppSettings & SettingsDataStore (Jetpack DataStore Preferences)
├── database/                      # AetherDatabase (Room v1), Entities, Daos (7 tables)
├── domain/                        # Immutable Models & pure-Kotlin DomainLogic (Categorizer, Sorter, SHA-256 grouper)
├── storage/                       # MediaStoreScanner, SafStorageBrowser, FileOperationManager, CleanAnalyzer, TrashManager, MediaIndexingWorker
├── player/                        # AudioPlaybackService (MediaSessionService), AudioEngineController, AudioEffectController, PcmVisualizerAudioProcessor, VideoPlayerController, AmbientLightExtractor
├── security/                      # SafeFolderCryptoManager (Keystore AES-256-GCM + PBKDF2 PIN), BiometricAuthHelper
├── performance/                   # FrameMetricsReporter (JankStats), StartupMetrics, NavigationMetrics, StorageScanMetrics, ThumbnailMetrics, PlayerStartupMetrics, PerformanceModeController, PerformanceMonitor
├── debug/                         # PerformanceDiagnosticsViewModel & PerformanceDiagnosticsScreen
├── feature/
│   ├── home/                      # HomeViewModel & HomeScreen (search, categories, storage cards, recent files)
│   ├── browser/                   # StorageBrowserViewModel & StorageBrowserScreen (breadcrumbs, list/grid, multi-select)
│   ├── categories/                # CategoryLibraryScreen & AppsBrowserScreen
│   ├── clean/                     # CleanViewModel & CleanScreen (caches, duplicates, large/old/empty cleanup)
│   ├── collections/               # StarredScreen, CollectionsOverviewScreen, SafeFolderScreen
│   ├── trash/                     # TrashScreen (restore, permanent delete, empty trash)
│   ├── player/                    # AudioPlayerScreen, VideoPlayerScreen, AudioSettingsScreen
│   └── settings/                  # SettingsScreen, AppearanceScreen
└── navigation/                    # Type-safe @Serializable routes (AetherRoutes) & AetherAppShell
```

---

## 3. Data & Persistence Design

### Room Database (`AetherDatabase`)
Local SQLite database with 7 entities (`IndexedFileEntity`, `SearchHistoryEntity`, `RecentFileEntity`, `StarredFileEntity`, `CustomCollectionEntity`, `SafeFolderEntryEntity`, `TrashEntryEntity`, `AudioQueueEntity`, `AudioRecentEntity`, `VideoPlaybackEntity`).
- All DAOs expose reactive `Flow` streams or `suspend` functions executed off the main thread.
- `MediaIndexingWorker` schedules periodic 6-hour background indexing when storage access is granted.

### DataStore (`SettingsDataStore`)
Stores all user preferences in `aether_settings.preferences_pb`:
- Navigation startup destination, default sort/layout, hidden-files visibility, trash retention window, large-file threshold.
- Independent global theme (`globalThemeStyle`, `accentPalette`, `cardAppearance`, `glassIntensity`, `cornerRadiusDp`, `animationIntensity`) vs audio player theme (`audioPlayerTheme`, `audioVisualizerStyle`, EQ presets, speed/pitch, gapless/crossfade).
- Safe Folder PBKDF2-HMAC-SHA256 PIN hash + salt (`safeFolderPinHash`, `safeFolderPinSalt`, `safeFolderBiometricEnabled`).

---

## 4. Threading & Lifecycle Guarantees

- **Main Thread**: Exclusively UI rendering and lightweight state flow collection (`collectAsStateWithLifecycle`).
- **IO / Default Dispatchers**: MediaStore queries, SAF `DocumentFile` traversal, SHA-256 content hashing, AES-256-GCM encryption/decryption, and Room queries execute on `Dispatchers.IO` / `Dispatchers.Default`.
- **Media3 Audio Lifecycle**: `AudioEngineController` binds via `MediaController` to `AudioPlaybackService` (`foregroundServiceType="mediaPlayback"`), ensuring background playback survives screen navigation, activity `onStop()`, and lock screen transitions.
- **Video Lifecycle**: `VideoPlayerController` pauses playback and persists resume position when `MainActivity.onStop()` runs (unless entering Picture-in-Picture).
- **Safe Folder Lifecycle**: `SafeFolderScreen` locks automatically on `Lifecycle.Event.ON_STOP` and screen exit, while applying `WindowManager.LayoutParams.FLAG_SECURE` when unlocked.
