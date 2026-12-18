package com.example.performance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerStartupMetricsSnapshot(
  val lastAudioInitMs: Long = 0L,
  val lastVideoInitMs: Long = 0L,
  val audioSessionCount: Int = 0,
  val videoSessionCount: Int = 0,
)

class PlayerStartupMetrics {
  private val _snapshot = MutableStateFlow(PlayerStartupMetricsSnapshot())
  val snapshot: StateFlow<PlayerStartupMetricsSnapshot> = _snapshot.asStateFlow()

  fun recordAudioInit(durationMs: Long) {
    _snapshot.value = _snapshot.value.copy(
      lastAudioInitMs = durationMs,
      audioSessionCount = _snapshot.value.audioSessionCount + 1,
    )
  }

  fun recordVideoInit(durationMs: Long) {
    _snapshot.value = _snapshot.value.copy(
      lastVideoInitMs = durationMs,
      videoSessionCount = _snapshot.value.videoSessionCount + 1,
    )
  }
}
