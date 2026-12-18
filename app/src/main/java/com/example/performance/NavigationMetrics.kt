package com.example.performance

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class NavigationTransitionMetric(
  val route: String,
  val durationMs: Long,
  val timestampMs: Long,
)

class NavigationMetrics(
  private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
  private val pendingNavStarts = mutableMapOf<String, Long>()
  private val _recentTransitions = MutableStateFlow<List<NavigationTransitionMetric>>(emptyList())
  val recentTransitions: StateFlow<List<NavigationTransitionMetric>> = _recentTransitions.asStateFlow()

  fun startNavigation(route: String) {
    pendingNavStarts[route] = nowMs()
  }

  fun completeNavigation(route: String) {
    val start = pendingNavStarts.remove(route) ?: return
    val duration = (nowMs() - start).coerceAtLeast(0L)
    _recentTransitions.update { list ->
      (listOf(NavigationTransitionMetric(route, duration, System.currentTimeMillis())) + list).take(20)
    }
  }
}
