package com.example.feature.clean

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.core.ui.ConfirmActionDialog
import com.example.core.ui.EmptyStateView
import com.example.core.ui.LoadingStateView
import com.example.core.ui.StorageOverviewCard
import com.example.domain.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanScreen(
  state: CleanUiState,
  confirmBeforeDelete: Boolean,
  onAnalyze: () -> Unit,
  onToggleSelect: (String) -> Unit,
  onSelectAllCategory: (com.example.domain.CleanRecommendation) -> Unit,
  onExecuteClean: () -> Unit,
  onDismissSummary: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  var showConfirmDialog by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    if (state.recommendations.isEmpty() && !state.isAnalyzing) {
      onAnalyze()
    }
  }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Clean", style = MaterialTheme.typography.titleLarge) },
        actions = {
          IconButton(onClick = onAnalyze, modifier = Modifier.testTag("clean_refresh_button")) {
            Icon(Icons.Default.Refresh, contentDescription = "Re-analyze storage")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
    bottomBar = {
      if (state.selectedUris.isNotEmpty()) {
        AetherGlassCard(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${state.selectedFiles.size} selected",
                style = MaterialTheme.typography.titleSmall,
                color = tokens.textPrimary,
              )
              Text(
                text = FormatUtils.formatBytes(state.selectedTotalBytes),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryAccent,
              )
            }
            Button(
              onClick = {
                if (confirmBeforeDelete) showConfirmDialog = true else onExecuteClean()
              },
              colors = ButtonDefaults.buttonColors(containerColor = tokens.danger),
              modifier = Modifier.testTag("clean_delete_button"),
            ) {
              Text("Delete Selected")
            }
          }
        }
      }
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("clean_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      state.primaryVolume?.let { vol ->
        item(key = "vol") {
          StorageOverviewCard(volume = vol, onClick = onAnalyze)
        }
      }

      state.lastCleanupSummary?.let { summary ->
        item(key = "summary") {
          AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = tokens.success)
              Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textPrimary,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
              )
              TextButton(onClick = onDismissSummary) { Text("OK") }
            }
          }
        }
      }

      if (state.isAnalyzing) {
        item { LoadingStateView("Analyzing files and computing SHA-256 duplicate hashes…") }
      } else if (state.recommendations.isEmpty()) {
        item {
          EmptyStateView(
            icon = Icons.Default.CleaningServices,
            title = "Storage looks clean",
            subtitle = "No verified duplicates, oversized files, or app temporary caches found right now.",
            actionLabel = "Scan Again",
            onAction = onAnalyze,
          )
        }
      } else {
        items(state.recommendations, key = { it.type.name }) { rec ->
          AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(rec.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                  Text(
                    text = "${rec.subtitle} · ${FormatUtils.formatBytes(rec.totalReclaimableBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryAccent,
                  )
                }
                TextButton(onClick = { onSelectAllCategory(rec) }) {
                  val allSelected = rec.files.all { it.uriString in state.selectedUris }
                  Text(if (allSelected) "Deselect" else "Select All")
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              rec.files.take(6).forEach { file ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = file.uriString in state.selectedUris,
                    onCheckedChange = { onToggleSelect(file.uriString) },
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                    Text(
                      text = "${FormatUtils.formatBytes(file.sizeBytes)} · ${file.relativePath.ifBlank { "Device" }}",
                      style = MaterialTheme.typography.bodySmall,
                      color = tokens.textSecondary,
                    )
                  }
                }
              }
              if (rec.files.size > 6) {
                Text(
                  text = "+ ${rec.files.size - 6} more items in this group",
                  style = MaterialTheme.typography.labelSmall,
                  color = tokens.textSecondary,
                  modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                )
              }
            }
          }
        }
      }
    }
  }

  if (showConfirmDialog) {
    ConfirmActionDialog(
      title = "Confirm permanent deletion",
      message = "Delete ${state.selectedFiles.size} selected file(s) totaling ${FormatUtils.formatBytes(state.selectedTotalBytes)}? This cannot be undone.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        showConfirmDialog = false
        onExecuteClean()
      },
      onDismiss = { showConfirmDialog = false },
    )
  }
}
