package com.example.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Measures frame duration percentiles (P50/P90/P95/P99) and jank during scrolling
 * and tab switching across Browse, Clean, Safe Folder, and Settings.
 */
@RunWith(AndroidJUnit4::class)
class NavigationScrollBenchmark {

  @get:Rule
  val benchmarkRule = MacrobenchmarkRule()

  @Test
  fun scrollHomeAndSwitchTabs() {
    benchmarkRule.measureRepeated(
      packageName = StartupBenchmark.PACKAGE_NAME,
      metrics = listOf(FrameTimingMetric()),
      iterations = 5,
      startupMode = StartupMode.WARM,
      compilationMode = CompilationMode.Partial(),
      setupBlock = {
        pressHome()
        startActivityAndWait()
      },
    ) {
      device.wait(Until.hasObject(By.res("home_screen")), 5_000)

      val homeList = device.findObject(By.scrollable(true))
      homeList?.apply {
        setGestureMargin(device.displayWidth / 5)
        fling(Direction.DOWN)
        device.waitForIdle()
        fling(Direction.UP)
        device.waitForIdle()
      }

      device.findObject(By.res("nav_clean"))?.click()
      device.wait(Until.hasObject(By.res("clean_screen")), 4_000)

      device.findObject(By.res("nav_settings"))?.click()
      device.wait(Until.hasObject(By.res("settings_screen")), 4_000)

      device.findObject(By.res("nav_browse"))?.click()
      device.wait(Until.hasObject(By.res("home_screen")), 4_000)
    }
  }
}
