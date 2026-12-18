# Smoothness Test Report — Aether Files

## 1. Execution Scope & Honesty Statement

Because no physical Android device or booted ADB emulator is attached inside the build container, **live GPU frame-rate (FPS), Choreographer/SurfaceFlinger frame timings, and Macrobenchmark hardware numbers were NOT executed in this container**.

What **was** executed and verified on the host JVM / Robolectric environment:

1. Telemetry state machines, frame aggregation, jank threshold auto-degradation, and metric tracking (`FrameMetricsReporter`, `PerformanceModeController`, `NavigationMetrics`, `ThumbnailMetrics`).
2. Compose UI rendering and state transitions in Robolectric (`AetherUiRobolectricTest`).
3. Compilation of all AndroidX Macrobenchmark & Baseline Profile tests (`:benchmark:compileDebugKotlin`).

---

## 2. Host-Verified Smoothness & Telemetry Results

| Check | Outcome | Details |
| --- | --- | --- |
| `FrameMetricsReporter` jank aggregation | **PASS** | Correctly aggregates `totalFrames = 130`, `jankyFrames = 30`, `jankPercentage > 20.0%` |
| `PerformanceModeController` auto-degradation | **PASS** | Automatically enables `autoDegradedUnderJank = true`, disables blur, caps visualizer target FPS to `8` when jank rate exceeds threshold |
| `NavigationMetrics` route timing | **PASS** | Captures route transition delta (`24 ms` simulated delta) into bounded transition history |
| `ThumbnailMetrics` cache accounting | **PASS** | Tracks load latency and separates cache hits (`1 / 2`) |
| `SettingsScreen` Performance Mode toggle | **PASS** | Robolectric Compose test confirms UI toggle updates `AppSettings.performanceMode` |
| `:benchmark:compileDebugKotlin` | **PASS** | `StartupBenchmark`, `NavigationScrollBenchmark`, `BaselineProfileGenerator` compile without errors |

---

## 3. Architectural Smoothness Safeguards in Production Code

- **Zero main-thread file or Room work**: MediaStore scans, SAF traversal, SHA-256 hashing, AES-256-GCM encryption, and Room operations execute on `Dispatchers.IO` / `Dispatchers.Default`.
- **Bounded visual effects**: `AetherTokens` disables heavy translucent alpha layering and downscales thumbnails (`180px` vs `320px`) when `performanceMode` or auto-jank degradation is active.
- **Stable list keys**: `LazyColumn` / `LazyVerticalGrid` collections provide explicit `key` lambdas (`uriString`, `entryId`, `groupHash`) to minimize Compose recomposition churn.
- **Throttled PCM visualizer**: `PcmVisualizerAudioProcessor` throttles FFT emission intervals (`minUpdateIntervalMs`) and `PerformanceModeController` caps visualizer refresh rate under jank.

---

## 4. Required Next Step for Real FPS / Jank Numbers

Run `./gradlew :benchmark:connectedDebugAndroidTest` on a physical Android device or KVM-enabled Android emulator (API 33+) or execute the `macrobenchmark-emulator` job in `.github/workflows/android-performance.yml` to capture genuine `StartupTimingMetric` and `FrameTimingMetric` distributions.
