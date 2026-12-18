package com.example.storage

import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.database.TrashDao
import com.example.database.TrashEntryEntity
import com.example.domain.FileItem
import com.example.domain.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

sealed class TrashMoveResult {
  data class MovedToAppTrash(val entry: TrashEntryEntity) : TrashMoveResult()
  data class RequiresSystemTrashConsent(val pendingIntent: PendingIntent, val item: FileItem) : TrashMoveResult()
  data class Failed(val reason: String) : TrashMoveResult()
}

sealed class RestoreResult {
  data class Restored(val restoredUri: String) : RestoreResult()
  data class OriginalDestinationMissing(val entry: TrashEntryEntity) : RestoreResult()
  data class RequiresSystemRestoreConsent(val pendingIntent: PendingIntent) : RestoreResult()
  data class Failed(val reason: String) : RestoreResult()
}

class TrashManager(
  private val context: Context,
  private val trashDao: TrashDao,
) {
  private val trashRoot: File by lazy {
    File(context.filesDir, "app_trash").apply { mkdirs() }
  }

  fun observeTrash(): Flow<List<TrashEntryEntity>> = trashDao.observeTrash()

  suspend fun moveToTrash(
    item: FileItem,
    retentionDays: Int,
  ): TrashMoveResult = withContext(Dispatchers.IO) {
    val uri = Uri.parse(item.uriString)
    val now = System.currentTimeMillis()
    val expiresAt = now + retentionDays.coerceAtLeast(1) * 86_400_000L

    if (item.isMediaStoreItem && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      return@withContext runCatching {
        val pendingIntent = MediaStore.createTrashRequest(context.contentResolver, listOf(uri), true)
        TrashMoveResult.RequiresSystemTrashConsent(pendingIntent, item)
      }.getOrElse { err ->
        TrashMoveResult.Failed(err.message ?: "Unable to request MediaStore trash.")
      }
    }

    // App-managed trash preservation for SAF/local files
    runCatching {
      val trashId = UUID.randomUUID().toString()
      val preservedFile = File(trashRoot, "$trashId.bin")

      val input = if (uri.scheme == "file") {
        FileInputStream(File(uri.path ?: throw IllegalArgumentException("Missing path")))
      } else {
        context.contentResolver.openInputStream(uri)
          ?: throw IllegalStateException("Cannot read file to move to Trash.")
      }

      var copiedBytes = 0L
      input.use { inStream ->
        FileOutputStream(preservedFile).use { outStream ->
          val buf = ByteArray(64 * 1024)
          while (true) {
            val read = inStream.read(buf)
            if (read <= 0) break
            outStream.write(buf, 0, read)
            copiedBytes += read
          }
          outStream.flush()
        }
      }

      if (item.sizeBytes > 0L && copiedBytes != item.sizeBytes) {
        preservedFile.delete()
        throw IllegalStateException("Trash copy verification failed; original preserved.")
      }

      val originalDeleted = when {
        uri.scheme == "file" -> File(uri.path!!).delete()
        DocumentsContract.isDocumentUri(context, uri) -> DocumentsContract.deleteDocument(context.contentResolver, uri)
        else -> context.contentResolver.delete(uri, null, null) > 0
      }

      if (!originalDeleted) {
        preservedFile.delete()
        throw SecurityException("Could not remove original after preserving copy; original kept intact.")
      }

      val entity = TrashEntryEntity(
        trashId = trashId,
        originalUri = item.uriString,
        trashFilePath = preservedFile.absolutePath,
        isMediaStoreTrashed = false,
        originalDisplayName = item.name,
        originalRelativePath = item.relativePath.ifBlank { item.bucketName },
        mimeType = item.mimeType,
        sizeBytes = copiedBytes,
        deletedAt = now,
        expiresAt = expiresAt,
      )
      trashDao.insert(entity)
      TrashMoveResult.MovedToAppTrash(entity)
    }.getOrElse { err ->
      TrashMoveResult.Failed(err.message ?: "Failed to move to Trash.")
    }
  }

  suspend fun recordMediaStoreTrashed(item: FileItem, retentionDays: Int) {
    val now = System.currentTimeMillis()
    trashDao.insert(
      TrashEntryEntity(
        trashId = "ms_${item.uriString.hashCode()}_$now",
        originalUri = item.uriString,
        trashFilePath = null,
        isMediaStoreTrashed = true,
        originalDisplayName = item.name,
        originalRelativePath = item.relativePath.ifBlank { item.bucketName },
        mimeType = item.mimeType,
        sizeBytes = item.sizeBytes,
        deletedAt = now,
        expiresAt = now + retentionDays.coerceAtLeast(1) * 86_400_000L,
      ),
    )
  }

  suspend fun restoreEntry(
    entry: TrashEntryEntity,
    alternateDestinationTreeUri: Uri? = null,
  ): RestoreResult = withContext(Dispatchers.IO) {
    if (entry.isMediaStoreTrashed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      return@withContext runCatching {
        val pending = MediaStore.createTrashRequest(context.contentResolver, listOf(Uri.parse(entry.originalUri)), false)
        RestoreResult.RequiresSystemRestoreConsent(pending)
      }.getOrElse { err ->
        RestoreResult.Failed(err.message ?: "Unable to restore MediaStore item.")
      }
    }

    val preserved = entry.trashFilePath?.let { File(it) }
    if (preserved == null || !preserved.exists()) {
      return@withContext RestoreResult.Failed("Preserved trash file no longer exists on disk.")
    }

    // Try alternate SAF destination if provided
    if (alternateDestinationTreeUri != null) {
      return@withContext restoreToSafTree(entry, preserved, alternateDestinationTreeUri)
    }

    // Try original file location if it was a file:// URI and its parent exists
    val origUri = Uri.parse(entry.originalUri)
    if (origUri.scheme == "file") {
      val targetFile = File(origUri.path ?: "")
      val parentDir = targetFile.parentFile
      if (parentDir == null || !parentDir.exists() || !parentDir.canWrite()) {
        return@withContext RestoreResult.OriginalDestinationMissing(entry)
      }
      val existingNames = parentDir.list()?.toSet() ?: emptySet()
      val safeName = FormatUtils.generateNonConflictingName(entry.originalDisplayName, existingNames)
      val outFile = File(parentDir, safeName)
      return@withContext runCatching {
        preserved.copyTo(outFile, overwrite = false)
        if (outFile.length() != preserved.length()) {
          outFile.delete()
          throw IllegalStateException("Restored file size verification failed.")
        }
        preserved.delete()
        trashDao.deleteById(entry.trashId)
        RestoreResult.Restored(Uri.fromFile(outFile).toString())
      }.getOrElse { err ->
        RestoreResult.Failed(err.message ?: "Restore failed.")
      }
    }

    // For non-file SAF/content URIs, check if original parent tree is still accessible
    return@withContext RestoreResult.OriginalDestinationMissing(entry)
  }

  private fun restoreToSafTree(
    entry: TrashEntryEntity,
    preserved: File,
    treeUri: Uri,
  ): RestoreResult {
    return runCatching {
      val dir = DocumentFile.fromTreeUri(context, treeUri)
        ?: throw IllegalStateException("Selected folder is not accessible.")
      val existing = dir.listFiles().mapNotNull { it.name }.toSet()
      val safeName = FormatUtils.generateNonConflictingName(entry.originalDisplayName, existing)
      val newDoc = dir.createFile(entry.mimeType.ifBlank { "application/octet-stream" }, safeName)
        ?: throw IllegalStateException("Could not create restored file in selected folder.")

      var written = 0L
      FileInputStream(preserved).use { input ->
        context.contentResolver.openOutputStream(newDoc.uri)?.use { output ->
          val buf = ByteArray(64 * 1024)
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            output.write(buf, 0, read)
            written += read
          }
          output.flush()
        } ?: throw IllegalStateException("Unable to open destination output stream.")
      }

      if (written != preserved.length()) {
        DocumentsContract.deleteDocument(context.contentResolver, newDoc.uri)
        throw IllegalStateException("Restore verification failed.")
      }

      preserved.delete()
      kotlinx.coroutines.runBlocking { trashDao.deleteById(entry.trashId) }
      RestoreResult.Restored(newDoc.uri.toString())
    }.getOrElse { err ->
      RestoreResult.Failed(err.message ?: "Restore to alternate folder failed.")
    }
  }

  suspend fun markRestored(trashId: String) {
    trashDao.deleteById(trashId)
  }

  suspend fun permanentlyDelete(entry: TrashEntryEntity): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      entry.trashFilePath?.let { path ->
        val f = File(path)
        if (f.exists()) f.delete()
      }
      trashDao.deleteById(entry.trashId)
    }
  }

  suspend fun emptyAppTrash(): Int = withContext(Dispatchers.IO) {
    val entries = trashDao.getTrashSnapshot().filter { !it.isMediaStoreTrashed }
    var removed = 0
    for (entry in entries) {
      entry.trashFilePath?.let { File(it).delete() }
      trashDao.deleteById(entry.trashId)
      removed++
    }
    removed
  }

  fun fallbackRestoredDirectory(): File {
    return File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir, "restored").apply { mkdirs() }
  }
}
