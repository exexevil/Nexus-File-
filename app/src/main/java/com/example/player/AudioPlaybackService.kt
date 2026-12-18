package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.MediaSessionService
import com.example.AetherApplication
import com.example.MainActivity
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AudioPlaybackService : MediaSessionService() {

  private var mediaSession: MediaSession? = null
  private var player: ExoPlayer? = null
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onCreate() {
    super.onCreate()
    val app = applicationContext as? AetherApplication
    val audioProcessor = app?.container?.pcmVisualizerAudioProcessor
    val effectController = app?.container?.audioEffectController

    val renderersFactory = object : DefaultRenderersFactory(this) {
      override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
      ): AudioSink {
        val builder = DefaultAudioSink.Builder(context)
          .setEnableFloatOutput(enableFloatOutput)
          .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        if (audioProcessor != null) {
          builder.setAudioProcessors(arrayOf(audioProcessor))
        }
        return builder.build()
      }
    }

    val audioAttributes = AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()

    val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
      .setAudioAttributes(audioAttributes, true)
      .setHandleAudioBecomingNoisy(true)
      .build()

    exoPlayer.addListener(object : Player.Listener {
      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && effectController != null) {
          serviceScope.launch {
            val settings = app?.container?.settingsDataStore?.settingsFlow?.first()
            effectController.attachToSession(
              sessionId = audioSessionId,
              eqEnabled = settings?.audioEqualizerEnabled ?: false,
              presetIndex = settings?.audioEqualizerPresetIndex ?: 0,
              bassStrength = settings?.audioBassBoostStrength ?: 0,
              virtualizerStrength = settings?.audioVirtualizerStrength ?: 0,
            )
          }
        }
      }
    })

    player = exoPlayer

    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra(EXTRA_OPEN_AUDIO_PLAYER, true)
    }
    val sessionActivityPendingIntent = PendingIntent.getActivity(
      this,
      1001,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    mediaSession = MediaSession.Builder(this, exoPlayer)
      .setSessionActivity(sessionActivityPendingIntent)
      .setCallback(PlaybackResumptionCallback(app))
      .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val currentPlayer = mediaSession?.player
    if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    val app = applicationContext as? AetherApplication
    app?.container?.audioEffectController?.release()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    player = null
    serviceScope.cancel()
    super.onDestroy()
  }

  private inner class PlaybackResumptionCallback(
    private val app: AetherApplication?,
  ) : MediaSession.Callback {

    override fun onPlaybackResumption(
      mediaSession: MediaSession,
      controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaItemsWithStartPosition> {
      val future = SettableFuture.create<MediaItemsWithStartPosition>()
      val container = app?.container
      if (container == null) {
        future.set(MediaItemsWithStartPosition(emptyList(), 0, 0L))
        return future
      }

      serviceScope.launch(Dispatchers.IO) {
        val queue = container.database.audioLibraryDao().getQueueSnapshot()
        val settings = container.settingsDataStore.settingsFlow.first()
        val items = queue.map { q ->
          MediaItem.Builder()
            .setMediaId(q.uriString)
            .setUri(q.uriString)
            .setMediaMetadata(
              MediaMetadata.Builder()
                .setTitle(q.title)
                .setArtist(q.artist)
                .setAlbumTitle(q.album)
                .build(),
            )
            .build()
        }
        val startIndex = queue.indexOfFirst { it.uriString == settings.audioLastUri }.coerceAtLeast(0)
        val startPos = if (settings.audioResumeOnLaunch) settings.audioLastPositionMs else 0L
        serviceScope.launch(Dispatchers.Main.immediate) {
          player?.playbackParameters = PlaybackParameters(settings.audioSpeed, settings.audioPitch)
        }
        future.set(MediaItemsWithStartPosition(items, startIndex, startPos))
      }
      return future
    }
  }

  companion object {
    const val EXTRA_OPEN_AUDIO_PLAYER = "open_audio_player"
  }
}
