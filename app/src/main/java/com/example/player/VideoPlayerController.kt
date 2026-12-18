package com.example.player

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.database.VideoPlaybackDao
import com.example.database.VideoPlaybackEntity
import com.example.domain.VideoAspectMode
import com.example.performance.PlayerStartupMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class MediaTrackOption(
  val groupIndex: Int,
  val trackIndex: Int,
  val label: String,
  val language: String?,
  val selected: Boolean,
)

@Immutable
data class VideoPlaybackUiState(
  val uriString: String = "",
  val title: String = "",
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val speed: Float = 1.0f,
  val aspectMode: VideoAspectMode = VideoAspectMode.FIT,
  val repeatEnabled: Boolean = false,
  val isFavorite: Boolean = false,
  val subtitleTracks: List<MediaTrackOption> = emptyList(),
  val audioTracks: List<MediaTrackOption> = emptyList(),
  val subtitlesEnabled: Boolean = true,
  val videoWidth: Int = 0,
  val videoHeight: Int = 0,
  val ambientColors: AmbientColors = AmbientColors(),
  val errorMessage: String? = null,
)

@OptIn(UnstableApi::class)
class VideoPlayerController(
  private val context: Context,
  private val videoPlaybackDao: VideoPlaybackDao,
  private val ambientLightExtractor: AmbientLightExtractor,
  private val startupMetrics: PlayerStartupMetrics,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val trackSelector = DefaultTrackSelector(context)

  private val _uiState = MutableStateFlow(VideoPlaybackUiState())
  val uiState: StateFlow<VideoPlaybackUiState> = _uiState.asStateFlow()

  private var exoPlayer: ExoPlayer? = null
  private var tickerJob: Job? = null
  private var playlistUris: List<Pair<String, String>> = emptyList()
  private var playlistIndex: Int = 0

  fun getOrCreatePlayer(): ExoPlayer {
    exoPlayer?.let { return it }
    val start = SystemClock.elapsedRealtime()
    val attrs = AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
      .build()
    val player = ExoPlayer.Builder(context)
      .setTrackSelector(trackSelector)
      .setAudioAttributes(attrs, true)
      .setHandleAudioBecomingNoisy(true)
      .build()

    player.addListener(object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        _uiState.update { it.copy(isPlaying = isPlaying) }
      }

      override fun onTracksChanged(tracks: Tracks) {
        extractTrackOptions(tracks)
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
          savePositionSnapshot(completed = true)
        }
      }

      override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
        _uiState.update { it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
      }

      override fun onPlayerError(error: PlaybackException) {
        _uiState.update {
          it.copy(
            errorMessage = "Playback failed (${error.errorCodeName}): ${error.localizedMessage ?: "Codec or file unavailable"}",
          )
        }
      }
    })

    startupMetrics.recordVideoInit(SystemClock.elapsedRealtime() - start)
    exoPlayer = player
    startTicker()
    return player
  }

  fun openVideo(
    uriString: String,
    title: String,
    playlist: List<Pair<String, String>> = listOf(uriString to title),
    defaultSpeed: Float = 1.0f,
    ambientEnabled: Boolean = true,
    performanceMode: Boolean = false,
  ) {
    playlistUris = playlist.ifEmpty { listOf(uriString to title) }
    playlistIndex = playlistUris.indexOfFirst { it.first == uriString }.coerceAtLeast(0)

    val player = getOrCreatePlayer()
    scope.launch {
      val saved = withContext(Dispatchers.IO) { videoPlaybackDao.getByUri(uriString) }
      val resumePos = if (saved != null && !saved.isCompleted && saved.positionMs > 1500L) saved.positionMs else 0L

      _uiState.update {
        it.copy(
          uriString = uriString,
          title = title,
          speed = defaultSpeed,
          isFavorite = saved?.isFavorite ?: false,
          errorMessage = null,
          positionMs = resumePos,
        )
      }

      player.setMediaItem(MediaItem.fromUri(uriString), resumePos)
      player.playbackParameters = PlaybackParameters(defaultSpeed, 1f)
      player.prepare()
      player.play()

      if (ambientEnabled && !performanceMode) {
        val colors = ambientLightExtractor.extractForVideo(uriString, performanceMode = false)
        _uiState.update { it.copy(ambientColors = colors) }
      }
    }
  }

  fun togglePlayPause() {
    val player = exoPlayer ?: return
    if (player.isPlaying) player.pause() else player.play()
  }

  fun seekTo(positionMs: Long) {
    val player = exoPlayer ?: return
    val clamped = positionMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
    player.seekTo(clamped)
    _uiState.update { it.copy(positionMs = clamped) }
  }

  fun seekBy(deltaMs: Long) {
    val player = exoPlayer ?: return
    seekTo(player.currentPosition + deltaMs)
  }

  fun setSpeed(speed: Float) {
    val clean = speed.coerceIn(0.25f, 3.0f)
    exoPlayer?.playbackParameters = PlaybackParameters(clean, 1f)
    _uiState.update { it.copy(speed = clean) }
  }

  fun cycleAspectMode() {
    val next = when (_uiState.value.aspectMode) {
      VideoAspectMode.FIT -> VideoAspectMode.FILL
      VideoAspectMode.FILL -> VideoAspectMode.CROP
      VideoAspectMode.CROP -> VideoAspectMode.ZOOM
      VideoAspectMode.ZOOM -> VideoAspectMode.FIT
    }
    _uiState.update { it.copy(aspectMode = next) }
  }

  fun toggleRepeat() {
    val next = !_uiState.value.repeatEnabled
    exoPlayer?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    _uiState.update { it.copy(repeatEnabled = next) }
  }

  fun toggleSubtitles(enabled: Boolean) {
    val params = trackSelector.buildUponParameters()
      .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
      .build()
    trackSelector.setParameters(params)
    _uiState.update { it.copy(subtitlesEnabled = enabled) }
  }

  fun selectAudioLanguage(language: String?) {
    val params = trackSelector.buildUponParameters()
      .setPreferredAudioLanguage(language)
      .build()
    trackSelector.setParameters(params)
  }

  fun selectSubtitleLanguage(language: String?) {
    val params = trackSelector.buildUponParameters()
      .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, language == null)
      .setPreferredTextLanguage(language)
      .build()
    trackSelector.setParameters(params)
    _uiState.update { it.copy(subtitlesEnabled = language != null) }
  }

  fun playNextInList(ambientEnabled: Boolean, performanceMode: Boolean) {
    if (playlistIndex + 1 < playlistUris.size) {
      val (uri, title) = playlistUris[playlistIndex + 1]
      openVideo(uri, title, playlistUris, _uiState.value.speed, ambientEnabled, performanceMode)
    }
  }

  fun playPreviousInList(ambientEnabled: Boolean, performanceMode: Boolean) {
    if (playlistIndex - 1 >= 0) {
      val (uri, title) = playlistUris[playlistIndex - 1]
      openVideo(uri, title, playlistUris, _uiState.value.speed, ambientEnabled, performanceMode)
    }
  }

  fun toggleFavorite() {
    val current = _uiState.value
    if (current.uriString.isBlank()) return
    val nextFav = !current.isFavorite
    _uiState.update { it.copy(isFavorite = nextFav) }
    scope.launch(Dispatchers.IO) {
      val existing = videoPlaybackDao.getByUri(current.uriString)
      videoPlaybackDao.upsert(
        VideoPlaybackEntity(
          uriString = current.uriString,
          title = current.title,
          positionMs = existing?.positionMs ?: current.positionMs,
          durationMs = existing?.durationMs ?: current.durationMs,
          lastWatchedAt = existing?.lastWatchedAt ?: System.currentTimeMillis(),
          isCompleted = existing?.isCompleted ?: false,
          isFavorite = nextFav,
        ),
      )
    }
  }

  fun savePositionSnapshot(completed: Boolean = false) {
    val player = exoPlayer ?: return
    val state = _uiState.value
    if (state.uriString.isBlank()) return
    val pos = player.currentPosition.coerceAtLeast(0L)
    val dur = player.duration.coerceAtLeast(0L)
    val isDone = completed || (dur > 0L && pos >= (dur * 0.96f).toLong())
    scope.launch(Dispatchers.IO) {
      val existing = videoPlaybackDao.getByUri(state.uriString)
      videoPlaybackDao.upsert(
        VideoPlaybackEntity(
          uriString = state.uriString,
          title = state.title,
          positionMs = if (isDone) dur else pos,
          durationMs = dur,
          lastWatchedAt = System.currentTimeMillis(),
          isCompleted = isDone,
          isFavorite = existing?.isFavorite ?: state.isFavorite,
        ),
      )
    }
  }

  fun pauseAndPersist() {
    exoPlayer?.pause()
    savePositionSnapshot()
  }

  fun releasePlayer() {
    savePositionSnapshot()
    tickerJob?.cancel()
    exoPlayer?.release()
    exoPlayer = null
  }

  private fun extractTrackOptions(tracks: Tracks) {
    val subs = mutableListOf<MediaTrackOption>()
    val audio = mutableListOf<MediaTrackOption>()
    tracks.groups.forEachIndexed { gIdx, group ->
      for (tIdx in 0 until group.length) {
        val format = group.getTrackFormat(tIdx)
        val lang = format.language
        val label = format.label ?: lang ?: "Track ${tIdx + 1}"
        val opt = MediaTrackOption(gIdx, tIdx, label, lang, group.isTrackSelected(tIdx))
        when (group.type) {
          C.TRACK_TYPE_TEXT -> subs.add(opt)
          C.TRACK_TYPE_AUDIO -> audio.add(opt)
        }
      }
    }
    _uiState.update { it.copy(subtitleTracks = subs, audioTracks = audio) }
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob = scope.launch {
      var counter = 0
      while (isActive) {
        val player = exoPlayer
        if (player != null) {
          val pos = player.currentPosition.coerceAtLeast(0L)
          val dur = player.duration.coerceAtLeast(0L)
          _uiState.update { it.copy(positionMs = pos, durationMs = dur, isPlaying = player.isPlaying) }
          counter++
          if (counter >= 10 && player.isPlaying) {
            counter = 0
            savePositionSnapshot()
          }
        }
        delay(500L)
      }
    }
  }
}
