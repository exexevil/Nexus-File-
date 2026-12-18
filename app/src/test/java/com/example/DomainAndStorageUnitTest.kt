package com.example

import com.example.domain.DuplicateGrouper
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.FileSorter
import com.example.domain.FormatUtils
import com.example.domain.SearchFilterEngine
import com.example.domain.SearchScope
import com.example.domain.SortDirection
import com.example.domain.SortField
import com.example.domain.SortSpec
import com.example.performance.FrameMetricsReporter
import com.example.performance.NavigationMetrics
import com.example.performance.PerformanceModeController
import com.example.performance.ThumbnailMetrics
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class DomainAndStorageUnitTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun categorizer_classifiesMediaDocumentsAndFoldersCorrectly() {
    assertEquals(FileCategory.FOLDERS, FileCategorizer.categorize("DCIM", "", "", isDirectory = true))
    assertEquals(FileCategory.IMAGES, FileCategorizer.categorize("photo.heic", "image/heic", "DCIM"))
    assertEquals(FileCategory.VIDEOS, FileCategorizer.categorize("clip.mkv", "video/x-matroska", "Movies"))
    assertEquals(FileCategory.AUDIO, FileCategorizer.categorize("track.flac", "audio/flac", "Music"))
    assertEquals(FileCategory.DOCUMENTS, FileCategorizer.categorize("report.pdf", "application/pdf", "Documents"))
    assertEquals(FileCategory.DOWNLOADS, FileCategorizer.categorize("archive.bin", "application/octet-stream", "Download/items"))
    assertTrue(FileCategorizer.isInternalPdfViewable("pdf", "application/pdf"))
    assertTrue(FileCategorizer.isInternalTextViewable("md", "text/markdown"))
  }

  @Test
  fun sorter_respectsFoldersFirstAndDirection() {
    val items = listOf(
      file("b.txt", size = 300, isDir = false, modified = 100),
      file("dirA", size = 0, isDir = true, modified = 50),
      file("a.txt", size = 900, isDir = false, modified = 200),
    )

    val byNameAsc = FileSorter.sort(items, SortSpec(SortField.NAME, SortDirection.ASCENDING), foldersFirst = true)
    assertEquals(listOf("dirA", "a.txt", "b.txt"), byNameAsc.map { it.name })

    val bySizeDesc = FileSorter.sort(items, SortSpec(SortField.SIZE, SortDirection.DESCENDING), foldersFirst = false)
    assertEquals(listOf("a.txt", "b.txt", "dirA"), bySizeDesc.map { it.name })
  }

  @Test
  fun searchEngine_filtersByQueryScopeAndHiddenSetting() {
    val items = listOf(
      file(".secret.txt", category = FileCategory.DOCUMENTS, isHidden = true),
      file("vacation.jpg", category = FileCategory.IMAGES, relPath = "DCIM/Camera"),
      file("notes.txt", category = FileCategory.DOCUMENTS, relPath = "Documents/Work"),
    )

    assertEquals(0, SearchFilterEngine.filter(items, "secret", showHidden = false).size)
    assertEquals(1, SearchFilterEngine.filter(items, "secret", showHidden = true).size)
    assertEquals(
      listOf("vacation.jpg"),
      SearchFilterEngine.filter(items, "", scope = SearchScope.MEDIA_ONLY).map { it.name },
    )
    assertEquals(
      listOf("notes.txt"),
      SearchFilterEngine.filter(items, "work", scope = SearchScope.DOCUMENTS_ONLY).map { it.name },
    )
  }

  @Test
  fun duplicateGrouper_requiresMatchingSha256NeverFilename() = runTest {
    val contentSame = "identical_payload_".repeat(200).toByteArray()
    val contentDiff = "different_payload_".repeat(200).toByteArray()
    assertEquals(contentSame.size, contentDiff.size)

    val f1 = tempFolder.newFile("copy_one.bin").apply { writeBytes(contentSame) }
    val f2 = tempFolder.newFile("completely_different_name.bin").apply { writeBytes(contentSame) }
    val f3 = tempFolder.newFile("copy_one_diff.bin").apply { writeBytes(contentDiff) }
    val zero = tempFolder.newFile("empty.bin")

    val items = listOf(f1, f2, f3, zero).map { f ->
      FileItem(
        uriString = f.toURI().toString(),
        name = f.name,
        extension = "bin",
        mimeType = "application/octet-stream",
        category = FileCategory.OTHER,
        sizeBytes = f.length(),
        dateModifiedMillis = f.lastModified(),
        relativePath = "Temp",
      )
    }

    val groups = DuplicateGrouper.findDuplicates(items) { item ->
      val path = File(java.net.URI(item.uriString))
      val digest = MessageDigest.getInstance("SHA-256").digest(path.readBytes())
      digest.joinToString("") { "%02x".format(it) }
    }

    assertEquals(1, groups.size)
    assertEquals(setOf("copy_one.bin", "completely_different_name.bin"), groups.first().files.map { it.name }.toSet())
    assertEquals(contentSame.size.toLong(), groups.first().wastedBytes)
  }

  @Test
  fun formatUtils_generatesNonConflictingNamesAndFormats() {
    assertEquals("0 B", FormatUtils.formatBytes(0))
    assertEquals("1.5 KB", FormatUtils.formatBytes(1536))
    assertEquals("1:05", FormatUtils.formatDuration(65_000))
    assertEquals("1:01:01", FormatUtils.formatDuration(3_661_000))

    val existing = setOf("photo.jpg", "photo (1).jpg")
    assertEquals("photo (2).jpg", FormatUtils.generateNonConflictingName("photo.jpg", existing))
    assertEquals("fresh.jpg", FormatUtils.generateNonConflictingName("fresh.jpg", existing))
  }

  @Test
  fun performanceTelemetry_tracksJankAndAutoDegradesSafely() {
    val frames = FrameMetricsReporter()
    val controller = PerformanceModeController()

    repeat(100) { frames.recordFrameForTest(8_000_000L, isJank = false) }
    repeat(30) { frames.recordFrameForTest(28_000_000L, isJank = true, states = listOf("Screen=Home")) }

    val summary = frames.summary.value
    assertEquals(130L, summary.totalFrames)
    assertEquals(30L, summary.jankyFrames)
    assertTrue(summary.jankPercentage > 20.0)

    controller.reportJankRate(summary.jankPercentage, summary.totalFrames)
    val budget = controller.budget.value
    assertTrue(budget.autoDegradedUnderJank)
    assertFalse(budget.enableBlur)
    assertEquals(8, budget.visualizerTargetFps)

    var fakeClockMs = 1_000L
    val nav = NavigationMetrics(nowMs = { fakeClockMs })
    nav.startNavigation("CleanRoute")
    fakeClockMs += 24L
    nav.completeNavigation("CleanRoute")
    assertEquals(1, nav.recentTransitions.value.size)
    assertEquals(24L, nav.recentTransitions.value.first().durationMs)

    val thumbs = ThumbnailMetrics()
    thumbs.recordLoad(durationMs = 12L, fromMemoryOrDiskCache = true)
    thumbs.recordLoad(durationMs = 40L, fromMemoryOrDiskCache = false)
    thumbs.recordFailure()
    assertEquals(2L, thumbs.snapshot.value.totalLoads)
    assertEquals(1L, thumbs.snapshot.value.cacheHits)
    assertEquals(1L, thumbs.snapshot.value.failedLoads)
  }

  @Test
  fun thumbnailCandidates_detectImagesAndVideosAcrossDownloadAndOtherCategories() {
    val downloadPng = file("receipt.png", category = FileCategory.DOWNLOADS, relPath = "Download")
      .copy(mimeType = "image/png")
    val safBmp = file("scan.bmp", category = FileCategory.OTHER, relPath = "Authorized")
      .copy(mimeType = "application/octet-stream")
    val webmClip = file("demo.webm", category = FileCategory.DOWNLOADS, relPath = "Download")
      .copy(mimeType = "application/octet-stream")
    val folder = file("Camera", isDir = true, category = FileCategory.FOLDERS)
    val pdf = file("manual.pdf", category = FileCategory.DOCUMENTS).copy(mimeType = "application/pdf")

    assertTrue(FileCategorizer.isImageThumbnailCandidate(downloadPng))
    assertTrue(FileCategorizer.isImageThumbnailCandidate(safBmp))
    assertTrue(FileCategorizer.isVideoThumbnailCandidate(webmClip))
    assertFalse(FileCategorizer.isImageThumbnailCandidate(folder))
    assertFalse(FileCategorizer.isVideoThumbnailCandidate(folder))
    assertFalse(FileCategorizer.isImageThumbnailCandidate(pdf))
    assertFalse(FileCategorizer.isVideoThumbnailCandidate(pdf))
  }

  private fun file(
    name: String,
    size: Long = 100L,
    isDir: Boolean = false,
    modified: Long = 1000L,
    category: FileCategory = FileCategory.DOCUMENTS,
    relPath: String = "Documents",
    isHidden: Boolean = false,
  ) = FileItem(
    uriString = "file:///storage/$relPath/$name",
    name = name,
    extension = name.substringAfterLast('.', ""),
    mimeType = "text/plain",
    category = if (isDir) FileCategory.FOLDERS else category,
    sizeBytes = size,
    dateModifiedMillis = modified,
    relativePath = relPath,
    isDirectory = isDir,
    isHidden = isHidden,
  )
}
