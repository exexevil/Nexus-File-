package com.example.storage

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.database.IndexedFileDao
import com.example.domain.CleanCategoryType
import com.example.domain.CleanRecommendation
import com.example.domain.DuplicateGrouper
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.performance.StorageScanMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class CleanAnalyzer(
  private val context: Context,
  private val indexedFileDao: IndexedFileDao,
  private val scanMetrics: StorageScanMetrics,
) {

  suspend fun analyze(
    files: List<FileItem>,
    scanDuplicates: Boolean,
    largeFileThresholdMb: Int,
  ): List<CleanRecommendation> = withContext(Dispatchers.IO) {
    val startMs = SystemClock.elapsedRealtime()
    val recommendations = mutableListOf<CleanRecommendation>()

    // 1. App-owned temporary & shared cache files (honest: only our own app's cache, never other apps')
    val cacheItems = collectAppCacheFiles()
    if (cacheItems.isNotEmpty()) {
      recommendations.add(
        CleanRecommendation(
          type = CleanCategoryType.APP_TEMP_CACHE,
          title = "App Temporary Cache",
          subtitle = "${cacheItems.size} temporary files inside Aether Files cache",
          files = cacheItems,
          totalReclaimableBytes = cacheItems.sumOf { it.sizeBytes },
        ),
      )
    }

    // 2. Real SHA-256 verified duplicates
    if (scanDuplicates) {
      val duplicateGroups = DuplicateGrouper.findDuplicates(files) { item ->
        val computed = computeSha256(item)
        if (computed != null) {
          indexedFileDao.updateHash(item.uriString, computed)
        }
        computed
      }
      if (duplicateGroups.isNotEmpty()) {
        val duplicateFiles = duplicateGroups.flatMap { group -> group.files.drop(1) }
        recommendations.add(
          CleanRecommendation(
            type = CleanCategoryType.DUPLICATES,
            title = "Verified Duplicate Files",
            subtitle = "${duplicateGroups.size} SHA-256 verified groups",
            files = duplicateFiles,
            duplicateGroups = duplicateGroups,
            totalReclaimableBytes = duplicateGroups.sumOf { it.wastedBytes },
          ),
        )
      }
    }

    // 3. Large files
    val thresholdBytes = largeFileThresholdMb.coerceAtLeast(10) * 1024L * 1024L
    val largeFiles = files.filter { !it.isDirectory && it.sizeBytes >= thresholdBytes }
      .sortedByDescending { it.sizeBytes }
    if (largeFiles.isNotEmpty()) {
      recommendations.add(
        CleanRecommendation(
          type = CleanCategoryType.LARGE_FILES,
          title = "Large Files (≥ ${largeFileThresholdMb} MB)",
          subtitle = "${largeFiles.size} large items occupying storage",
          files = largeFiles,
          totalReclaimableBytes = largeFiles.sumOf { it.sizeBytes },
        ),
      )
    }

    // 4. Old Downloads (> 30 days)
    val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
    val oldDownloads = files.filter {
      !it.isDirectory &&
        FileCategorizer.isDownloadPath(it.relativePath) &&
        it.dateModifiedMillis in 1 until thirtyDaysAgo
    }.sortedByDescending { it.sizeBytes }
    if (oldDownloads.isNotEmpty()) {
      recommendations.add(
        CleanRecommendation(
          type = CleanCategoryType.OLD_DOWNLOADS,
          title = "Old Downloads (30+ days)",
          subtitle = "${oldDownloads.size} downloaded files older than 30 days",
          files = oldDownloads,
          totalReclaimableBytes = oldDownloads.sumOf { it.sizeBytes },
        ),
      )
    }

    // 5. Screenshots
    val screenshots = files.filter {
      it.category == FileCategory.IMAGES && FileCategorizer.isScreenshot(it.name, it.relativePath)
    }.sortedByDescending { it.dateModifiedMillis }
    if (screenshots.isNotEmpty()) {
      recommendations.add(
        CleanRecommendation(
          type = CleanCategoryType.SCREENSHOTS,
          title = "Screenshots",
          subtitle = "${screenshots.size} screenshot images",
          files = screenshots,
          totalReclaimableBytes = screenshots.sumOf { it.sizeBytes },
        ),
      )
    }

    scanMetrics.markDuplicateAnalysisCompleted(SystemClock.elapsedRealtime() - startMs)
    recommendations
  }

  private fun collectAppCacheFiles(): List<FileItem> {
    val result = mutableListOf<FileItem>()
    val dirs = listOfNotNull(context.cacheDir, context.externalCacheDir)
    for (dir in dirs) {
      dir.walkTopDown()
        .filter { it.isFile && !it.name.startsWith("journal") }
        .forEach { file ->
          result.add(
            FileItem(
              uriString = Uri.fromFile(file).toString(),
              name = file.name,
              extension = FileCategorizer.extractExtension(file.name),
              mimeType = "application/octet-stream",
              category = FileCategory.OTHER,
              sizeBytes = file.length(),
              dateModifiedMillis = file.lastModified(),
              relativePath = "AetherCache",
              isMediaStoreItem = false,
            ),
          )
        }
    }
    return result
  }

  private fun computeSha256(item: FileItem): String? {
    return runCatching {
      val uri = Uri.parse(item.uriString)
      val digest = MessageDigest.getInstance("SHA-256")
      val buf = ByteArray(64 * 1024)
      val stream = if (uri.scheme == "file") {
        FileInputStream(File(uri.path ?: return null))
      } else {
        context.contentResolver.openInputStream(uri) ?: return null
      }
      stream.use { input ->
        while (true) {
          val read = input.read(buf)
          if (read <= 0) break
          digest.update(buf, 0, read)
        }
      }
      digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
  }
}
