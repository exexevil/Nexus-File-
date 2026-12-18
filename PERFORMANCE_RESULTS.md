# Performance Results — Aether Files

## 1. Build, Lint & Test Execution Summary (Measured)

All commands below were executed directly in the workspace and passed with exit code `0`:

| Task / Command | Outcome | Measured Result |
| --- | --- | --- |
| `./gradlew :app:testDebugUnitTest :benchmark:compileDebugKotlin --console=plain` | **PASSED** (`28s`) | **21 / 21** tests passed (`0` failures, `0` skipped) across 7 test classes; `:benchmark` compiled cleanly |
| `./gradlew :app:assembleDebug --console=plain` | **PASSED** (`15s`) | Produced `app/build/outputs/apk/debug/app-debug.apk` (**29 MB**) |
| `./gradlew :app:lintDebug --console=plain` | **PASSED** (`1m 58s`) | Wrote `app/build/reports/lint-results-debug.html` with exit code `0` |

### Unit & Robolectric Suite Breakdown (Measured)

| Test Suite | Tests | Passed | Failed | Execution Time |
| --- | --- | --- | --- | --- |
| `AetherUiRobolectricTest` | 5 | 5 | 0 | `16.363 s` |
| `AudioAndVideoPlayerTest` | 3 | 3 | 0 | `0.457 s` |
| `DatabaseAndTrashTest` | 3 | 3 | 0 | `0.286 s` |
| `DomainAndStorageUnitTest` | 6 | 6 | 0 | `0.129 s` |
| `SafeFolderCryptoTest` | 2 | 2 | 0 | `0.952 s` |
| `ExampleRobolectricTest` | 1 | 1 | 0 | `0.065 s` |
| `ExampleUnitTest` | 1 | 1 | 0 | `0.000 s` |

---

## 2. Macrobenchmark & Device Frame Metrics (Unmeasured in Host Container)

Because there is no physical device or Android emulator / ADB connection inside this cloud container:

- **Cold Startup (`StartupBenchmark`)**: **Not measured** (requires `connectedDebugAndroidTest` on real device / emulator).
- **Scroll & Navigation `FrameTimingMetric` (`NavigationScrollBenchmark`)**: **Not measured** (requires real GPU/SurfaceFlinger pipeline).
- **JankStats Live Device Session**: **Not measured** (requires user interaction on device/emulator).

No synthetic FPS or fake benchmark timings are reported here. Connect a physical device via ADB or run `.github/workflows/android-performance.yml` on a KVM-capable runner to populate hardware numbers.
