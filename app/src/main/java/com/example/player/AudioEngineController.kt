package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.preferences.SettingsDataStore
import com.example.database.AudioLibraryDao
import com.example.database.AudioQueueEntity
import com.example.database.AudioRecentEntity
import com.example.domain.AudioTrack
import com.example.domain.RepeatModeState
import com.example.performance.PlayerStartupMetrics
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class AudioPlaybackUiState(
  val currentTrack: AudioTrack? = null,
  val queue: List<AudioTrack> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatModeState = RepeatModeState.OFF,
  val speed: Float = 1.0f,
  val pitch: Float = 1.0f,
  val sleepTimerRemainingSec: Int = 0,
  val errorMessage: String? = null,
)

@OptIn(UnstableApi::class)
class AudioEngineController(
  private val context: Context,
  private val audioLibraryDao: AudioLibraryDao,
  private val settingsDataStore: SettingsDataStore,
  private val startupMetrics: PlayerStartupMetrics,
  mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
  private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)

  private val _uiState = MutableStateFlow(AudioPlaybackUiState())
  val uiState: StateFlow<AudioPlaybackUiState> = _uiState.asStateFlow()

  private var mediaController: MediaController? = null
  private var tickerJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var crossfadeJob: Job? = null

  private suspend fun ensureConnected(): MediaController {
    mediaController?.let { if (it.isConnected) return it }
    val start = SystemClock.elapsedRealtime()
    val token = SessionToken(context, ComponentName(context, AudioPlaybackService::class.java))
    val controller = MediaController.Builder(context, token).buildAsync().await()
    startupMetrics.recordAudioInit(SystemClock.elapsedRealtime() - start)
    mediaController = controller
    attachListener(controller)
    startTicker()

    // Apply saved speed/pitch & gapless settings
    val settings = settingsDataStore.settingsFlow.first()
    controller.playbackParameters = PlaybackParameters(settings.audioSpeed, settings.audioPitch)
    _uiState.update { it.copy(speed = settings.audioSpeed, pitch = settings.audioPitch) }
    return controller
  }

  fun warmRestoreQueueIfNeeded() {
    scope.launch {
      val settings = settingsDataStore.settingsFlow.first()
      if (!settings.audioResumeOnLaunch) return@launch
      val queue = withContext(ioDispatcher) { audioLibraryDao.getQueueSnapshot() }
      if (queue.isEmpty()) return@launch
      val tracks = queue.map {
        AudioTrack(
          uriString = it.uriString,
          title = it.title,
          artist = it.artist,
          album = it.album,
          durationMs = it.durationMs,
          albumId = it.albumId,
        )
      }
      val startIdx = tracks.indexOfFirst { it.uriString == settings.audioLastUri }.coerceAtLeast(0)
      _uiState.update {
        it.copy(
          queue = tracks,
          currentIndex = startIdx,
          currentTrack = tracks.getOrNull(startIdx),
          positionMs = settings.audioLastPositionMs,
          durationMs = tracks.getOrNull(startIdx)?.durationMs ?: 0L,
          speed = settings.audioSpeed,
          pitch = settings.audioPitch,
        )
      }
    }
  }

  fun playQueue(tracks: List<AudioTrack>, startIndex: Int = 0) {
    if (tracks.isEmpty()) return
    val clampedIndex = startIndex.coerceIn(0, tracks.lastIndex)
    scope.launch {
      val controller = ensureConnected()
      val settings = settingsDataStore.settingsFlow.first()
      val mediaItems = tracks.map { it.toMediaItem() }
      controller.setMediaItems(mediaItems, clampedIndex, 0L)
      controller.playbackParameters = PlaybackParameters(settings.audioSpeed, settings.audioPitch)
      controller.prepare()
      controller.play()

      _uiState.update {
        it.copy(
          queue = tracks,
          currentIndex = clampedIndex,
          currentTrack = tracks[clampedIndex],
          errorMessage = null,
        )
      }
      persistQueue(tracks)
      recordRecent(tracks[clampedIndex])
    }
  }

  fun addToQueue(track: AudioTrack) {
    scope.launch {
      val currentQueue = _uiState.value.queue
      if (currentQueue.isEmpty()) {
        playQueue(listOf(track), 0)
        return@launch
      }
      val controller = ensureConnected()
      controller.addMediaItem(track.toMediaItem())
      val updated = currentQueue + track
      _uiState.update { it.copy(queue = updated) }
      persistQueue(updated)
    }
  }

  fun playNext(track: AudioTrack) {
    scope.launch {
      val currentQueue = _uiState.value.queue
      if (currentQueue.isEmpty()) {
        playQueue(listOf(track), 0)
        return@launch
      }
      val controller = ensureConnected()
      val insertAt = (_uiState.value.currentIndex + 1).coerceIn(0, currentQueue.size)
      controller.addMediaItem(insertAt, track.toMediaItem())
      val mutable = currentQueue.toMutableList()
      mutable.add(insertAt, track)
      _uiState.update { it.copy(queue = mutable) }
      persistQueue(mutable)
    }
  }

  fun removeFromQueue(index: Int) {
    scope.launch {
      val currentQueue = _uiState.value.queue
      if (index !in currentQueue.indices) return@launch
      mediaController?.removeMediaItem(index)
      val mutable = currentQueue.toMutableList().apply { removeAt(index) }
      val nextIdx = mediaController?.currentMediaItemIndex ?: 0
      _uiState.update {
        it.copy(
          queue = mutable,
          currentIndex = if (mutable.isEmpty()) -1 else nextIdx.coerceIn(0, mutable.lastIndex),
          currentTrack = mutable.getOrNull(nextIdx),
        )
      }
      persistQueue(mutable)
    }
  }

  fun moveQueueItem(fromIndex: Int, toIndex: Int) {
    scope.launch {
      val currentQueue = _uiState.value.queue
      if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return@launch
      mediaController?.moveMediaItem(fromIndex, toIndex)
      val mutable = currentQueue.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      val activeIdx = mediaController?.currentMediaItemIndex ?: _uiState.value.currentIndex
      _uiState.update {
        it.copy(
          queue = mutable,
          currentIndex = activeIdx.coerceIn(0, mutable.lastIndex),
          currentTrack = mutable.getOrNull(activeIdx),
        )
      }
      persistQueue(mutable)
    }
  }

  fun skipToQueueIndex(index: Int) {
    scope.launch {
      val tracks = _uiState.value.queue
      if (index !in tracks.indices) return@launch
      val controller = ensureConnected()
      if (controller.mediaItemCount == 0) {
        playQueue(tracks, index)
      } else {
        controller.seekToDefaultPosition(index)
        controller.play()
      }
    }
  }

  fun togglePlayPause() {
    scope.launch {
      val tracks = _uiState.value.queue
      val controller = ensureConnected()
      if (controller.mediaItemCount == 0 && tracks.isNotEmpty()) {
        playQueue(tracks, _uiState.value.currentIndex.coerceAtLeast(0))
        return@launch
      }
      if (controller.isPlaying) controller.pause() else controller.play()
    }
  }

  fun seekTo(positionMs: Long) {
    mediaController?.seekTo(positionMs.coerceAtLeast(0L))
    _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
  }

  fun next() {
    scope.launch {
      val controller = ensureConnected()
      if (controller.hasNextMediaItem()) {
        triggerOptionalCrossfade(controller)
        controller.seekToNextMediaItem()
      }
    }
  }

  fun previous() {
    scope.launch {
      val controller = ensureConnected()
      if (controller.currentPosition > 3000L) {
        controller.seekTo(0L)
      } else if (controller.hasPreviousMediaItem()) {
        controller.seekToPreviousMediaItem()
      }
    }
  }

  fun toggleShuffle() {
    scope.launch {
      val controller = ensureConnected()
      val nextShuffle = !controller.shuffleModeEnabled
      controller.shuffleModeEnabled = nextShuffle
      _uiState.update { it.copy(shuffleEnabled = nextShuffle) }
    }
  }

  fun cycleRepeatMode() {
    scope.launch {
      val controller = ensureConnected()
      val nextMode = when (_uiState.value.repeatMode) {
        RepeatModeState.OFF -> RepeatModeState.ALL
        RepeatModeState.ALL -> RepeatModeState.ONE
        RepeatModeState.ONE -> RepeatModeState.OFF
      }
      controller.repeatMode = when (nextMode) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
      }
      _uiState.update { it.copy(repeatMode = nextMode) }
    }
  }

  fun setSpeedAndPitch(speed: Float, pitch: Float) {
    val cleanSpeed = speed.coerceIn(0.5f, 2.5f)
    val cleanPitch = pitch.coerceIn(0.5f, 2.0f)
    mediaController?.playbackParameters = PlaybackParameters(cleanSpeed, cleanPitch)
    _uiState.update { it.copy(speed = cleanSpeed, pitch = cleanPitch) }
    scope.launch {
      settingsDataStore.update { it.copy(audioSpeed = cleanSpeed, audioPitch = cleanPitch) }
    }
  }

  fun setSleepTimer(minutes: Int) {
    sleepTimerJob?.cancel()
    if (minutes <= 0) {
      _uiState.update { it.copy(sleepTimerRemainingSec = 0) }
      return
    }
    sleepTimerJob = scope.launch {
      var remaining = minutes * 60
      while (remaining > 0 && isActive) {
        _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
        delay(1000L)
        remaining--
      }
      _uiState.update { it.copy(sleepTimerRemainingSec = 0) }
      mediaController?.pause()
    }
  }

  private fun triggerOptionalCrossfade(controller: MediaController) {
    crossfadeJob?.cancel()
    crossfadeJob = scope.launch {
      val fadeMs = settingsDataStore.settingsFlow.first().audioCrossfadeMs
      if (fadeMs <= 0) {
        controller.volume = 1f
        return@launch
      }
      val steps = 8
      val stepDelay = (fadeMs / steps).toLong().coerceAtLeast(25L)
      controller.volume = 0.25f
      for (i in 1..steps) {
        delay(stepDelay)
        controller.volume = (0.25f + 0.75f * (i.toFloat() / steps)).coerceIn(0f, 1f)
      }
    }
  }

  private fun attachListener(controller: MediaController) {
    controller.addListener(object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        _uiState.update { it.copy(isPlaying = isPlaying) }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val idx = controller.currentMediaItemIndex
        val track = _uiState.value.queue.getOrNull(idx)
        _uiState.update {
          it.copy(
            currentIndex = idx,
            currentTrack = track,
            durationMs = controller.duration.coerceAtLeast(track?.durationMs ?: 0L),
            positionMs = 0L,
          )
        }
        if (track != null) {
          scope.launch { recordRecent(track) }
        }
      }

      override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
        _uiState.update { it.copy(errorMessage = error.localizedMessage ?: "Audio playback error") }
      }
    })
  }

  private fun startTicker() {
    if (tickerJob?.isActive == true) return
    tickerJob = scope.launch {
      var persistCounter = 0
      while (isActive) {
        val controller = mediaController
        if (controller != null && controller.isConnected) {
          val pos = controller.currentPosition.coerceAtLeast(0L)
          val dur = controller.duration.takeIf { it > 0L } ?: _uiState.value.currentTrack?.durationMs ?: 0L
          _uiState.update { it.copy(positionMs = pos, durationMs = dur, isPlaying = controller.isPlaying) }

          persistCounter++
          if (persistCounter >= 5 && controller.isPlaying) {
            persistCounter = 0
            val uri = _uiState.value.currentTrack?.uriString
            if (uri != null) {
              settingsDataStore.update { it.copy(audioLastUri = uri, audioLastPositionMs = pos) }
            }
          }
        }
        delay(500L)
      }
    }
  }

  private fun persistQueue(tracks: List<AudioTrack>) {
    scope.launch(ioDispatcher) {
      val entities = tracks.mapIndexed { idx, t ->
        AudioQueueEntity(
          positionIndex = idx,
          uriString = t.uriString,
          title = t.title,
          artist = t.artist,
          album = t.album,
          durationMs = t.durationMs,
          albumId = t.albumId,
        )
      }
      audioLibraryDao.replaceQueue(entities)
    }
  }

  private fun recordRecent(track: AudioTrack) {
    scope.launch(ioDispatcher) {
      audioLibraryDao.recordRecent(
        AudioRecentEntity(
          uriString = track.uriString,
          title = track.title,
          artist = track.artist,
          album = track.album,
          durationMs = track.durationMs,
          albumId = track.albumId,
          playedAt = System.currentTimeMillis(),
        ),
      )
      settingsDataStore.update { it.copy(audioLastUri = track.uriString) }
    }
  }

  private fun AudioTrack.toMediaItem(): MediaItem {
    val artworkUri = if (albumId > 0L) {
      Uri.parse("content://media/external/audio/albumart/$albumId")
    } else null
    return MediaItem.Builder()
      .setMediaId(uriString)
      .setUri(uriString)
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(title)
          .setArtist(artist)
          .setAlbumTitle(album)
          .setArtworkUri(artworkUri)
          .build(),
      )
      .build()
  }
}
