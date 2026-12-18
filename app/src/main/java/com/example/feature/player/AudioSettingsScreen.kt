package com.example.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.data.preferences.AppSettings
import com.example.domain.AudioPlayerTheme
import com.example.domain.AudioVisualizerStyle
import com.example.player.AudioEffectsState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsScreen(
  effectsState: AudioEffectsState,
  settings: AppSettings,
  onBack: () -> Unit,
  onToggleEqualizer: (Boolean) -> Unit,
  onSelectPreset: (Int) -> Unit,
  onSetBandLevel: (Int, Int) -> Unit,
  onSetBassBoost: (Int) -> Unit,
  onSetVirtualizer: (Int) -> Unit,
  onResetEffects: () -> Unit,
  onSelectTheme: (AudioPlayerTheme) -> Unit,
  onToggleVisualizer: (Boolean) -> Unit,
  onSelectVisualizerStyle: (AudioVisualizerStyle) -> Unit,
  onToggleGapless: (Boolean) -> Unit,
  onSetCrossfadeMs: (Int) -> Unit,
  onSetSleepTimer: (Int) -> Unit,
  onToggleResume: (Boolean) -> Unit,
) {
  val tokens = LocalAetherTokens.current

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Audio Settings & Equalizer", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = onResetEffects) {
            Icon(Icons.Default.RestartAlt, contentDescription = "Reset audio effects")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("audio_settings_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Equalizer Section
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Hardware Equalizer", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Text(
                  text = if (effectsState.audioSessionId > 0) "Session ID: ${effectsState.audioSessionId}" else "Start playing audio to bind effects",
                  style = MaterialTheme.typography.bodySmall,
                  color = tokens.textSecondary,
                )
              }
              Switch(
                checked = effectsState.equalizerEnabled,
                enabled = effectsState.equalizerSupported,
                onCheckedChange = onToggleEqualizer,
              )
            }

            effectsState.limitationMessage?.let { note ->
              Text(text = note, style = MaterialTheme.typography.bodySmall, color = tokens.warning)
            }

            if (effectsState.presets.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(effectsState.presets.indices.toList()) { idx ->
                  FilterChip(
                    selected = effectsState.selectedPresetIndex == idx,
                    onClick = { onSelectPreset(idx) },
                    label = { Text(effectsState.presets[idx]) },
                  )
                }
              }
            }

            effectsState.bands.forEach { band ->
              Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${band.centerFreqHz} Hz", style = MaterialTheme.typography.labelMedium, color = tokens.textPrimary)
                  Text("${band.levelMb / 100} dB", style = MaterialTheme.typography.labelMedium, color = tokens.secondaryAccent)
                }
                Slider(
                  value = band.levelMb.toFloat(),
                  onValueChange = { onSetBandLevel(band.bandIndex, it.toInt()) },
                  valueRange = effectsState.minBandLevelMb.toFloat()..effectsState.maxBandLevelMb.toFloat(),
                  enabled = effectsState.equalizerEnabled,
                )
              }
            }

            if (effectsState.bassBoostSupported) {
              Text("Bass Boost (${effectsState.bassBoostStrength / 10}%)", style = MaterialTheme.typography.bodyMedium)
              Slider(
                value = effectsState.bassBoostStrength.toFloat(),
                onValueChange = { onSetBassBoost(it.toInt()) },
                valueRange = 0f..1000f,
              )
            }
            if (effectsState.virtualizerSupported) {
              Text("Virtualizer (${effectsState.virtualizerStrength / 10}%)", style = MaterialTheme.typography.bodyMedium)
              Slider(
                value = effectsState.virtualizerStrength.toFloat(),
                onValueChange = { onSetVirtualizer(it.toInt()) },
                valueRange = 0f..1000f,
              )
            }
          }
        }
      }

      // Independent Audio Player Theme
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Audio Player Theme (Independent)", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text("Independent from global app appearance.", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AudioPlayerTheme.entries) { theme ->
                FilterChip(
                  selected = settings.audioPlayerTheme == theme,
                  onClick = { onSelectTheme(theme) },
                  label = { Text(theme.label) },
                )
              }
            }
          }
        }
      }

      // Visualizer
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Audio Visualizer", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
              Switch(checked = settings.audioVisualizerEnabled, onCheckedChange = onToggleVisualizer)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AudioVisualizerStyle.entries) { style ->
                FilterChip(
                  selected = settings.audioVisualizerStyle == style,
                  onClick = { onSelectVisualizerStyle(style) },
                  label = { Text(style.label) },
                )
              }
            }
          }
        }
      }

      // Playback Behavior & Sleep Timer
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Playback & Sleep Timer", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Gapless Playback", modifier = Modifier.weight(1f))
              Switch(checked = settings.audioGaplessEnabled, onCheckedChange = onToggleGapless)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Resume Last Track on Launch", modifier = Modifier.weight(1f))
              Switch(checked = settings.audioResumeOnLaunch, onCheckedChange = onToggleResume)
            }
            Text("Track Transition Crossfade: ${settings.audioCrossfadeMs} ms", style = MaterialTheme.typography.bodySmall)
            Slider(
              value = settings.audioCrossfadeMs.toFloat(),
              onValueChange = { onSetCrossfadeMs(it.toInt()) },
              valueRange = 0f..3000f,
              steps = 5,
            )
            Text("Sleep Timer", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf(0, 10, 20, 30, 60)) { mins ->
                FilterChip(
                  selected = false,
                  onClick = { onSetSleepTimer(mins) },
                  label = { Text(if (mins == 0) "Off" else "${mins}m") },
                )
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
          }
        }
      }
    }
  }
}
