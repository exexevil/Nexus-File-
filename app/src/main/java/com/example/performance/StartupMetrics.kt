package com.example.performance

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class StartupTimingSnapshot(
  val appCreatedElapsedMs: Long = 0L,
  val firstFrameElapsedMs: Long = 0L,
  val fullyDrawnElapsedMs: Long = 0L,
) {
  val coldStartToFirstFrameMs: Long
    get() = if (firstFrameElapsedMs >= appCreatedElapsedMs) firstFrameElapsedMs - appCreatedElapsedMs else 0L

  val coldStartToFullyDrawnMs: Long
    get() = if (fullyDrawnElapsedMs >= appCreatedElapsedMs) fullyDrawnElapsedMs - appCreatedElapsedMs else 0L
}

class StartupMetrics {
  private val processStartMs = AtomicLong(SystemClock.elapsedRealtime())
  private val _snapshot = MutableStateFlow(StartupTimingSnapshot(appCreatedElapsedMs = processStartMs.get()))
  val snapshot: StateFlow<StartupTimingSnapshot> = _snapshot.asStateFlow()

  fun markApplicationCreate() {
    val now = SystemClock.elapsedRealtime()
    processStartMs.set(now)
    _snapshot.update { it.copy(appCreatedElapsedMs = now) }
  }

  fun markFirstFrameDrawn() {
    val now = SystemClock.elapsedRealtime()
    _snapshot.update { current ->
      if (current.firstFrameElapsedMs == 0L) current.copy(firstFrameElapsedMs = now) else current
    }
  }

  fun markFullyDrawn() {
    val now = SystemClock.elapsedRealtime()
    _snapshot.update { current ->
      if (current.fullyDrawnElapsedMs == 0L) current.copy(fullyDrawnElapsedMs = now) else current
    }
  }
}
