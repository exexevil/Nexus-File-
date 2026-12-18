package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FileCategorizer {
  private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "avif", "dng")
  private val videoExtensions = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts", "flv")
  private val audioExtensions = setOf("mp3", "flac", "wav", "aac", "ogg", "opus", "m4a", "wma", "aiff")
  private val documentExtensions = setOf(
    "pdf", "txt", "md", "csv", "json", "xml", "log",
    "doc", "docx", "xls", "xlsx", "ppt", "pptx",
    "odt", "ods", "odp", "rtf", "epub", "zip", "rar", "7z", "tar", "gz",
  )

  fun categorize(
    name: String,
    mimeType: String,
    relativePath: String,
    isDirectory: Boolean = false,
  ): FileCategory {
    if (isDirectory) return FileCategory.FOLDERS
    val ext = extractExtension(name)
    val lowerMime = mimeType.lowercase(Locale.ROOT)
    val lowerPath = relativePath.lowercase(Locale.ROOT)

    return when {
      lowerMime.startsWith("image/") || ext in imageExtensions -> FileCategory.IMAGES
      lowerMime.startsWith("video/") || ext in videoExtensions -> FileCategory.VIDEOS
      lowerMime.startsWith("audio/") || ext in audioExtensions -> FileCategory.AUDIO
      ext in documentExtensions ||
        lowerMime.startsWith("text/") ||
        lowerMime == "application/pdf" ||
        lowerMime == "application/zip" ||
        lowerMime.contains("officedocument") ||
        lowerMime.contains("msword") ||
        lowerMime.contains("ms-excel") ||
        lowerMime.contains("ms-powerpoint") -> FileCategory.DOCUMENTS
      lowerPath.startsWith("download") || lowerPath.contains("/download") -> FileCategory.DOWNLOADS
      else -> FileCategory.OTHER
    }
  }

  fun isDownloadPath(relativePath: String): Boolean {
    val lower = relativePath.lowercase(Locale.ROOT)
    return lower == "download" || lower.startsWith("download/") || lower.startsWith("downloads/") || lower.contains("/download/")
  }

  fun isScreenshot(name: String, relativePath: String): Boolean {
    val lowerName = name.lowercase(Locale.ROOT)
    val lowerPath = relativePath.lowercase(Locale.ROOT)
    return lowerPath.contains("screenshots") || lowerName.startsWith("screenshot")
  }

  fun extractExtension(name: String): String {
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.length - 1) return ""
    return name.substring(dot + 1).lowercase(Locale.ROOT)
  }

  fun isInternalTextViewable(extension: String, mimeType: String): Boolean {
    val ext = extension.lowercase(Locale.ROOT)
    return ext in setOf("txt", "md", "log", "csv", "json", "xml", "kt", "java", "py", "yml", "yaml", "ini") ||
      mimeType.lowercase(Locale.ROOT).startsWith("text/")
  }

  fun isInternalPdfViewable(extension: String, mimeType: String): Boolean {
    return extension.equals("pdf", ignoreCase = true) || mimeType.equals("application/pdf", ignoreCase = true)
  }

  fun isImageThumbnailCandidate(item: FileItem): Boolean {
    if (item.isDirectory) return false
    val lowerMime = item.mimeType.lowercase(Locale.ROOT)
    val ext = item.extension.lowercase(Locale.ROOT).ifBlank { extractExtension(item.name) }
    return item.category == FileCategory.IMAGES ||
      lowerMime.startsWith("image/") ||
      ext in imageExtensions
  }

  fun isVideoThumbnailCandidate(item: FileItem): Boolean {
    if (item.isDirectory) return false
    val lowerMime = item.mimeType.lowercase(Locale.ROOT)
    val ext = item.extension.lowercase(Locale.ROOT).ifBlank { extractExtension(item.name) }
    return item.category == FileCategory.VIDEOS ||
      lowerMime.startsWith("video/") ||
      ext in videoExtensions
  }
}

object FileSorter {
  fun sort(items: List<FileItem>, sortSpec: SortSpec, foldersFirst: Boolean = true): List<FileItem> {
    if (items.isEmpty()) return items
    val baseComparator = when (sortSpec.field) {
      SortField.NAME -> compareBy<FileItem> { it.name.lowercase(Locale.ROOT) }
      SortField.DATE_MODIFIED -> compareBy<FileItem> { it.dateModifiedMillis }.thenBy { it.name.lowercase(Locale.ROOT) }
      SortField.SIZE -> compareBy<FileItem> { it.sizeBytes }.thenBy { it.name.lowercase(Locale.ROOT) }
      SortField.TYPE -> compareBy<FileItem> { it.extension.ifEmpty { it.mimeType } }.thenBy { it.name.lowercase(Locale.ROOT) }
    }
    val directed = if (sortSpec.direction == SortDirection.DESCENDING) {
      baseComparator.reversed()
    } else {
      baseComparator
    }
    val finalComparator = if (foldersFirst) {
      compareByDescending<FileItem> { it.isDirectory }.then(directed)
    } else {
      directed
    }
    return items.sortedWith(finalComparator)
  }
}

object SearchFilterEngine {
  fun filter(
    items: List<FileItem>,
    query: String,
    categoryFilter: FileCategory? = null,
    scope: SearchScope = SearchScope.ALL_FILES,
    showHidden: Boolean = false,
  ): List<FileItem> {
    val q = query.trim().lowercase(Locale.ROOT)
    return items.filter { item ->
      if (!showHidden && (item.isHidden || item.name.startsWith("."))) return@filter false
      if (categoryFilter != null && item.category != categoryFilter) return@filter false
      when (scope) {
        SearchScope.ALL_FILES -> Unit
        SearchScope.MEDIA_ONLY -> if (item.category !in setOf(FileCategory.IMAGES, FileCategory.VIDEOS, FileCategory.AUDIO)) return@filter false
        SearchScope.DOCUMENTS_ONLY -> if (item.category !in setOf(FileCategory.DOCUMENTS, FileCategory.DOWNLOADS) && !FileCategorizer.isDownloadPath(item.relativePath)) return@filter false
      }
      if (q.isEmpty()) return@filter true
      item.name.lowercase(Locale.ROOT).contains(q) ||
        item.relativePath.lowercase(Locale.ROOT).contains(q) ||
        item.extension.lowercase(Locale.ROOT).contains(q) ||
        item.mimeType.lowercase(Locale.ROOT).contains(q) ||
        item.category.label.lowercase(Locale.ROOT).contains(q) ||
        (item.artist?.lowercase(Locale.ROOT)?.contains(q) == true) ||
        (item.album?.lowercase(Locale.ROOT)?.contains(q) == true) ||
        item.bucketName.lowercase(Locale.ROOT).contains(q)
    }
  }
}

object DuplicateGrouper {
  /**
   * Groups candidate files strictly by exact byte size first, and then groups only files
   * that share an identical verified SHA-256 hash. Never treats equal filenames as duplicates.
   */
  suspend fun findDuplicates(
    files: List<FileItem>,
    computeSha256: suspend (FileItem) -> String?,
  ): List<DuplicateGroup> {
    val nonEmptyFiles = files.filter { !it.isDirectory && it.sizeBytes > 0L }
    val sizeBuckets = nonEmptyFiles.groupBy { it.sizeBytes }.filterValues { it.size > 1 }
    if (sizeBuckets.isEmpty()) return emptyList()

    val result = mutableListOf<DuplicateGroup>()
    for ((size, candidates) in sizeBuckets) {
      val byHash = mutableMapOf<String, MutableList<FileItem>>()
      for (file in candidates) {
        val hash = file.contentHash ?: computeSha256(file) ?: continue
        byHash.getOrPut(hash) { mutableListOf() }.add(file.copy(contentHash = hash))
      }
      byHash.forEach { (hash, matched) ->
        if (matched.size > 1) {
          result.add(DuplicateGroup(sha256 = hash, sizeBytes = size, files = matched))
        }
      }
    }
    return result.sortedByDescending { it.wastedBytes }
  }
}

object FormatUtils {
  fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups == 0) {
      "$bytes B"
    } else {
      String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }
  }

  fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
  }

  fun formatDate(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
  }

  fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(millis))
  }

  fun generateNonConflictingName(desiredName: String, existingNames: Set<String>): String {
    if (desiredName !in existingNames) return desiredName
    val dot = desiredName.lastIndexOf('.')
    val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
    val ext = if (dot > 0) desiredName.substring(dot) else ""
    var counter = 1
    while (true) {
      val candidate = "$base ($counter)$ext"
      if (candidate !in existingNames) return candidate
      counter++
    }
  }
}
