package com.example.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold and warm startup Macrobenchmark measuring TTID/TTFD on a real Android device or
 * CI emulator with hardware acceleration.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

  @get:Rule
  val benchmarkRule = MacrobenchmarkRule()

  @Test
  fun coldStartup() {
    benchmarkRule.measureRepeated(
      packageName = PACKAGE_NAME,
      metrics = listOf(StartupTimingMetric()),
      iterations = 5,
      startupMode = StartupMode.COLD,
      compilationMode = CompilationMode.Partial(),
    ) {
      pressHome()
      startActivityAndWait()
    }
  }

  @Test
  fun warmStartup() {
    benchmarkRule.measureRepeated(
      packageName = PACKAGE_NAME,
      metrics = listOf(StartupTimingMetric()),
      iterations = 5,
      startupMode = StartupMode.WARM,
    ) {
      pressHome()
      startActivityAndWait()
    }
  }

  companion object {
    const val PACKAGE_NAME = "com.aistudio.aetherfiles.kvnrxp"
  }
}
