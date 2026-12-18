package com.example.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BrowseLocation(
  val title: String,
  val uriString: String,
  val isSafTree: Boolean,
)

class SafStorageBrowser(private val context: Context) {

  fun takePersistablePermission(treeUri: Uri) {
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    runCatching {
      context.contentResolver.takePersistableUriPermission(treeUri, flags)
    }.onFailure {
      runCatching {
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }
  }

  fun listPersistedTreeUris(): List<Uri> =
    context.contentResolver.persistedUriPermissions
      .filter { it.isReadPermission }
      .map { it.uri }

  suspend fun listChildren(
    locationUriString: String,
    includeHidden: Boolean,
  ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
    runCatching {
      val uri = Uri.parse(locationUriString)
      if (uri.scheme == "file") {
        listFileDirectory(File(uri.path ?: Environment.getExternalStorageDirectory().path), includeHidden)
      } else {
        listSafDocumentDirectory(uri, includeHidden)
      }
    }
  }

  private fun listFileDirectory(dir: File, includeHidden: Boolean): List<FileItem> {
    if (!dir.exists() || !dir.isDirectory) return emptyList()
    // Strictly avoid scanning restricted Android/data or Android/obb directories
    val pathNorm = dir.absolutePath.replace('\\', '/')
    if (pathNorm.contains("/Android/data") || pathNorm.contains("/Android/obb")) {
      throw SecurityException("Restricted Android app directory cannot be browsed directly on scoped storage.")
    }

    val children = dir.listFiles() ?: throw SecurityException(
      "Folder contents require All Files Access on Android 11+ or SAF authorization. Grant All Files Access or pick this folder via SAF.",
    )
    return children.mapNotNull { child ->
      val hidden = child.isHidden || child.name.startsWith(".")
      if (!includeHidden && hidden) return@mapNotNull null
      val isDir = child.isDirectory
      val ext = if (isDir) "" else FileCategorizer.extractExtension(child.name)
      val mime = if (isDir) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeFromExtension(ext)
      FileItem(
        uriString = Uri.fromFile(child).toString(),
        name = child.name,
        extension = ext,
        mimeType = mime,
        category = FileCategorizer.categorize(child.name, mime, child.parent.orEmpty(), isDir),
        sizeBytes = if (isDir) 0L else child.length(),
        dateModifiedMillis = child.lastModified(),
        relativePath = child.parentFile?.name.orEmpty(),
        isDirectory = isDir,
        isHidden = hidden,
        isMediaStoreItem = false,
      )
    }
  }

  private fun listSafDocumentDirectory(treeOrDocUri: Uri, includeHidden: Boolean): List<FileItem> {
    val docFile = if (DocumentsContract.isDocumentUri(context, treeOrDocUri)) {
      DocumentFile.fromSingleUri(context, treeOrDocUri) ?: DocumentFile.fromTreeUri(context, treeOrDocUri)
    } else {
      DocumentFile.fromTreeUri(context, treeOrDocUri)
    } ?: throw IllegalArgumentException("Unable to resolve SAF document tree.")

    val items = mutableListOf<FileItem>()
    val children = docFile.listFiles()
    for (child in children) {
      val name = child.name ?: continue
      val hidden = name.startsWith(".")
      if (!includeHidden && hidden) continue
      val isDir = child.isDirectory
      val mime = child.type ?: if (isDir) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeFromExtension(FileCategorizer.extractExtension(name))
      items.add(
        FileItem(
          uriString = child.uri.toString(),
          name = name,
          extension = if (isDir) "" else FileCategorizer.extractExtension(name),
          mimeType = mime,
          category = if (isDir) FileCategory.FOLDERS else FileCategorizer.categorize(name, mime, docFile.name.orEmpty(), false),
          sizeBytes = if (isDir) 0L else child.length(),
          dateModifiedMillis = child.lastModified(),
          relativePath = docFile.name.orEmpty(),
          isDirectory = isDir,
          isHidden = hidden,
          isMediaStoreItem = false,
          providerAuthority = child.uri.authority,
        ),
      )
    }
    return items
  }

  suspend fun createFolder(parentUriString: String, folderName: String): Result<FileItem> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanName = folderName.trim()
      require(cleanName.isNotEmpty() && !cleanName.contains('/') && !cleanName.contains('\\')) {
        "Invalid folder name."
      }
      val uri = Uri.parse(parentUriString)
      if (uri.scheme == "file") {
        val parent = File(uri.path ?: throw IllegalArgumentException("Missing path"))
        val target = File(parent, cleanName)
        if (target.exists()) throw IllegalStateException("Folder already exists: $cleanName")
        if (!target.mkdirs()) throw SecurityException("Cannot create folder directly here; try an authorized SAF folder.")
        FileItem(
          uriString = Uri.fromFile(target).toString(),
          name = target.name,
          extension = "",
          mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
          category = FileCategory.FOLDERS,
          sizeBytes = 0L,
          dateModifiedMillis = target.lastModified(),
          relativePath = parent.name,
          isDirectory = true,
          isMediaStoreItem = false,
        )
      } else {
        val parentDoc = resolveDirectoryDocument(uri)
          ?: throw IllegalStateException("Cannot access parent SAF directory.")
        if (parentDoc.findFile(cleanName) != null) {
          throw IllegalStateException("A file or folder named '$cleanName' already exists.")
        }
        val created = parentDoc.createDirectory(cleanName)
          ?: throw IllegalStateException("SAF provider declined folder creation.")
        FileItem(
          uriString = created.uri.toString(),
          name = created.name ?: cleanName,
          extension = "",
          mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
          category = FileCategory.FOLDERS,
          sizeBytes = 0L,
          dateModifiedMillis = created.lastModified(),
          relativePath = parentDoc.name.orEmpty(),
          isDirectory = true,
          isMediaStoreItem = false,
          providerAuthority = created.uri.authority,
        )
      }
    }
  }

  fun resolveDirectoryDocument(uri: Uri): DocumentFile? {
    return DocumentFile.fromTreeUri(context, uri)
      ?: if (DocumentsContract.isDocumentUri(context, uri)) DocumentFile.fromSingleUri(context, uri) else null
  }

  companion object {
    fun guessMimeFromExtension(ext: String): String {
      return when (ext.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "heic", "heif" -> "image/heic"
        "avif" -> "image/avif"
        "dng" -> "image/x-adobe-dng"
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "avi" -> "video/x-msvideo"
        "3gp" -> "video/3gpp"
        "ts" -> "video/mp2t"
        "flv" -> "video/x-flv"
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "pdf" -> "application/pdf"
        "txt", "log", "md" -> "text/plain"
        "json" -> "application/json"
        "csv" -> "text/csv"
        "zip" -> "application/zip"
        "rar" -> "application/vnd.rar"
        "7z" -> "application/x-7z-compressed"
        "tar" -> "application/x-tar"
        "gz" -> "application/gzip"
        "apk" -> "application/vnd.android.package-archive"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        else -> "application/octet-stream"
      }
    }
  }
}
