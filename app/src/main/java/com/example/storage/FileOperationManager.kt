package com.example.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.domain.ConflictChoice
import com.example.domain.FileItem
import com.example.domain.FileOpType
import com.example.domain.FormatUtils
import com.example.domain.OperationProgress
import com.example.domain.OperationStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

data class ConflictResolutionRequest(
  val operationId: String,
  val fileName: String,
  val destinationLabel: String,
  val onChoice: (ConflictChoice, String?) -> Unit,
)

class FileOperationManager(private val context: Context) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val activeJobs = ConcurrentHashMap<String, Job>()

  private val _operations = MutableStateFlow<List<OperationProgress>>(emptyList())
  val operations: StateFlow<List<OperationProgress>> = _operations.asStateFlow()

  private val _pendingConflict = MutableStateFlow<ConflictResolutionRequest?>(null)
  val pendingConflict: StateFlow<ConflictResolutionRequest?> = _pendingConflict.asStateFlow()

  fun cancelOperation(operationId: String) {
    activeJobs[operationId]?.cancel()
    updateOperation(operationId) {
      it.copy(status = OperationStatus.CANCELLED, errorMessage = "Cancelled by user")
    }
  }

  fun dismissCompletedOperations() {
    _operations.update { list ->
      list.filter { it.status == OperationStatus.RUNNING || it.status == OperationStatus.PENDING || it.status == OperationStatus.CONFLICT }
    }
  }

  fun copyFiles(
    sources: List<FileItem>,
    destinationDirUri: String,
    onCompleted: () -> Unit = {},
  ): String {
    return enqueueTransfer(FileOpType.COPY, sources, destinationDirUri, deleteSourceAfterVerify = false, onCompleted)
  }

  fun moveFiles(
    sources: List<FileItem>,
    destinationDirUri: String,
    onCompleted: () -> Unit = {},
  ): String {
    return enqueueTransfer(FileOpType.MOVE, sources, destinationDirUri, deleteSourceAfterVerify = true, onCompleted)
  }

  fun renameFile(item: FileItem, newName: String, onResult: (Result<String>) -> Unit) {
    val opId = UUID.randomUUID().toString()
    addOperation(
      OperationProgress(
        id = opId,
        type = FileOpType.RENAME,
        sourceUri = item.uriString,
        destinationUri = null,
        currentFileName = item.name,
        status = OperationStatus.RUNNING,
      ),
    )

    val job = scope.launch {
      val result = runCatching {
        val clean = newName.trim()
        require(clean.isNotEmpty() && !clean.contains('/') && !clean.contains('\\')) { "Invalid filename." }
        val uri = Uri.parse(item.uriString)
        when {
          uri.scheme == "file" -> {
            val file = File(uri.path ?: throw IllegalArgumentException("Missing path"))
            val target = File(file.parentFile, clean)
            if (target.exists()) throw IllegalStateException("File '$clean' already exists.")
            if (!file.renameTo(target)) throw SecurityException("Rename failed on filesystem.")
            Uri.fromFile(target).toString()
          }
          DocumentsContract.isDocumentUri(context, uri) -> {
            val renamed = DocumentsContract.renameDocument(context.contentResolver, uri, clean)
              ?: throw IllegalStateException("SAF provider did not return renamed URI.")
            renamed.toString()
          }
          else -> {
            val values = ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, clean)
            }
            val updated = context.contentResolver.update(uri, values, null, null)
            if (updated <= 0) {
              throw SecurityException("MediaStore declined rename. System write consent may be required on Android 11+.")
            }
            uri.toString()
          }
        }
      }
      result.onSuccess {
        updateOperation(opId) { it.copy(status = OperationStatus.COMPLETED, destinationUri = it.sourceUri) }
      }.onFailure { err ->
        updateOperation(opId) { it.copy(status = OperationStatus.FAILED, errorMessage = err.message) }
      }
      onResult(result)
    }
    activeJobs[opId] = job
  }

  fun deleteFiles(
    items: List<FileItem>,
    onNeedsConsent: ((List<Uri>) -> Unit)? = null,
    onCompleted: (Int, Int) -> Unit = { _, _ -> },
  ) {
    val opId = UUID.randomUUID().toString()
    addOperation(
      OperationProgress(
        id = opId,
        type = FileOpType.DELETE,
        sourceUri = items.firstOrNull()?.uriString.orEmpty(),
        destinationUri = null,
        currentFileName = items.firstOrNull()?.name.orEmpty(),
        totalCount = items.size,
        status = OperationStatus.RUNNING,
      ),
    )

    val job = scope.launch {
      var deleted = 0
      val consentNeeded = mutableListOf<Uri>()

      items.forEachIndexed { idx, item ->
        coroutineContext.ensureActive()
        updateOperation(opId) { it.copy(currentFileName = item.name, processedCount = idx) }
        val uri = Uri.parse(item.uriString)
        val ok = runCatching {
          deleteSingleUri(uri)
        }.getOrElse { err ->
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && err is SecurityException) {
            consentNeeded.add(uri)
          }
          false
        }
        if (ok) deleted++
      }

      if (consentNeeded.isNotEmpty() && onNeedsConsent != null) {
        onNeedsConsent(consentNeeded)
      }

      val failed = items.size - deleted
      updateOperation(opId) {
        it.copy(
          processedCount = deleted,
          status = if (deleted == 0 && failed > 0) OperationStatus.FAILED else OperationStatus.COMPLETED,
          errorMessage = if (failed > 0) "$failed item(s) could not be deleted or require system confirmation." else null,
        )
      }
      onCompleted(deleted, failed)
    }
    activeJobs[opId] = job
  }

  private fun deleteSingleUri(uri: Uri): Boolean {
    return when {
      uri.scheme == "file" -> {
        val file = File(uri.path ?: return false)
        if (file.isDirectory) file.deleteRecursively() else file.delete()
      }
      DocumentsContract.isDocumentUri(context, uri) -> {
        DocumentsContract.deleteDocument(context.contentResolver, uri)
      }
      else -> {
        context.contentResolver.delete(uri, null, null) > 0
      }
    }
  }

  private fun enqueueTransfer(
    type: FileOpType,
    sources: List<FileItem>,
    initialDestDirUri: String,
    deleteSourceAfterVerify: Boolean,
    onCompleted: () -> Unit,
  ): String {
    val opId = UUID.randomUUID().toString()
    val totalBytes = sources.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    addOperation(
      OperationProgress(
        id = opId,
        type = type,
        sourceUri = sources.firstOrNull()?.uriString.orEmpty(),
        destinationUri = initialDestDirUri,
        currentFileName = sources.firstOrNull()?.name.orEmpty(),
        totalBytes = totalBytes,
        totalCount = sources.size,
        status = OperationStatus.RUNNING,
      ),
    )

    val job = scope.launch {
      var processedBytesTotal = 0L
      var processedCount = 0
      var activeDestUri = initialDestDirUri

      try {
        for (item in sources) {
          coroutineContext.ensureActive()
          updateOperation(opId) { it.copy(currentFileName = item.name, processedCount = processedCount) }

          var targetName = item.name
          val existingNames = listDestinationNames(activeDestUri)
          if (targetName in existingNames) {
            val resolution = awaitConflictChoice(opId, targetName, activeDestUri)
            when (resolution.first) {
              ConflictChoice.CANCEL -> {
                updateOperation(opId) { it.copy(status = OperationStatus.CANCELLED, errorMessage = "Operation cancelled on conflict") }
                return@launch
              }
              ConflictChoice.CHOOSE_OTHER_DESTINATION -> {
                val alternate = resolution.second
                if (alternate.isNullOrBlank()) {
                  updateOperation(opId) { it.copy(status = OperationStatus.CANCELLED) }
                  return@launch
                }
                activeDestUri = alternate
                val altNames = listDestinationNames(activeDestUri)
                if (targetName in altNames) {
                  targetName = FormatUtils.generateNonConflictingName(targetName, altNames)
                }
              }
              ConflictChoice.RENAME_INCOMING -> {
                targetName = FormatUtils.generateNonConflictingName(targetName, existingNames)
              }
            }
          }

          val writtenBytes = copySingleItem(
            source = item,
            destDirUriString = activeDestUri,
            targetName = targetName,
            onBytesChunk = { delta ->
              processedBytesTotal += delta
              updateOperation(opId) { it.copy(processedBytes = processedBytesTotal) }
            },
          )

          // Verify destination bytes before ever removing original in MOVE
          if (item.sizeBytes > 0L && writtenBytes != item.sizeBytes) {
            throw IllegalStateException("Copy verification failed for ${item.name} ($writtenBytes != ${item.sizeBytes} bytes)")
          }

          if (deleteSourceAfterVerify) {
            val deleted = runCatching { deleteSingleUri(Uri.parse(item.uriString)) }.getOrDefault(false)
            if (!deleted) {
              throw IllegalStateException("Copied ${item.name} safely, but original could not be deleted without system consent. Original retained.")
            }
          }

          processedCount++
          updateOperation(opId) { it.copy(processedCount = processedCount) }
        }

        updateOperation(opId) {
          it.copy(
            processedCount = sources.size,
            processedBytes = totalBytes,
            status = OperationStatus.COMPLETED,
          )
        }
        onCompleted()
      } catch (e: Exception) {
        updateOperation(opId) {
          it.copy(
            status = if (e is kotlinx.coroutines.CancellationException) OperationStatus.CANCELLED else OperationStatus.FAILED,
            errorMessage = e.message ?: "File operation failed",
          )
        }
      } finally {
        activeJobs.remove(opId)
      }
    }
    activeJobs[opId] = job
    return opId
  }

  private suspend fun awaitConflictChoice(
    operationId: String,
    fileName: String,
    destUri: String,
  ): Pair<ConflictChoice, String?> {
    updateOperation(operationId) {
      it.copy(status = OperationStatus.CONFLICT, conflictFileName = fileName)
    }
    val deferred = CompletableDeferred<Pair<ConflictChoice, String?>>()
    _pendingConflict.value = ConflictResolutionRequest(
      operationId = operationId,
      fileName = fileName,
      destinationLabel = Uri.parse(destUri).lastPathSegment ?: destUri,
      onChoice = { choice, altUri ->
        _pendingConflict.value = null
        updateOperation(operationId) { it.copy(status = OperationStatus.RUNNING, conflictFileName = null) }
        deferred.complete(choice to altUri)
      },
    )
    return deferred.await()
  }

  private fun listDestinationNames(destDirUriString: String): Set<String> {
    val destUri = Uri.parse(destDirUriString)
    return if (destUri.scheme == "file") {
      val dir = File(destUri.path ?: return emptySet())
      dir.list()?.toSet() ?: emptySet()
    } else {
      val doc = DocumentFile.fromTreeUri(context, destUri) ?: DocumentFile.fromSingleUri(context, destUri)
      doc?.listFiles()?.mapNotNull { it.name }?.toSet() ?: emptySet()
    }
  }

  private suspend fun copySingleItem(
    source: FileItem,
    destDirUriString: String,
    targetName: String,
    onBytesChunk: (Long) -> Unit,
  ): Long {
    val srcUri = Uri.parse(source.uriString)
    val destDirUri = Uri.parse(destDirUriString)
    val buffer = ByteArray(64 * 1024)
    var totalWritten = 0L

    val inputStream = if (srcUri.scheme == "file") {
      FileInputStream(File(srcUri.path ?: throw IllegalArgumentException("Invalid source path")))
    } else {
      context.contentResolver.openInputStream(srcUri)
        ?: throw IllegalStateException("Unable to open source stream for ${source.name}")
    }

    inputStream.use { input ->
      val outputStream = if (destDirUri.scheme == "file") {
        val dir = File(destDirUri.path ?: throw IllegalArgumentException("Invalid destination path"))
        if (!dir.exists()) dir.mkdirs()
        FileOutputStream(File(dir, targetName))
      } else {
        val parentDoc = DocumentFile.fromTreeUri(context, destDirUri)
          ?: throw IllegalStateException("Destination SAF folder is not accessible")
        val newDoc = parentDoc.createFile(source.mimeType.ifBlank { "application/octet-stream" }, targetName)
          ?: throw IllegalStateException("SAF provider failed to create $targetName")
        context.contentResolver.openOutputStream(newDoc.uri)
          ?: throw IllegalStateException("Unable to open output stream for $targetName")
      }

      outputStream.use { output ->
        while (true) {
          coroutineContext.ensureActive()
          val read = input.read(buffer)
          if (read <= 0) break
          output.write(buffer, 0, read)
          totalWritten += read
          onBytesChunk(read.toLong())
        }
        output.flush()
      }
    }
    return totalWritten
  }

  private fun addOperation(op: OperationProgress) {
    _operations.update { listOf(op) + it.take(19) }
  }

  private fun updateOperation(id: String, transform: (OperationProgress) -> OperationProgress) {
    _operations.update { list -> list.map { if (it.id == id) transform(it) else it } }
  }
}
