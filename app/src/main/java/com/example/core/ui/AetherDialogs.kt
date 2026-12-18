package com.example.core.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.domain.ConflictChoice
import com.example.domain.FileCategorizer
import com.example.domain.FileItem
import com.example.domain.FormatUtils
import com.example.domain.OperationProgress
import com.example.domain.OperationStatus
import com.example.domain.SortDirection
import com.example.domain.SortField
import com.example.domain.SortSpec
import com.example.domain.StorageVolumeInfo
import com.example.storage.ConflictResolutionRequest
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortMenuSheet(
  currentSort: SortSpec,
  onSelect: (SortSpec) -> Unit,
  onDismiss: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = tokens.surface,
  ) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
      Text("Sort by", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
      Spacer(modifier = Modifier.height(10.dp))
      SortField.entries.forEach { field ->
        val selected = currentSort.field == field
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              val nextDir = if (selected && currentSort.direction == SortDirection.DESCENDING) {
                SortDirection.ASCENDING
              } else if (selected) {
                SortDirection.DESCENDING
              } else {
                currentSort.direction
              }
              onSelect(SortSpec(field, nextDir))
              onDismiss()
            }
            .padding(vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(selected = selected, onClick = null)
          Text(
            text = field.label,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textPrimary,
            modifier = Modifier
              .weight(1f)
              .padding(start = 10.dp),
          )
          if (selected) {
            Icon(
              imageVector = if (currentSort.direction == SortDirection.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
              contentDescription = currentSort.direction.name,
              tint = tokens.primaryAccent,
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
fun FileInfoDialog(
  item: FileItem,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(item.name, style = MaterialTheme.typography.titleMedium) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InfoRow("Type", item.mimeType.ifBlank { item.category.label })
        InfoRow("Size", FormatUtils.formatBytes(item.sizeBytes))
        InfoRow("Modified", FormatUtils.formatDateTime(item.dateModifiedMillis))
        InfoRow("Location", item.relativePath.ifBlank { item.bucketName }.ifBlank { "Device Storage" })
        if (item.width > 0 && item.height > 0) {
          InfoRow("Resolution", "${item.width} × ${item.height}")
        }
        if (item.durationMs > 0L) {
          InfoRow("Duration", FormatUtils.formatDuration(item.durationMs))
        }
        if (!item.artist.isNullOrBlank()) InfoRow("Artist", item.artist)
        if (!item.album.isNullOrBlank()) InfoRow("Album", item.album)
        InfoRow("URI", item.uriString)
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
private fun InfoRow(label: String, value: String) {
  val tokens = LocalAetherTokens.current
  Column {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
    Text(text = value, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
  }
}

@Composable
fun ConfirmActionDialog(
  title: String,
  message: String,
  confirmLabel: String,
  isDestructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isDestructive) tokens.danger else tokens.primaryAccent,
        ),
        modifier = Modifier.testTag("confirm_dialog_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun TextInputDialog(
  title: String,
  initialValue: String,
  label: String,
  confirmLabel: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var value by remember { mutableStateOf(initialValue) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("text_input_dialog_field"),
      )
    },
    confirmButton = {
      Button(
        onClick = { if (value.isNotBlank()) onConfirm(value.trim()) },
        enabled = value.isNotBlank(),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun ConflictResolutionDialog(
  request: ConflictResolutionRequest,
  onPickAlternateDestination: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = { request.onChoice(ConflictChoice.CANCEL, null) },
    title = { Text("File already exists") },
    text = {
      Text(
        "'${request.fileName}' already exists in '${request.destinationLabel}'. Aether Files never silently overwrites your files. Choose how to proceed:",
      )
    },
    confirmButton = {
      Button(onClick = { request.onChoice(ConflictChoice.RENAME_INCOMING, null) }) {
        Text("Keep both (Rename)")
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPickAlternateDestination) {
          Text("Pick folder")
        }
        TextButton(onClick = { request.onChoice(ConflictChoice.CANCEL, null) }) {
          Text("Cancel")
        }
      }
    },
  )
}

@Composable
fun DestinationFolderDialog(
  title: String,
  volumes: List<StorageVolumeInfo>,
  onSelectDestinationUri: (String) -> Unit,
  onPickSafFolder: () -> Unit,
  onDismiss: () -> Unit,
) {
  val writableVolumes = volumes.filter { it.hasPersistedPermission && it.rootUriString.isNotBlank() }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "Select a destination folder or authorize a SAF directory:",
          style = MaterialTheme.typography.bodyMedium,
        )
        LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
          items(writableVolumes, key = { it.id }) { vol ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectDestinationUri(vol.rootUriString) }
                .padding(vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Default.Folder, contentDescription = null)
              Text(
                text = vol.label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
          }
        }
        OutlinedButton(onClick = onPickSafFolder, modifier = Modifier.fillMaxWidth()) {
          Text("Choose another folder (SAF)")
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun OperationsProgressBanner(
  operations: List<OperationProgress>,
  onCancel: (String) -> Unit,
  onDismissCompleted: () -> Unit,
) {
  val active = operations.filter { it.status == OperationStatus.RUNNING || it.status == OperationStatus.PENDING || it.status == OperationStatus.FAILED }
  if (active.isEmpty()) return
  val latest = active.first()
  val tokens = LocalAetherTokens.current

  AetherGlassCard(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "${latest.type.name}: ${latest.currentFileName}",
          style = MaterialTheme.typography.titleSmall,
          color = tokens.textPrimary,
          modifier = Modifier.weight(1f),
        )
        if (latest.status == OperationStatus.RUNNING) {
          TextButton(onClick = { onCancel(latest.id) }) { Text("Cancel") }
        } else {
          TextButton(onClick = onDismissCompleted) { Text("Dismiss") }
        }
      }
      if (latest.status == OperationStatus.RUNNING && latest.totalBytes > 0L) {
        val progress = (latest.processedBytes.toFloat() / latest.totalBytes.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
      }
      latest.errorMessage?.let { err ->
        Text(text = err, style = MaterialTheme.typography.bodySmall, color = tokens.danger)
      }
    }
  }
}

@Composable
fun InternalDocumentViewerDialog(
  item: FileItem,
  onOpenExternal: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val isPdf = FileCategorizer.isInternalPdfViewable(item.extension, item.mimeType)
  val isText = FileCategorizer.isInternalTextViewable(item.extension, item.mimeType)

  if (isPdf) {
    PdfViewerDialog(item = item, onOpenExternal = onOpenExternal, onDismiss = onDismiss)
    return
  }

  val contentText = remember(item.uriString) {
    if (!isText) null
    else runCatching {
      val uri = Uri.parse(item.uriString)
      val stream = if (uri.scheme == "file") File(uri.path!!).inputStream() else context.contentResolver.openInputStream(uri)
      stream?.bufferedReader()?.use { reader ->
        val chars = CharArray(32_768)
        val read = reader.read(chars)
        if (read > 0) String(chars, 0, read) else "(Empty file)"
      } ?: "Unable to read file stream."
    }.getOrElse { "Error reading text: ${it.message}" }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(item.name, style = MaterialTheme.typography.titleMedium) },
    text = {
      if (contentText != null) {
        Text(
          text = contentText,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier
            .heightIn(max = 360.dp)
            .verticalScroll(rememberScrollState()),
        )
      } else {
        Text("This format requires an external viewer installed on your device.")
      }
    },
    confirmButton = {
      Button(onClick = onOpenExternal) { Text("Open in External App") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
private fun PdfViewerDialog(
  item: FileItem,
  onOpenExternal: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var pageIndex by remember { mutableIntStateOf(0) }
  var pageCount by remember { mutableIntStateOf(0) }
  var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  DisposableEffect(item.uriString, pageIndex) {
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    try {
      val uri = Uri.parse(item.uriString)
      pfd = if (uri.scheme == "file") {
        ParcelFileDescriptor.open(File(uri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
      } else {
        context.contentResolver.openFileDescriptor(uri, "r")
      }
      if (pfd != null) {
        renderer = PdfRenderer(pfd)
        pageCount = renderer.pageCount
        if (pageCount > 0) {
          val safeIdx = pageIndex.coerceIn(0, pageCount - 1)
          renderer.openPage(safeIdx).use { page ->
            val w = (page.width * 1.5f).toInt().coerceIn(300, 1400)
            val h = (page.height * 1.5f).toInt().coerceIn(300, 2000)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            renderedBitmap = bmp
          }
        }
      } else {
        errorMsg = "Cannot open PDF descriptor."
      }
    } catch (e: Exception) {
      errorMsg = e.message ?: "Unable to render PDF."
    }

    onDispose {
      runCatching { renderer?.close() }
      runCatching { pfd?.close() }
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${item.name} (${pageIndex + 1}/$pageCount)", style = MaterialTheme.typography.titleSmall) },
    text = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val bmp = renderedBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "PDF page ${pageIndex + 1}",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 360.dp),
          )
        } else if (errorMsg != null) {
          Text(errorMsg!!, style = MaterialTheme.typography.bodyMedium)
        }
        if (pageCount > 1) {
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
              Text("Prev")
            }
            OutlinedButton(onClick = { if (pageIndex + 1 < pageCount) pageIndex++ }, enabled = pageIndex + 1 < pageCount) {
              Text("Next")
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onOpenExternal) { Text("External App") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
