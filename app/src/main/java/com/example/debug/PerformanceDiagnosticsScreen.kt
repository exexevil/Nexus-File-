package com.example.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceDiagnosticsScreen(
  state: PerformanceDiagnosticsUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onResetFrames: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  LaunchedEffect(Unit) { onRefresh() }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Performance Diagnostics (Debug)", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = onRefresh) {
            Icon(Icons.Default.Refresh, contentDescription = "Refresh memory stats")
          }
          IconButton(onClick = onResetFrames) {
            Icon(Icons.Default.RestartAlt, contentDescription = "Reset frame counters")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("performance_diagnostics_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        DiagCard("Startup Timing") {
          DiagRow("App Created -> First Frame (TTID)", "${state.startup.coldStartToFirstFrameMs} ms")
          DiagRow("App Created -> Fully Drawn (TTFD)", "${state.startup.coldStartToFullyDrawnMs} ms")
        }
      }
      item {
        DiagCard("Frame JankStats") {
          DiagRow("Total Tracked Frames", "${state.frames.totalFrames}")
          DiagRow("Janky Frames", "${state.frames.jankyFrames} (${"%.2f".format(state.frames.jankPercentage)}%)")
          DiagRow("Last Frame Duration", "${"%.2f".format(state.frames.lastFrameDurationMs)} ms")
          DiagRow("Max Frame Duration", "${"%.2f".format(state.frames.maxFrameDurationMs)} ms")
        }
      }
      item {
        DiagCard("Memory & Performance Mode") {
          DiagRow("JVM Heap Used / Max", "${state.memory.usedHeapMb} MB / ${state.memory.maxHeapMb} MB")
          DiagRow("Low-RAM Device", "${state.memory.isLowRamDevice}")
          DiagRow("Manual Performance Mode", "${state.budget.performanceModeEnabled}")
          DiagRow("Auto-Degraded Under Jank", "${state.budget.autoDegradedUnderJank}")
          DiagRow("Visualizer Target FPS", "${state.budget.visualizerTargetFps} fps")
          DiagRow("Thumbnail Max Size", "${state.budget.thumbnailMaxSizePx} px")
        }
      }
      item {
        DiagCard("Subsystems Timing") {
          DiagRow("Thumbnails Loaded / Cache Hits", "${state.thumbnails.totalLoads} / ${state.thumbnails.cacheHits}")
          DiagRow("Avg Thumbnail Decode", "${"%.1f".format(state.thumbnails.averageLoadMs)} ms")
          DiagRow("Last MediaStore Scan", "${state.storageScan.lastScanDurationMs} ms (${state.storageScan.lastItemsScanned} files)")
          DiagRow("Last Duplicate Analysis", "${state.storageScan.lastDuplicateAnalysisMs} ms")
          DiagRow("Last Audio Engine Init", "${state.playerStartup.lastAudioInitMs} ms")
          DiagRow("Last Video Engine Init", "${state.playerStartup.lastVideoInitMs} ms")
        }
      }
      if (state.recentNavTransitions.isNotEmpty()) {
        item {
          Text("Recent Navigation Transitions", style = MaterialTheme.typography.titleSmall, color = tokens.textSecondary)
        }
        items(state.recentNavTransitions) { nav ->
          AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(nav.route, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
              Text("${nav.durationMs} ms", style = MaterialTheme.typography.labelMedium, color = tokens.secondaryAccent)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DiagCard(title: String, content: @Composable () -> Unit) {
  val tokens = LocalAetherTokens.current
  AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = tokens.primaryAccent)
      content()
    }
  }
}

@Composable
private fun DiagRow(label: String, value: String) {
  val tokens = LocalAetherTokens.current
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
    Text(value, style = MaterialTheme.typography.labelMedium, color = tokens.textPrimary)
  }
}
