package com.example.performance

import android.app.Activity
import android.os.Build
import android.view.Window
import androidx.metrics.performance.FrameData
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

data class FrameMetricsSummary(
  val totalFrames: Long = 0L,
  val jankyFrames: Long = 0L,
  val lastFrameDurationMs: Double = 0.0,
  val maxFrameDurationMs: Double = 0.0,
  val recentJankStates: List<String> = emptyList(),
) {
  val jankPercentage: Double
    get() = if (totalFrames == 0L) 0.0 else (jankyFrames.toDouble() * 100.0) / totalFrames.toDouble()
}

class FrameMetricsReporter {
  private val _summary = MutableStateFlow(FrameMetricsSummary())
  val summary: StateFlow<FrameMetricsSummary> = _summary.asStateFlow()

  private var jankStats: JankStats? = null

  fun attachToWindow(activity: Activity) {
    if (jankStats != null) return
    val window: Window = activity.window ?: return
    val holder = PerformanceMetricsState.getHolderForHierarchy(window.decorView)
    holder.state?.putState("Activity", activity.javaClass.simpleName)

    jankStats = runCatching {
      JankStats.createAndTrack(window, ::onFrame)
    }.getOrNull()
  }

  fun setEnabled(enabled: Boolean) {
    jankStats?.isTrackingEnabled = enabled
  }

  fun updateUiState(key: String, value: String?, activity: Activity?) {
    val decorView = activity?.window?.decorView ?: return
    val state = PerformanceMetricsState.getHolderForHierarchy(decorView).state ?: return
    if (value == null) state.removeState(key) else state.putState(key, value)
  }

  internal fun recordFrameForTest(durationNanos: Long, isJank: Boolean, states: List<String> = emptyList()) {
    val durationMs = durationNanos / 1_000_000.0
    _summary.update { current ->
      val nextRecent = if (isJank && states.isNotEmpty()) {
        (listOf(states.joinToString(" | ")) + current.recentJankStates).take(12)
      } else {
        current.recentJankStates
      }
      current.copy(
        totalFrames = current.totalFrames + 1L,
        jankyFrames = current.jankyFrames + if (isJank) 1L else 0L,
        lastFrameDurationMs = durationMs,
        maxFrameDurationMs = maxOf(current.maxFrameDurationMs, durationMs),
        recentJankStates = nextRecent,
      )
    }
  }

  private fun onFrame(frameData: FrameData) {
    val states = frameData.states.map { "${it.key}=${it.value}" }
    recordFrameForTest(frameData.frameDurationUiNanos, frameData.isJank, states)
  }

  fun reset() {
    _summary.value = FrameMetricsSummary()
  }
}
