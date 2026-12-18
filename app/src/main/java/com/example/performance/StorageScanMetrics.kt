package com.example.performance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StorageScanMetricsSnapshot(
  val lastScanDurationMs: Long = 0L,
  val lastItemsScanned: Int = 0,
  val lastDuplicateAnalysisMs: Long = 0L,
  val isScanning: Boolean = false,
)

class StorageScanMetrics {
  private val _snapshot = MutableStateFlow(StorageScanMetricsSnapshot())
  val snapshot: StateFlow<StorageScanMetricsSnapshot> = _snapshot.asStateFlow()

  fun markScanStarted() {
    _snapshot.value = _snapshot.value.copy(isScanning = true)
  }

  fun markScanCompleted(durationMs: Long, itemCount: Int) {
    _snapshot.value = _snapshot.value.copy(
      lastScanDurationMs = durationMs,
      lastItemsScanned = itemCount,
      isScanning = false,
    )
  }

  fun markDuplicateAnalysisCompleted(durationMs: Long) {
    _snapshot.value = _snapshot.value.copy(lastDuplicateAnalysisMs = durationMs)
  }
}
