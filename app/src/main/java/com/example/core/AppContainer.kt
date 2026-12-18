package com.example.core

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.core.permissions.StoragePermissionManager
import com.example.data.preferences.SettingsDataStore
import com.example.database.AetherDatabase
import com.example.performance.PerformanceMonitor
import com.example.player.AmbientLightExtractor
import com.example.player.AudioEffectController
import com.example.player.AudioEngineController
import com.example.player.PcmVisualizerAudioProcessor
import com.example.player.VideoPlayerController
import com.example.security.BiometricAuthHelper
import com.example.security.SafeFolderCryptoManager
import com.example.storage.CleanAnalyzer
import com.example.storage.FileOperationManager
import com.example.storage.MediaIndexingWorker
import com.example.storage.MediaStoreScanner
import com.example.storage.SafStorageBrowser
import com.example.storage.TrashManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

@OptIn(UnstableApi::class)
class AppContainer(private val appContext: Context) {

  val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val performanceMonitor = PerformanceMonitor(appContext)
  val settingsDataStore = SettingsDataStore(appContext)
  val database = AetherDatabase.build(appContext)
  val permissionManager = StoragePermissionManager(appContext)

  val mediaStoreScanner = MediaStoreScanner(appContext, permissionManager)
  val safStorageBrowser = SafStorageBrowser(appContext)
  val fileOperationManager = FileOperationManager(appContext)
  val trashManager = TrashManager(appContext, database.trashDao())
  val cleanAnalyzer = CleanAnalyzer(appContext, database.indexedFileDao(), performanceMonitor.storageScan)

  val safeFolderCryptoManager = SafeFolderCryptoManager(appContext, database.safeFolderDao())
  val biometricAuthHelper = BiometricAuthHelper(appContext)

  val pcmVisualizerAudioProcessor = PcmVisualizerAudioProcessor()
  val audioEffectController = AudioEffectController()
  val audioEngineController = AudioEngineController(
    context = appContext,
    audioLibraryDao = database.audioLibraryDao(),
    settingsDataStore = settingsDataStore,
    startupMetrics = performanceMonitor.playerStartup,
  )

  val ambientLightExtractor = AmbientLightExtractor(appContext)
  val videoPlayerController = VideoPlayerController(
    context = appContext,
    videoPlaybackDao = database.videoPlaybackDao(),
    ambientLightExtractor = ambientLightExtractor,
    startupMetrics = performanceMonitor.playerStartup,
  )

  val imageLoader: ImageLoader by lazy {
    ImageLoader.Builder(appContext)
      .components {
        add(VideoFrameDecoder.Factory())
      }
      .memoryCache {
        MemoryCache.Builder(appContext)
          .maxSizePercent(0.20)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(appContext.cacheDir.resolve("coil_thumb_cache"))
          .maxSizeBytes(48L * 1024L * 1024L)
          .build()
      }
      .crossfade(false)
      .respectCacheHeaders(false)
      .eventListener(object : coil.EventListener {
        private val starts = ConcurrentHashMap<ImageRequest, Long>()
        override fun onStart(request: ImageRequest) {
          starts[request] = SystemClock.elapsedRealtime()
        }

        override fun onSuccess(request: ImageRequest, result: SuccessResult) {
          val start = starts.remove(request) ?: return
          val duration = SystemClock.elapsedRealtime() - start
          val fromCache = result.dataSource == coil.decode.DataSource.MEMORY_CACHE ||
            result.dataSource == coil.decode.DataSource.DISK
          performanceMonitor.thumbnails.recordLoad(duration, fromCache)
        }

        override fun onError(request: ImageRequest, result: ErrorResult) {
          starts.remove(request)
          performanceMonitor.thumbnails.recordFailure()
        }

        override fun onCancel(request: ImageRequest) {
          starts.remove(request)
        }
      })
      .build()
  }

  @OptIn(coil.annotation.ExperimentalCoilApi::class)
  suspend fun clearThumbnailCache() = withContext(Dispatchers.IO) {
    runCatching {
      imageLoader.memoryCache?.clear()
      imageLoader.diskCache?.clear()
    }
  }

  private var observerJob: Job? = null

  fun startUpInitialization() {
    audioEngineController.warmRestoreQueueIfNeeded()
    appScope.launch {
      val settings = settingsDataStore.settingsFlow.first()
      performanceMonitor.modeController.updateManualMode(settings.performanceMode)
      pcmVisualizerAudioProcessor.enabled = settings.audioVisualizerEnabled
      pcmVisualizerAudioProcessor.minUpdateIntervalMs = if (settings.performanceMode) 125L else 42L
    }
    registerMediaObserver()
  }

  private fun registerMediaObserver() {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean, uri: Uri?) {
        observerJob?.cancel()
        observerJob = appScope.launch {
          delay(1200L) // Debounce bursts of MediaStore writes
          MediaIndexingWorker.enqueueIfIdle(appContext)
        }
      }
    }
    runCatching {
      appContext.contentResolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
      appContext.contentResolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
      appContext.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
      appContext.contentResolver.registerContentObserver(MediaStore.Files.getContentUri("external"), true, observer)
    }
  }
}
