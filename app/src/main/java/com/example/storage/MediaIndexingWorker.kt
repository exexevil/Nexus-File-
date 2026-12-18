package com.example.storage

import android.content.Context
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import com.example.database.IndexedFileEntity
import kotlinx.coroutines.flow.first

class MediaIndexingWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? AetherApplication ?: return Result.failure()
    val container = app.container
    container.performanceMonitor.storageScan.markScanStarted()
    val startMs = SystemClock.elapsedRealtime()

    return try {
      val settings = container.settingsDataStore.settingsFlow.first()
      val scanned = container.mediaStoreScanner.scanAccessibleFiles(includeHidden = settings.showHiddenFiles)
      val entities = scanned.map { IndexedFileEntity.fromDomain(it) }
      container.database.indexedFileDao().replaceMediaStoreSnapshot(entities)

      // Reconcile starred & collection entries against missing MediaStore items when full access is active
      val permState = container.permissionManager.currentState()
      if (permState.hasAnyMediaAccess) {
        val activeSet = scanned.map { it.uriString }.toHashSet()
        val starred = container.database.collectionsDao().observeStarred().first()
        starred.filter { it.uriString.startsWith("content://media/") && it.uriString !in activeSet }
          .forEach { container.database.collectionsDao().deleteStarredByUri(it.uriString) }
      }

      val duration = SystemClock.elapsedRealtime() - startMs
      container.performanceMonitor.storageScan.markScanCompleted(duration, entities.size)
      Result.success()
    } catch (_: Exception) {
      container.performanceMonitor.storageScan.markScanCompleted(
        SystemClock.elapsedRealtime() - startMs,
        0,
      )
      Result.retry()
    }
  }

  companion object {
    private const val UNIQUE_WORK_NAME = "aether_media_incremental_index"

    fun enqueueIfIdle(context: Context) {
      val request = OneTimeWorkRequestBuilder<MediaIndexingWorker>().build()
      WorkManager.getInstance(context).enqueueUniqueWork(
        UNIQUE_WORK_NAME,
        ExistingWorkPolicy.KEEP,
        request,
      )
    }
  }
}
