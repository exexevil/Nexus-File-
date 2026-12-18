# Performance Test Plan — Aether Files

## 1. Objectives

1. Measure and monitor cold/warm startup times (TTID and TTFD via `StartupMetrics` and `reportFullyDrawn()`).
2. Track frame render times and jank rates across screens using AndroidX `JankStats` (`FrameMetricsReporter`).
3. Measure navigation route transition durations (`NavigationMetrics`), storage scan durations (`StorageScanMetrics`), thumbnail load latency/cache hit rate (`ThumbnailMetrics`), and player initialization times (`PlayerStartupMetrics`).
4. Automatically reduce visual effects (`PerformanceModeController`) when sustained frame drops exceed acceptable thresholds (`>12%` jank over 60+ frames).
5. Provide repeatable Macrobenchmark & Baseline Profile tests in `:benchmark`.

---

## 2. Host-Executable Test Coverage (JVM / Robolectric)

- **`DomainAndStorageUnitTest.performanceTelemetry_tracksJankAndAutoDegradesSafely`**:
  - Exercises `FrameMetricsReporter` frame accumulation and jank percentage calculation.
  - Verifies `PerformanceModeController.reportJankRate()` automatically triggers degradation (`autoDegradedUnderJank = true`, `enableBlur = false`, `visualizerTargetFps = 8`).
  - Verifies `NavigationMetrics` start/complete transition capture and `ThumbnailMetrics` cache-hit tracking.
- **`AetherUiRobolectricTest.settingsScreen_togglesPerformanceMode`**:
  - Verifies manual user toggling of Performance Mode inside Compose `SettingsScreen`.
- **`:benchmark:compileDebugKotlin`**:
  - Ensures `StartupBenchmark`, `NavigationScrollBenchmark`, and `BaselineProfileGenerator` compile cleanly against `:app`.

---

## 3. Device / Emulator Macrobenchmark Scenarios (`:benchmark`)

| Benchmark Class | Target Metric | Scenario |
| --- | --- | --- |
| `StartupBenchmark.startupCold` | `StartupTimingMetric` (TTID) | Cold launch (`CompilationMode.None()` vs `Partial()`) across 5 iterations |
| `NavigationScrollBenchmark.scrollAndTabTransitions` | `FrameTimingMetric` (`frameDurationCpuMs` P50/P90/P95/P99) | Fling file list and switch screens (`Home` -> `Clean` -> `Collections`) across 5 iterations |
| `BaselineProfileGenerator.generate` | AOT ART Profile | Generates startup & navigation Baseline Profile on rooted/managed API 33+ device |

---

## 4. Built-In In-App Diagnostics (`PerformanceDiagnosticsScreen`)

Accessible via **Settings → Performance & Frame Diagnostics**:
- Live `JankStats` total frames, janky frames, jank %, P95 frame duration (ms), and worst frame duration.
- TTID/TTFD startup timers, Audio/Video player startup times, MediaStore scan duration, thumbnail cache hit %, and recent route transition table.
- Manual Performance Mode toggle and reset telemetry counters action.
