package com.example.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates an ART Baseline Profile on a rooted/userdebug API 28+ or Android 13+ emulator/device
 * covering cold start, Home scrolling, Clean, and Settings transitions.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

  @get:Rule
  val baselineProfileRule = BaselineProfileRule()

  @Test
  fun generateBaselineProfile() {
    baselineProfileRule.collect(
      packageName = StartupBenchmark.PACKAGE_NAME,
      includeInStartupProfile = true,
    ) {
      pressHome()
      startActivityAndWait()
      device.wait(Until.hasObject(By.res("home_screen")), 5_000)

      device.findObject(By.scrollable(true))?.apply {
        setGestureMargin(device.displayWidth / 5)
        fling(Direction.DOWN)
        fling(Direction.UP)
      }

      device.findObject(By.res("nav_clean"))?.click()
      device.wait(Until.hasObject(By.res("clean_screen")), 3_000)
      device.findObject(By.res("nav_browse"))?.click()
    }
  }
}
