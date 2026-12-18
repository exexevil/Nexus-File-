package com.example.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AppContainer
import com.example.performance.FrameMetricsSummary
import com.example.performance.MemorySnapshot
import com.example.performance.NavigationTransitionMetric
import com.example.performance.PerformanceBudget
import com.example.performance.PlayerStartupMetricsSnapshot
import com.example.performance.StartupTimingSnapshot
import com.example.performance.StorageScanMetricsSnapshot
import com.example.performance.ThumbnailMetricsSnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PerformanceDiagnosticsUiState(
  val startup: StartupTimingSnapshot = StartupTimingSnapshot(),
  val frames: FrameMetricsSummary = FrameMetricsSummary(),
  val memory: MemorySnapshot = MemorySnapshot(),
  val thumbnails: ThumbnailMetricsSnapshot = ThumbnailMetricsSnapshot(),
  val storageScan: StorageScanMetricsSnapshot = StorageScanMetricsSnapshot(),
  val playerStartup: PlayerStartupMetricsSnapshot = PlayerStartupMetricsSnapshot(),
  val budget: PerformanceBudget = PerformanceBudget(),
  val recentNavTransitions: List<NavigationTransitionMetric> = emptyList(),
)

class PerformanceDiagnosticsViewModel(
  private val container: AppContainer,
) : ViewModel() {

  private val monitor = container.performanceMonitor

  val uiState: StateFlow<PerformanceDiagnosticsUiState> = combine(
    monitor.startup.snapshot,
    monitor.frames.summary,
    monitor.memory,
    monitor.thumbnails.snapshot,
    monitor.storageScan.snapshot,
    monitor.playerStartup.snapshot,
    monitor.modeController.budget,
    monitor.navigation.recentTransitions,
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    PerformanceDiagnosticsUiState(
      startup = arr[0] as StartupTimingSnapshot,
      frames = arr[1] as FrameMetricsSummary,
      memory = arr[2] as MemorySnapshot,
      thumbnails = arr[3] as ThumbnailMetricsSnapshot,
      storageScan = arr[4] as StorageScanMetricsSnapshot,
      playerStartup = arr[5] as PlayerStartupMetricsSnapshot,
      budget = arr[6] as PerformanceBudget,
      recentNavTransitions = arr[7] as List<NavigationTransitionMetric>,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = PerformanceDiagnosticsUiState(),
  )

  fun refreshMemory() {
    monitor.refreshMemorySnapshot()
  }

  fun resetFrameCounters() {
    monitor.frames.reset()
    monitor.modeController.resetAutoDegradation()
  }

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return PerformanceDiagnosticsViewModel(container) as T
    }
  }
}
