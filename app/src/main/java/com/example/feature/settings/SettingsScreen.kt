package com.example.feature.settings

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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.BuildConfig
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.data.preferences.AppSettings
import com.example.domain.DoubleTapAction
import com.example.domain.LayoutMode
import com.example.domain.SearchScope
import com.example.domain.SortField
import com.example.domain.StartupDestination

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  onBack: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onClearSearchHistory: () -> Unit,
  onOpenAppearance: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onOpenDiagnostics: () -> Unit,
) {
  val tokens = LocalAetherTokens.current

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Settings", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
        .testTag("settings_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Appearance Entry
      item {
        AetherGlassCard(onClick = onOpenAppearance, modifier = Modifier.fillMaxWidth().testTag("open_appearance_card")) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Palette, contentDescription = null, tint = tokens.primaryAccent)
            Column(modifier = Modifier.padding(start = 12.dp)) {
              Text("Appearance & Global Theme", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
              Text(
                text = "${settings.globalThemeStyle.label} · ${settings.accentPalette.label} · ${settings.cardAppearance.label}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
              )
            }
          }
        }
      }

      // General
      item {
        SettingsSectionCard("General") {
          Text("Startup Screen", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StartupDestination.entries) { dest ->
              FilterChip(
                selected = settings.startupDestination == dest,
                onClick = { onUpdateSettings { it.copy(startupDestination = dest) } },
                label = { Text(dest.label) },
              )
            }
          }
          ToggleRow(
            title = "Performance Mode (Reduced Effects)",
            subtitle = "Disables blur, ambient lighting, and lowers visualizer/thumbnail overhead",
            checked = settings.performanceMode,
            testTag = "toggle_performance_mode",
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(performanceMode = enabled) } },
          )
          ToggleRow(
            title = "UI Animations",
            subtitle = "Smooth transitions across screens and overlays",
            checked = settings.animationsEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(animationsEnabled = v) } },
          )
          ToggleRow(
            title = "High-Contrast Accessibility Labels",
            subtitle = "Boost secondary label contrast",
            checked = settings.highContrastLabels,
            onCheckedChange = { v -> onUpdateSettings { it.copy(highContrastLabels = v) } },
          )
        }
      }

      // Search
      item {
        SettingsSectionCard("Search") {
          ToggleRow(
            title = "Pause Search History",
            subtitle = "Do not record new search queries locally",
            checked = settings.pauseSearchHistory,
            onCheckedChange = { v -> onUpdateSettings { it.copy(pauseSearchHistory = v) } },
          )
          ToggleRow(
            title = "Search Suggestions",
            subtitle = "Show recent queries when opening search",
            checked = settings.searchSuggestionsEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(searchSuggestionsEnabled = v) } },
          )
          Text("Search Scope", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SearchScope.entries) { scope ->
              FilterChip(
                selected = settings.searchScope == scope,
                onClick = { onUpdateSettings { it.copy(searchScope = scope) } },
                label = { Text(scope.label) },
              )
            }
          }
          OutlinedButton(onClick = onClearSearchHistory, modifier = Modifier.fillMaxWidth()) {
            Text("Clear Search History")
          }
        }
      }

      // Browse
      item {
        SettingsSectionCard("Browse") {
          ToggleRow(
            title = "Show Hidden Files",
            subtitle = "Include dot-prefixed files and folders",
            checked = settings.showHiddenFiles,
            testTag = "toggle_show_hidden",
            onCheckedChange = { v -> onUpdateSettings { it.copy(showHiddenFiles = v) } },
          )
          ToggleRow(
            title = "Load Media Thumbnails",
            subtitle = "Decode cached image and video previews asynchronously",
            checked = settings.thumbnailsEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(thumbnailsEnabled = v) } },
          )
          Text("Default View Layout", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LayoutMode.entries.forEach { mode ->
              FilterChip(
                selected = settings.defaultLayoutMode == mode,
                onClick = { onUpdateSettings { it.copy(defaultLayoutMode = mode) } },
                label = { Text(mode.name) },
              )
            }
          }
          Text("Default Sort", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SortField.entries) { field ->
              FilterChip(
                selected = settings.defaultSortField == field,
                onClick = { onUpdateSettings { it.copy(defaultSortField = field) } },
                label = { Text(field.label) },
              )
            }
          }
        }
      }

      // Clean & Trash
      item {
        SettingsSectionCard("Clean & Trash") {
          ToggleRow(
            title = "Scan for SHA-256 Duplicate Files",
            subtitle = "Verify byte-identical duplicates in Clean recommendations",
            checked = settings.scanDuplicatesEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(scanDuplicatesEnabled = v) } },
          )
          ToggleRow(
            title = "Confirm Before Clean Deletion",
            subtitle = "Show confirmation dialog before deleting selected Clean items",
            checked = settings.confirmBeforeCleanDelete,
            onCheckedChange = { v -> onUpdateSettings { it.copy(confirmBeforeCleanDelete = v) } },
          )
          Text("Large File Threshold: ${settings.largeFileThresholdMb} MB", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = settings.largeFileThresholdMb.toFloat(),
            onValueChange = { mb -> onUpdateSettings { it.copy(largeFileThresholdMb = mb.toInt()) } },
            valueRange = 20f..500f,
          )
          Text("Trash Retention Period: ${settings.trashRetentionDays} days", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = settings.trashRetentionDays.toFloat(),
            onValueChange = { d -> onUpdateSettings { it.copy(trashRetentionDays = d.toInt()) } },
            valueRange = 7f..60f,
          )
        }
      }

      // Video Player
      item {
        SettingsSectionCard("Video Player") {
          Text("Default Speed: ${"%.2f".format(settings.videoDefaultSpeed)}x", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = settings.videoDefaultSpeed,
            onValueChange = { s -> onUpdateSettings { it.copy(videoDefaultSpeed = s) } },
            valueRange = 0.5f..2.0f,
          )
          ToggleRow(
            title = "Horizontal Swipe Seek",
            subtitle = "Scrub forward/backward across video surface",
            checked = settings.videoSeekGestureEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(videoSeekGestureEnabled = v) } },
          )
          ToggleRow(
            title = "Left Vertical Brightness Gesture",
            subtitle = "Adjust screen brightness along left side",
            checked = settings.videoBrightnessGestureEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(videoBrightnessGestureEnabled = v) } },
          )
          ToggleRow(
            title = "Right Vertical Volume Gesture",
            subtitle = "Adjust media volume along right side",
            checked = settings.videoVolumeGestureEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(videoVolumeGestureEnabled = v) } },
          )
          ToggleRow(
            title = "Ambient Lighting Glow",
            subtitle = "Soft color glow sampled once per video (disabled in Performance Mode)",
            checked = settings.videoAmbientLightEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(videoAmbientLightEnabled = v) } },
          )
          Text("Ambient Light Intensity: ${(settings.videoAmbientLightIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = settings.videoAmbientLightIntensity,
            onValueChange = { v -> onUpdateSettings { it.copy(videoAmbientLightIntensity = v) } },
            valueRange = 0.1f..1.0f,
          )
          ToggleRow(
            title = "Picture-in-Picture",
            subtitle = "Allow mini floating window when leaving active video",
            checked = settings.videoPipEnabled,
            onCheckedChange = { v -> onUpdateSettings { it.copy(videoPipEnabled = v) } },
          )
          Text("Double-Tap Action", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DoubleTapAction.entries) { action ->
              FilterChip(
                selected = settings.videoDoubleTapAction == action,
                onClick = { onUpdateSettings { it.copy(videoDoubleTapAction = action) } },
                label = { Text(action.label) },
              )
            }
          }
        }
      }

      // Audio Player Shortcut
      item {
        SettingsSectionCard("Audio Player") {
          Text(
            text = "Current Audio Theme: ${settings.audioPlayerTheme.label} (independent from global app theme)",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
          )
          OutlinedButton(onClick = onOpenAudioSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Open Equalizer, Audio Theme & Playback Settings")
          }
        }
      }

      // Debug-only Performance Diagnostics (strictly gated by BuildConfig.DEBUG)
      if (BuildConfig.DEBUG) {
        item {
          AetherGlassCard(
            onClick = onOpenDiagnostics,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("open_debug_diagnostics"),
          ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.BugReport, contentDescription = null, tint = tokens.warning)
              Column(modifier = Modifier.padding(start = 12.dp)) {
                Text("Developer Performance Diagnostics", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                Text("JankStats, startup TTID/TTFD, memory, and player metrics (Debug only)", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = tokens.primaryAccent)
      content()
    }
  }
}

@Composable
private fun ToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String? = null,
  onCheckedChange: (Boolean) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, color = tokens.textPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}
