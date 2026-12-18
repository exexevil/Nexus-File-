package com.example.feature.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.preferences.AppSettings
import com.example.domain.DoubleTapAction
import com.example.domain.FormatUtils
import com.example.domain.VideoAspectMode
import com.example.player.VideoPlaybackUiState
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
  player: ExoPlayer,
  state: VideoPlaybackUiState,
  settings: AppSettings,
  onBack: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekBy: (Long) -> Unit,
  onSetSpeed: (Float) -> Unit,
  onCycleAspectMode: () -> Unit,
  onToggleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onSelectAudioLanguage: (String?) -> Unit,
  onSelectSubtitleLanguage: (String?) -> Unit,
  onEnterPip: () -> Unit,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  val density = LocalDensity.current
  val edgeExclusionPx = with(density) { 28.dp.toPx() }

  var controlsVisible by remember { mutableStateOf(true) }
  var screenLocked by remember { mutableStateOf(false) }
  var gestureBadgeText by remember { mutableStateOf<String?>(null) }
  var interactionNonce by remember { mutableIntStateOf(0) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var showTracksDialog by remember { mutableStateOf(false) }
  var showInfoDialog by remember { mutableStateOf(false) }
  var isLandscape by remember { mutableStateOf(false) }

  // Immersive mode & orientation cleanup
  DisposableEffect(Unit) {
    val window = activity?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller?.hide(WindowInsetsCompat.Type.systemBars())

    onDispose {
      controller?.show(WindowInsetsCompat.Type.systemBars())
      activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
  }

  // Auto-hide controls after configured inactivity
  LaunchedEffect(controlsVisible, state.isPlaying, interactionNonce) {
    if (controlsVisible && state.isPlaying) {
      delay(settings.videoAutoHideControlsSec.coerceIn(2, 10) * 1000L)
      controlsVisible = false
    }
  }

  // Auto-clear gesture HUD feedback
  LaunchedEffect(gestureBadgeText) {
    if (gestureBadgeText != null) {
      delay(900L)
      gestureBadgeText = null
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .testTag("video_player_screen"),
  ) {
    // Subtle cached Ambient Lighting background glow (bypassed in Performance Mode)
    if (settings.videoAmbientLightEnabled && !settings.performanceMode) {
      val intensity = settings.videoAmbientLightIntensity.coerceIn(0.1f, 1.0f) * 0.45f
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(
              state.ambientColors.primary.copy(alpha = intensity),
              state.ambientColors.secondary.copy(alpha = intensity * 0.6f),
              Color.Black,
            ),
            radius = maxOf(size.width, size.height) * 0.72f,
          ),
        )
      }
    }

    // Media3 PlayerView surface
    val resizeMode = when (state.aspectMode) {
      VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
      VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
      VideoAspectMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
      VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          useController = false
          keepScreenOn = true
          this.player = player
        }
      },
      update = { pv ->
        if (pv.player !== player) pv.player = player
        pv.resizeMode = resizeMode
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Gesture capture overlay
    Box(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(screenLocked, settings.videoDoubleTapAction) {
          detectTapGestures(
            onTap = {
              interactionNonce++
              controlsVisible = !controlsVisible
            },
            onDoubleTap = { offset ->
              if (screenLocked) return@detectTapGestures
              interactionNonce++
              when (settings.videoDoubleTapAction) {
                DoubleTapAction.SEEK_10S -> {
                  val forward = offset.x > size.width / 2f
                  onSeekBy(if (forward) 10_000L else -10_000L)
                  gestureBadgeText = if (forward) "+10s" else "-10s"
                }
                DoubleTapAction.PLAY_PAUSE -> {
                  onTogglePlayPause()
                  gestureBadgeText = if (state.isPlaying) "Paused" else "Playing"
                }
                DoubleTapAction.NONE -> Unit
              }
            },
          )
        }
        .pointerInput(screenLocked, settings.videoSeekGestureEnabled, settings.videoBrightnessGestureEnabled, settings.videoVolumeGestureEnabled) {
          if (screenLocked) return@pointerInput
          var mode = 0 // 0=undecided, 1=horiz seek, 2=left brightness, 3=right volume
          var startX = 0f
          var accumDx = 0f
          detectDragGestures(
            onDragStart = { start ->
              // Respect screen edges to avoid conflicting with system back/nav gestures
              if (start.x < edgeExclusionPx || start.x > size.width - edgeExclusionPx ||
                start.y < edgeExclusionPx || start.y > size.height - edgeExclusionPx
              ) {
                mode = -1
              } else {
                mode = 0
                startX = start.x
                accumDx = 0f
              }
            },
            onDragEnd = {
              if (mode == 1 && abs(accumDx) > 20f) {
                val deltaMs = (accumDx / size.width * 90_000f).toLong()
                onSeekBy(deltaMs)
              }
              mode = 0
            },
            onDrag = { change, dragAmount ->
              if (mode == -1) return@detectDragGestures
              if (mode == 0) {
                mode = if (abs(dragAmount.x) > abs(dragAmount.y) * 1.3f) {
                  if (settings.videoSeekGestureEnabled) 1 else -1
                } else {
                  if (startX < size.width / 2f) {
                    if (settings.videoBrightnessGestureEnabled) 2 else -1
                  } else {
                    if (settings.videoVolumeGestureEnabled) 3 else -1
                  }
                }
              }
              when (mode) {
                1 -> {
                  accumDx += dragAmount.x
                  val previewSec = ((accumDx / size.width) * 90f).toInt()
                  gestureBadgeText = if (previewSec >= 0) "Seek +${previewSec}s" else "Seek ${previewSec}s"
                }
                2 -> {
                  activity?.window?.let { win ->
                    val lp = win.attributes
                    val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                    val next = (cur - dragAmount.y / size.height).coerceIn(0.05f, 1.0f)
                    lp.screenBrightness = next
                    win.attributes = lp
                    gestureBadgeText = "Brightness ${(next * 100).toInt()}%"
                  }
                }
                3 -> {
                  val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                  val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                  val delta = if (dragAmount.y < -12f) 1 else if (dragAmount.y > 12f) -1 else 0
                  if (delta != 0) {
                    val next = (curVol + delta).coerceIn(0, maxVol)
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                    gestureBadgeText = "Volume ${(next * 100) / maxVol}%"
                  }
                }
              }
              change.consume()
            },
          )
        },
    )

    // Gesture feedback pill
    gestureBadgeText?.let { badge ->
      Surface(
        modifier = Modifier.align(Alignment.Center),
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = 0.72f),
      ) {
        Text(
          text = badge,
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
      }
    }

    // Error banner if file/codec unavailable
    state.errorMessage?.let { err ->
      Surface(
        modifier = Modifier
          .align(Alignment.Center)
          .padding(24.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC220E14),
      ) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          Text(err, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodyMedium)
          TextButton(onClick = onBack) { Text("Back") }
        }
      }
    }

    // Player HUD
    AnimatedVisibility(
      visible = controlsVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      if (screenLocked) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp),
        ) {
          IconButton(
            onClick = { screenLocked = false },
            modifier = Modifier.align(Alignment.TopStart),
          ) {
            Icon(Icons.Default.LockOpen, contentDescription = "Unlock video screen", tint = Color.White)
          }
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent, Color.Black.copy(alpha = 0.78f)),
              ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          // Top Controls
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
              text = state.title,
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
              maxLines = 1,
            )
            IconButton(onClick = onToggleFavorite) {
              Icon(
                imageVector = if (state.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite video",
                tint = if (state.isFavorite) Color(0xFFF43F5E) else Color.White,
              )
            }
            if (settings.videoPipEnabled) {
              IconButton(onClick = onEnterPip) {
                Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
              }
            }
            IconButton(onClick = { showInfoDialog = true }) {
              Icon(Icons.Default.Info, contentDescription = "Video info", tint = Color.White)
            }
          }

          // Center Transport
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onPrevious) {
              Icon(Icons.Default.SkipPrevious, contentDescription = "Previous video", tint = Color.White, modifier = Modifier.size(36.dp))
            }
            IconButton(
              onClick = {
                interactionNonce++
                onTogglePlayPause()
              },
              modifier = Modifier
                .size(64.dp)
                .testTag("video_play_pause_button"),
            ) {
              Icon(
                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(44.dp),
              )
            }
            IconButton(onClick = onNext) {
              Icon(Icons.Default.SkipNext, contentDescription = "Next video", tint = Color.White, modifier = Modifier.size(36.dp))
            }
          }

          // Bottom Timeline & Secondary Controls
          Column(modifier = Modifier.fillMaxWidth()) {
            val dur = state.durationMs.coerceAtLeast(1L)
            var dragSeek by remember { mutableFloatStateOf(-1f) }
            val posVal = if (dragSeek >= 0f) dragSeek else state.positionMs.toFloat().coerceIn(0f, dur.toFloat())

            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(FormatUtils.formatDuration(posVal.toLong()), color = Color.White, style = MaterialTheme.typography.labelMedium)
              Text(FormatUtils.formatDuration(dur), color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelMedium)
            }
            Slider(
              value = posVal,
              onValueChange = { interactionNonce++; dragSeek = it },
              onValueChangeFinished = {
                if (dragSeek >= 0f) {
                  onSeekTo(dragSeek.toLong())
                  dragSeek = -1f
                }
              },
              valueRange = 0f..dur.toFloat(),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(onClick = { screenLocked = true }) {
                Icon(Icons.Default.Lock, contentDescription = "Lock screen", tint = Color.White)
              }
              TextButton(onClick = { showSpeedDialog = true }) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = Color.White)
                Text(" ${"%.2f".format(state.speed)}x", color = Color.White)
              }
              IconButton(onClick = { showTracksDialog = true }) {
                Icon(Icons.Default.Subtitles, contentDescription = "Subtitles and audio tracks", tint = Color.White)
              }
              TextButton(onClick = onCycleAspectMode) {
                Icon(Icons.Default.AspectRatio, contentDescription = "Aspect ratio", tint = Color.White)
                Text(" ${state.aspectMode.label}", color = Color.White)
              }
              IconButton(onClick = onToggleRepeat) {
                Icon(
                  Icons.Default.Repeat,
                  contentDescription = "Repeat video",
                  tint = if (state.repeatEnabled) Color(0xFF47D1FF) else Color.White,
                )
              }
              IconButton(onClick = {
                isLandscape = !isLandscape
                activity?.requestedOrientation = if (isLandscape) {
                  ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                  ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
              }) {
                Icon(Icons.Default.ScreenRotation, contentDescription = "Rotate screen", tint = Color.White)
              }
            }
          }
        }
      }
    }
  }

  if (showSpeedDialog) {
    AlertDialog(
      onDismissRequest = { showSpeedDialog = false },
      title = { Text("Playback Speed") },
      text = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
            FilterChip(
              selected = abs(state.speed - spd) < 0.05f,
              onClick = { onSetSpeed(spd); showSpeedDialog = false },
              label = { Text("${spd}x") },
            )
          }
        }
      },
      confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Close") } },
    )
  }

  if (showTracksDialog) {
    AlertDialog(
      onDismissRequest = { showTracksDialog = false },
      title = { Text("Subtitles & Audio Tracks") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Subtitles", style = MaterialTheme.typography.titleSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = !state.subtitlesEnabled,
              onClick = { onSelectSubtitleLanguage(null) },
              label = { Text("Off") },
            )
            state.subtitleTracks.forEach { sub ->
              FilterChip(
                selected = sub.selected && state.subtitlesEnabled,
                onClick = { onSelectSubtitleLanguage(sub.language) },
                label = { Text(sub.label) },
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text("Audio Tracks", style = MaterialTheme.typography.titleSmall)
          if (state.audioTracks.isEmpty()) {
            Text("Default device audio track", style = MaterialTheme.typography.bodySmall)
          } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              state.audioTracks.forEach { aud ->
                FilterChip(
                  selected = aud.selected,
                  onClick = { onSelectAudioLanguage(aud.language) },
                  label = { Text(aud.label) },
                )
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showTracksDialog = false }) { Text("Done") } },
    )
  }

  if (showInfoDialog) {
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      title = { Text("Video Information") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Title: ${state.title}")
          Text("Resolution: ${if (state.videoWidth > 0) "${state.videoWidth} × ${state.videoHeight}" else "Unknown"}")
          Text("Duration: ${FormatUtils.formatDuration(state.durationMs)}")
          Text("URI: ${state.uriString}", style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = { TextButton(onClick = { showInfoDialog = false }) { Text("Close") } },
    )
  }
}
