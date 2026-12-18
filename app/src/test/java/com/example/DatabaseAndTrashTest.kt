package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.SettingsDataStore
import com.example.database.AetherDatabase
import com.example.database.AudioFavoriteEntity
import com.example.database.AudioQueueEntity
import com.example.database.IndexedFileEntity
import com.example.database.SafeFolderEntryEntity
import com.example.database.SearchHistoryEntity
import com.example.database.StarredFileEntity
import com.example.database.VideoPlaybackEntity
import com.example.domain.AudioPlayerTheme
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.GlobalThemeStyle
import com.example.storage.RestoreResult
import com.example.storage.TrashManager
import com.example.storage.TrashMoveResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseAndTrashTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private lateinit var context: Context
  private lateinit var db: AetherDatabase

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java)
      .allowMainThreadQueries()
      .build()
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun roomDaos_persistSearchCollectionsVideoAudioAndExcludeSafeFolderFromSearch() = runTest {
    val fileEntity = IndexedFileEntity(
      uriString = "content://media/external/file/42",
      name = "quarterly_budget.pdf",
      extension = "pdf",
      mimeType = "application/pdf",
      category = FileCategory.DOCUMENTS.name,
      sizeBytes = 2048L,
      dateModifiedMillis = 123456L,
      relativePath = "Documents",
      bucketName = "Documents",
      isDirectory = false,
      isHidden = false,
      durationMs = 0L,
      width = 0,
      height = 0,
      artist = null,
      album = null,
      albumId = 0L,
      isMediaStoreItem = true,
      providerAuthority = null,
      contentHash = null,
      lastIndexedAt = 123456L,
    )
    db.indexedFileDao().upsertAll(listOf(fileEntity))

    // Store confidential Safe Folder metadata separately; global search must never return it.
    db.safeFolderDao().insert(
      SafeFolderEntryEntity(
        entryId = "vault-1",
        encryptedFileName = "vault-1.vault",
        encryptedThumbName = null,
        originalName = "private_passport_scan.pdf",
        originalMimeType = "application/pdf",
        originalSizeBytes = 4096L,
        originalRelativePath = "Documents",
        nonceBase64 = "AAAA",
        thumbNonceBase64 = null,
        originalSha256 = "abcd",
        importedAt = 999L,
      ),
    )

    val foundPdf = db.indexedFileDao().searchIndexedFiles("budget")
    assertEquals(1, foundPdf.size)
    val secretLeakCheck = db.indexedFileDao().searchIndexedFiles("passport")
    assertTrue("Safe Folder items must not appear in global search", secretLeakCheck.isEmpty())

    // Search history, Starred, Video Continue Watching, Audio Queue
    db.searchHistoryDao().upsert(SearchHistoryEntity("quarterly", 500L))
    assertEquals(listOf("quarterly"), db.searchHistoryDao().observeHistory().first().map { it.query })

    db.collectionsDao().star(
      StarredFileEntity(fileEntity.uriString, fileEntity.name, fileEntity.category, fileEntity.mimeType, fileEntity.sizeBytes, "Documents", 700L),
    )
    assertTrue(db.collectionsDao().observeIsStarred(fileEntity.uriString).first())

    db.videoPlaybackDao().upsert(
      VideoPlaybackEntity("content://media/video/7", "Demo.mp4", positionMs = 15_000L, durationMs = 60_000L, lastWatchedAt = 800L, isCompleted = false, isFavorite = true),
    )
    assertEquals(1, db.videoPlaybackDao().observeContinueWatching().first().size)
    assertEquals(1, db.videoPlaybackDao().observeFavorites().first().size)

    db.audioLibraryDao().replaceQueue(
      listOf(AudioQueueEntity(0, "content://media/audio/1", "Sunrise", "Artist", "Album", 180_000L, 12L)),
    )
    db.audioLibraryDao().addFavorite(
      AudioFavoriteEntity("content://media/audio/1", "Sunrise", "Artist", "Album", 180_000L, 12L, 900L),
    )
    assertEquals(1, db.audioLibraryDao().getQueueSnapshot().size)
    assertEquals(1, db.audioLibraryDao().observeFavorites().first().size)
  }

  @Test
  fun trashManager_preservesCopyMovesAndRestoresWithoutOverwrite() = runTest {
    val dir = tempFolder.newFolder("user_docs")
    val srcFile = File(dir, "draft.txt").apply { writeText("Important text preserved in trash") }
    val item = FileItem(
      uriString = Uri.fromFile(srcFile).toString(),
      name = srcFile.name,
      extension = "txt",
      mimeType = "text/plain",
      category = FileCategory.DOCUMENTS,
      sizeBytes = srcFile.length(),
      dateModifiedMillis = srcFile.lastModified(),
      relativePath = "user_docs",
      isMediaStoreItem = false,
    )

    val trashManager = TrashManager(context, db.trashDao())
    val moveResult = trashManager.moveToTrash(item, retentionDays = 30)
    assertTrue(moveResult is TrashMoveResult.MovedToAppTrash)
    assertFalse("Original should be removed after verified preservation", srcFile.exists())

    val entry = (moveResult as TrashMoveResult.MovedToAppTrash).entry
    assertTrue(File(entry.trashFilePath!!).exists())

    // Create a colliding file before restore to verify non-destructive conflict resolution
    File(dir, "draft.txt").writeText("New colliding file")
    val restoreResult = trashManager.restoreEntry(entry)
    assertTrue(restoreResult is RestoreResult.Restored)

    val restoredUri = Uri.parse((restoreResult as RestoreResult.Restored).restoredUri)
    val restoredFile = File(restoredUri.path!!)
    assertEquals("draft (1).txt", restoredFile.name)
    assertEquals("Important text preserved in trash", restoredFile.readText())
    assertEquals("New colliding file", File(dir, "draft.txt").readText())
    assertTrue(db.trashDao().getTrashSnapshot().isEmpty())
  }

  @Test
  fun settingsDataStore_persistsIndependentGlobalAndAudioThemesAndPerformanceMode() = runTest {
    val ds = SettingsDataStore(context)
    ds.update {
      it.copy(
        globalThemeStyle = GlobalThemeStyle.AMOLED,
        audioPlayerTheme = AudioPlayerTheme.NEON_GLASS,
        performanceMode = true,
        audioSpeed = 1.25f,
        audioPitch = 0.9f,
      )
    }

    val saved = ds.settingsFlow.first()
    assertEquals(GlobalThemeStyle.AMOLED, saved.globalThemeStyle)
    assertEquals(AudioPlayerTheme.NEON_GLASS, saved.audioPlayerTheme)
    assertTrue(saved.performanceMode)
    assertEquals(1.25f, saved.audioSpeed, 0.001f)
    assertEquals(0.9f, saved.audioPitch, 0.001f)
  }
}
