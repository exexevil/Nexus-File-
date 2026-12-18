package com.example.performance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ThumbnailMetricsSnapshot(
  val totalLoads: Long = 0L,
  val cacheHits: Long = 0L,
  val failedLoads: Long = 0L,
  val averageLoadMs: Double = 0.0,
  val lastLoadMs: Long = 0L,
)

class ThumbnailMetrics {
  private var totalDurationMs = 0L
  private val _snapshot = MutableStateFlow(ThumbnailMetricsSnapshot())
  val snapshot: StateFlow<ThumbnailMetricsSnapshot> = _snapshot.asStateFlow()

  @Synchronized
  fun recordLoad(durationMs: Long, fromMemoryOrDiskCache: Boolean) {
    totalDurationMs += durationMs.coerceAtLeast(0L)
    _snapshot.update { current ->
      val count = current.totalLoads + 1L
      current.copy(
        totalLoads = count,
        cacheHits = current.cacheHits + if (fromMemoryOrDiskCache) 1L else 0L,
        averageLoadMs = totalDurationMs.toDouble() / count.toDouble(),
        lastLoadMs = durationMs,
      )
    }
  }

  @Synchronized
  fun recordFailure() {
    _snapshot.update { current ->
      current.copy(failedLoads = current.failedLoads + 1L)
    }
  }
}
