package com.example.performance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PerformanceBudget(
  val performanceModeEnabled: Boolean = false,
  val autoDegradedUnderJank: Boolean = false,
  val enableBlur: Boolean = true,
  val enableAnimatedBackgrounds: Boolean = true,
  val enableAmbientLighting: Boolean = true,
  val visualizerTargetFps: Int = 24,
  val thumbnailMaxSizePx: Int = 360,
)

class PerformanceModeController {
  private val _budget = MutableStateFlow(PerformanceBudget())
  val budget: StateFlow<PerformanceBudget> = _budget.asStateFlow()

  fun updateManualMode(enabled: Boolean) {
    recompute(manual = enabled, autoDegraded = _budget.value.autoDegradedUnderJank)
  }

  fun reportJankRate(jankPercentage: Double, totalFrames: Long) {
    if (totalFrames >= 120 && jankPercentage > 15.0 && !_budget.value.autoDegradedUnderJank) {
      recompute(manual = _budget.value.performanceModeEnabled, autoDegraded = true)
    }
  }

  fun resetAutoDegradation() {
    recompute(manual = _budget.value.performanceModeEnabled, autoDegraded = false)
  }

  private fun recompute(manual: Boolean, autoDegraded: Boolean) {
    val reduced = manual || autoDegraded
    _budget.value = PerformanceBudget(
      performanceModeEnabled = manual,
      autoDegradedUnderJank = autoDegraded,
      enableBlur = !reduced,
      enableAnimatedBackgrounds = !reduced,
      enableAmbientLighting = !reduced,
      visualizerTargetFps = if (reduced) 8 else 24,
      thumbnailMaxSizePx = if (reduced) 200 else 360,
    )
  }
}
