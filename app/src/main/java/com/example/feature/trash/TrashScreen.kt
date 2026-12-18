package com.example.feature.trash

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RestoreFromTrash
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
import com.example.database.TrashEntryEntity
import com.example.domain.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
  entries: List<TrashEntryEntity>,
  retentionDays: Int,
  onBack: () -> Unit,
  onRestore: (TrashEntryEntity) -> Unit,
  onPermanentDelete: (TrashEntryEntity) -> Unit,
  onEmptyTrash: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  var confirmEmpty by remember { mutableStateOf(false) }
  var pendingPermanentDelete by remember { mutableStateOf<TrashEntryEntity?>(null) }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Trash", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "${entries.size} item(s) · Retention: $retentionDays days",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (entries.isNotEmpty()) {
            TextButton(
              onClick = { confirmEmpty = true },
              modifier = Modifier.testTag("empty_trash_button"),
            ) {
              Text("Empty Trash", color = tokens.danger)
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    if (entries.isEmpty()) {
      EmptyStateView(
        icon = Icons.Default.DeleteOutline,
        title = "Trash is empty",
        subtitle = "Files moved to Trash stay recoverable here until you restore or permanently delete them.",
        modifier = Modifier
          .fillMaxSize()
          .padding(padding),
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .testTag("trash_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(entries, key = { it.trashId }) { entry ->
          AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(entry.originalDisplayName, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "${FormatUtils.formatBytes(entry.sizeBytes)} · From ${entry.originalRelativePath.ifBlank { "Device" }}",
                  style = MaterialTheme.typography.bodySmall,
                  color = tokens.textSecondary,
                )
                Text(
                  text = "Deleted ${FormatUtils.formatDate(entry.deletedAt)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = tokens.textSecondary,
                )
              }
              IconButton(onClick = { onRestore(entry) }) {
                Icon(Icons.Default.RestoreFromTrash, contentDescription = "Restore ${entry.originalDisplayName}", tint = tokens.success)
              }
              IconButton(onClick = { pendingPermanentDelete = entry }) {
                Icon(Icons.Default.DeleteForever, contentDescription = "Permanently delete ${entry.originalDisplayName}", tint = tokens.danger)
              }
            }
          }
        }
      }
    }
  }

  if (confirmEmpty) {
    ConfirmActionDialog(
      title = "Empty Trash?",
      message = "Permanently delete all app-managed items in Trash? MediaStore system-trashed items are managed by your device gallery/system trash.",
      confirmLabel = "Empty Trash",
      isDestructive = true,
      onConfirm = {
        confirmEmpty = false
        onEmptyTrash()
      },
      onDismiss = { confirmEmpty = false },
    )
  }

  pendingPermanentDelete?.let { target ->
    ConfirmActionDialog(
      title = "Delete permanently?",
      message = "Permanently delete '${target.originalDisplayName}' (${FormatUtils.formatBytes(target.sizeBytes)})? This cannot be undone.",
      confirmLabel = "Delete Forever",
      isDestructive = true,
      onConfirm = {
        pendingPermanentDelete = null
        onPermanentDelete(target)
      },
      onDismiss = { pendingPermanentDelete = null },
    )
  }
}
