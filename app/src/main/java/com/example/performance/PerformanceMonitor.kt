package com.example.performance

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MemorySnapshot(
  val usedHeapMb: Long = 0L,
  val maxHeapMb: Long = 0L,
  val isLowRamDevice: Boolean = false,
)

class PerformanceMonitor(private val context: Context) {
  val startup = StartupMetrics()
  val frames = FrameMetricsReporter()
  val navigation = NavigationMetrics()
  val thumbnails = ThumbnailMetrics()
  val storageScan = StorageScanMetrics()
  val playerStartup = PlayerStartupMetrics()
  val modeController = PerformanceModeController()

  private val _memory = MutableStateFlow(readMemory())
  val memory: StateFlow<MemorySnapshot> = _memory.asStateFlow()

  fun refreshMemorySnapshot() {
    _memory.value = readMemory()
    val frameSnap = frames.summary.value
    modeController.reportJankRate(frameSnap.jankPercentage, frameSnap.totalFrames)
  }

  fun isLowRamDevice(): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return am?.isLowRamDevice == true
  }

  private fun readMemory(): MemorySnapshot {
    val rt = Runtime.getRuntime()
    val used = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
    val max = rt.maxMemory() / (1024L * 1024L)
    return MemorySnapshot(
      usedHeapMb = used,
      maxHeapMb = max,
      isLowRamDevice = isLowRamDevice(),
    )
  }
}
