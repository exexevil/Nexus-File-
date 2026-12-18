package com.example.feature.player

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.designsystem.AetherTokenFactory
import com.example.core.designsystem.AudioPlayerThemeTokens
import com.example.data.preferences.AppSettings
import com.example.domain.AudioPlayerTheme
import com.example.domain.AudioVisualizerStyle
import com.example.domain.FormatUtils
import com.example.domain.RepeatModeState
import com.example.player.AudioPlaybackUiState
import com.example.player.VisualizerSpectrum
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
  playbackState: AudioPlaybackUiState,
  spectrum: VisualizerSpectrum,
  settings: AppSettings,
  isFavorite: Boolean,
  onBack: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSetSpeedAndPitch: (Float, Float) -> Unit,
  onSelectTheme: (AudioPlayerTheme) -> Unit,
  onOpenAudioSettings: () -> Unit,
  onSkipToQueueIndex: (Int) -> Unit,
  onMoveQueueItem: (Int, Int) -> Unit,
  onRemoveQueueItem: (Int) -> Unit,
) {
  val themeTokens = remember(settings.audioPlayerTheme) {
    AetherTokenFactory.resolveAudioPlayerTheme(settings.audioPlayerTheme)
  }
  var showQueueSheet by remember { mutableStateOf(false) }
  var showSpeedPitchSheet by remember { mutableStateOf(false) }
  var showRemaining by remember { mutableStateOf(false) }

  val track = playbackState.currentTrack
  val bgBrush = Brush.verticalGradient(listOf(themeTokens.backgroundTop, themeTokens.backgroundBottom))

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgBrush)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("audio_player_screen"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("audio_player_back")) {
          Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize player", tint = themeTokens.textPrimary)
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = settings.audioPlayerTheme.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = themeTokens.accent,
          )
          if (playbackState.sleepTimerRemainingSec > 0) {
            Text(
              text = "Sleep ${playbackState.sleepTimerRemainingSec / 60}:${"%02d".format(playbackState.sleepTimerRemainingSec % 60)}",
              style = MaterialTheme.typography.labelSmall,
              color = themeTokens.secondaryAccent,
            )
          }
        }
        IconButton(onClick = onOpenAudioSettings, modifier = Modifier.testTag("audio_settings_shortcut")) {
          Icon(Icons.Default.Equalizer, contentDescription = "Audio settings and equalizer", tint = themeTokens.textPrimary)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Album Artwork
      val artworkUri = track?.albumId?.takeIf { it > 0L }?.let {
        Uri.parse("content://media/external/audio/albumart/$it")
      }
      Surface(
        modifier = Modifier
          .fillMaxWidth(0.76f)
          .aspectRatio(1f),
        shape = RoundedCornerShape(themeTokens.artworkCornerRadius),
        color = themeTokens.surface,
        border = BorderStroke(1.dp, themeTokens.borderColor),
      ) {
        if (artworkUri != null) {
          SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(artworkUri).size(640).build(),
            contentDescription = track?.album ?: "Album artwork",
            contentScale = ContentScale.Crop,
            error = {
              Image(
                painter = painterResource(id = R.drawable.img_audio_fallback),
                contentDescription = "Fallback album artwork",
                contentScale = ContentScale.Crop,
              )
            },
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Image(
            painter = painterResource(id = R.drawable.img_audio_fallback),
            contentDescription = "Default album artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Live PCM Audio Visualizer
      if (settings.audioVisualizerEnabled) {
        AudioVisualizerCanvas(
          spectrum = spectrum,
          isPlaying = playbackState.isPlaying,
          style = settings.audioVisualizerStyle,
          tokens = themeTokens,
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("audio_visualizer_canvas"),
        )
      } else {
        Spacer(modifier = Modifier.height(24.dp))
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Track Title + Favorite
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = track?.title ?: "No Track Selected",
            style = MaterialTheme.typography.headlineSmall,
            color = themeTokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = listOfNotNull(track?.artist, track?.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Local Audio" },
            style = MaterialTheme.typography.bodyMedium,
            color = themeTokens.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("audio_favorite_button")) {
          Icon(
            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
            tint = if (isFavorite) Color(0xFFF43F5E) else themeTokens.textSecondary,
          )
        }
      }

      playbackState.errorMessage?.let { err ->
        Text(text = err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFF87171))
      }

      // Seek Bar
      val duration = playbackState.durationMs.coerceAtLeast(1L)
      var draggingPos by remember { mutableFloatStateOf(-1f) }
      val sliderVal = if (draggingPos >= 0f) draggingPos else playbackState.positionMs.toFloat().coerceIn(0f, duration.toFloat())

      Slider(
        value = sliderVal,
        onValueChange = { draggingPos = it },
        onValueChangeFinished = {
          if (draggingPos >= 0f) {
            onSeekTo(draggingPos.toLong())
            draggingPos = -1f
          }
        },
        valueRange = 0f..duration.toFloat(),
        colors = SliderDefaults.colors(
          thumbColor = themeTokens.accent,
          activeTrackColor = themeTokens.progressActive,
          inactiveTrackColor = themeTokens.progressTrack,
        ),
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          text = FormatUtils.formatDuration(sliderVal.toLong()),
          style = MaterialTheme.typography.labelMedium,
          color = themeTokens.textSecondary,
        )
        Text(
          text = if (showRemaining) "-${FormatUtils.formatDuration((duration - sliderVal.toLong()).coerceAtLeast(0L))}"
          else FormatUtils.formatDuration(duration),
          style = MaterialTheme.typography.labelMedium,
          color = themeTokens.textSecondary,
          modifier = Modifier.clickable { showRemaining = !showRemaining },
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Primary Playback Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("audio_shuffle_button")) {
          Icon(
            Icons.Default.Shuffle,
            contentDescription = "Shuffle",
            tint = if (playbackState.shuffleEnabled) themeTokens.accent else themeTokens.textSecondary,
          )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.testTag("audio_previous_button")) {
          Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = themeTokens.textPrimary, modifier = Modifier.size(34.dp))
        }
        Surface(
          onClick = onTogglePlayPause,
          shape = CircleShape,
          color = themeTokens.accent,
          modifier = Modifier
            .size(68.dp)
            .testTag("audio_play_pause_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
              tint = Color(0xFF08101C),
              modifier = Modifier.size(34.dp),
            )
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.testTag("audio_next_button")) {
          Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = themeTokens.textPrimary, modifier = Modifier.size(34.dp))
        }
        IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("audio_repeat_button")) {
          Icon(
            imageVector = if (playbackState.repeatMode == RepeatModeState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
            contentDescription = "Repeat mode",
            tint = if (playbackState.repeatMode != RepeatModeState.OFF) themeTokens.accent else themeTokens.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.weight(1f))

      // Secondary Bar: Speed/Pitch, Theme Switcher, Queue
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = { showSpeedPitchSheet = true },
          modifier = Modifier.testTag("audio_speed_pitch_button"),
        ) {
          Icon(Icons.Default.Speed, contentDescription = null, tint = themeTokens.secondaryAccent)
          Spacer(modifier = Modifier.width(4.dp))
          Text("${"%.2f".format(playbackState.speed)}x · P ${"%.2f".format(playbackState.pitch)}", color = themeTokens.textPrimary)
        }

        TextButton(
          onClick = {
            val themes = AudioPlayerTheme.entries
            val next = themes[(themes.indexOf(settings.audioPlayerTheme) + 1) % themes.size]
            onSelectTheme(next)
          },
          modifier = Modifier.testTag("audio_theme_cycle_button"),
        ) {
          Text("Theme: ${settings.audioPlayerTheme.label}", color = themeTokens.accent)
        }

        IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.testTag("audio_queue_button")) {
          Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Playback queue", tint = themeTokens.textPrimary)
        }
      }
    }
  }

  if (showSpeedPitchSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSpeedPitchSheet = false },
      containerColor = themeTokens.surface,
    ) {
      var tempSpeed by remember(playbackState.speed) { mutableFloatStateOf(playbackState.speed) }
      var tempPitch by remember(playbackState.pitch) { mutableFloatStateOf(playbackState.pitch) }

      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Playback Speed & Pitch", style = MaterialTheme.typography.titleMedium, color = themeTokens.textPrimary)
        Text("Speed: ${"%.2f".format(tempSpeed)}x", color = themeTokens.textSecondary)
        Slider(
          value = tempSpeed,
          onValueChange = { tempSpeed = it; onSetSpeedAndPitch(it, tempPitch) },
          valueRange = 0.5f..2.0f,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { preset ->
            FilterChip(
              selected = kotlin.math.abs(tempSpeed - preset) < 0.04f,
              onClick = { tempSpeed = preset; onSetSpeedAndPitch(preset, tempPitch) },
              label = { Text("${preset}x") },
            )
          }
        }
        Text("Pitch (independent): ${"%.2f".format(tempPitch)}x", color = themeTokens.textSecondary)
        Slider(
          value = tempPitch,
          onValueChange = { tempPitch = it; onSetSpeedAndPitch(tempSpeed, it) },
          valueRange = 0.5f..2.0f,
        )
        TextButton(onClick = {
          tempSpeed = 1.0f
          tempPitch = 1.0f
          onSetSpeedAndPitch(1.0f, 1.0f)
        }) {
          Text("Reset Speed & Pitch")
        }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showQueueSheet) {
    ModalBottomSheet(
      onDismissRequest = { showQueueSheet = false },
      containerColor = themeTokens.surface,
    ) {
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text("Up Next (${playbackState.queue.size})", style = MaterialTheme.typography.titleMedium, color = themeTokens.textPrimary)
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          itemsIndexed(playbackState.queue) { idx, qTrack ->
            val isCurrent = idx == playbackState.currentIndex
            Surface(
              onClick = { onSkipToQueueIndex(idx) },
              shape = RoundedCornerShape(12.dp),
              color = if (isCurrent) themeTokens.accent.copy(alpha = 0.22f) else Color.Transparent,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(qTrack.title, style = MaterialTheme.typography.titleSmall, color = themeTokens.textPrimary, maxLines = 1)
                  Text(qTrack.artist, style = MaterialTheme.typography.bodySmall, color = themeTokens.textSecondary, maxLines = 1)
                }
                if (idx > 0) {
                  IconButton(onClick = { onMoveQueueItem(idx, idx - 1) }) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = themeTokens.textSecondary)
                  }
                }
                if (idx < playbackState.queue.lastIndex) {
                  IconButton(onClick = { onMoveQueueItem(idx, idx + 1) }) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = themeTokens.textSecondary)
                  }
                }
                IconButton(onClick = { onRemoveQueueItem(idx) }) {
                  Icon(Icons.Default.Close, contentDescription = "Remove from queue", tint = themeTokens.textSecondary)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AudioVisualizerCanvas(
  spectrum: VisualizerSpectrum,
  isPlaying: Boolean,
  style: AudioVisualizerStyle,
  tokens: AudioPlayerThemeTokens,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val bands = spectrum.bands
    val w = size.width
    val h = size.height
    val activeAlpha = if (isPlaying) 0.92f else 0.3f

    when (style) {
      AudioVisualizerStyle.SPECTRUM_BARS -> {
        val barWidth = w / (bands.size * 1.6f)
        val gap = (w - barWidth * bands.size) / maxOf(1, bands.size - 1)
        bands.forEachIndexed { idx, level ->
          val barH = (h * (if (isPlaying) level else 0.08f)).coerceIn(4f, h)
          val x = idx * (barWidth + gap)
          drawRoundRect(
            color = tokens.visualizerColor.copy(alpha = activeAlpha),
            topLeft = Offset(x, h - barH),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(6f, 6f),
          )
        }
      }
      AudioVisualizerStyle.WAVEFORM -> {
        val path = Path()
        val stepX = w / maxOf(1, bands.size - 1)
        path.moveTo(0f, h / 2f)
        bands.forEachIndexed { idx, level ->
          val dir = if (idx % 2 == 0) -1f else 1f
          val y = h / 2f + dir * (h * 0.45f * (if (isPlaying) level else 0.06f))
          path.lineTo(idx * stepX, y)
        }
        drawPath(
          path = path,
          color = tokens.visualizerColor.copy(alpha = activeAlpha),
          style = Stroke(width = 5f),
        )
      }
      AudioVisualizerStyle.CIRCULAR_SPECTRUM -> {
        val center = Offset(w / 2f, h / 2f)
        val baseRadius = minOf(w, h) * 0.25f
        bands.forEachIndexed { idx, level ->
          val angle = (idx.toFloat() / bands.size) * (2f * Math.PI.toFloat())
          val len = baseRadius + (minOf(w, h) * 0.22f * (if (isPlaying) level else 0.08f))
          drawLine(
            color = tokens.visualizerColor.copy(alpha = activeAlpha),
            start = Offset(center.x + baseRadius * cos(angle), center.y + baseRadius * sin(angle)),
            end = Offset(center.x + len * cos(angle), center.y + len * sin(angle)),
            strokeWidth = 5f,
          )
        }
      }
      AudioVisualizerStyle.SUBTLE_PULSE -> {
        val radius = (minOf(w, h) * 0.42f) * (0.35f + spectrum.rmsLevel * 0.65f)
        drawCircle(
          color = tokens.visualizerColor.copy(alpha = 0.28f),
          radius = radius.coerceAtLeast(8f),
          center = Offset(w / 2f, h / 2f),
        )
      }
    }
  }
}
