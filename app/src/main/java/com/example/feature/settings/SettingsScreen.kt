package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.permissions.PermissionState
import com.example.core.permissions.StorageAccessLevel
import com.example.core.ui.AetherGlassCard
import com.example.data.preferences.AppSettings
import com.example.domain.DoubleTapAction
import com.example.domain.FileDoubleTapBehavior
import com.example.domain.LayoutMode
import com.example.domain.SearchScope
import com.example.domain.SortField
import com.example.domain.StartupDestination
import com.example.domain.SwipeFileAction
import com.example.domain.SwipeSensitivity
import com.example.domain.ThumbnailQuality

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  onBack: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onClearSearchHistory: () -> Unit,
  onOpenAppearance: () -> Unit,
  onOpenAudioSettings: () -> Unit,
  onOpenDiagnostics: () -> Unit,
  permissionState: PermissionState? = null,
  onRequestAllFilesAccess: () -> Unit = {},
  onRequestMediaPermissions: () -> Unit = {},
  onRefreshPermissions: () -> Unit = {},
  onAuthorizeSafFolder: () -> Unit = {},
  onRevokeSafFolder: (String) -> Unit = {},
  onOpenAppSettings: () -> Unit = {},
  onClearThumbnailCache: () -> Unit = {},
  onOpenNavigationCustomization: () -> Unit = {},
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

      // Navigation Customization Entry
      item {
        AetherGlassCard(
          onClick = onOpenNavigationCustomization,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("open_navigation_customization_card"),
        ) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Navigation, contentDescription = null, tint = tokens.secondaryAccent)
            Column(modifier = Modifier.padding(start = 12.dp)) {
              Text("Navigation Customization", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
              Text(
                text = "${settings.navigationStyle.label} · ${settings.visibleNavDestinations.size} pinned · ${settings.navigationLabelMode.label} labels",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
              )
            }
          }
        }
      }

      // Storage & Access
      if (permissionState != null) {
        item {
          SettingsSectionCard("Storage & Access", modifier = Modifier.testTag("settings_storage_access_section")) {
            val accessSummary = when (permissionState.accessLevel) {
              StorageAccessLevel.ALL_FILES -> "All Files Access Granted (Full Shared Storage)"
              StorageAccessLevel.FULL_MEDIA -> "Full Media Access Granted (Photos, Video, Audio)"
              StorageAccessLevel.PARTIAL_MEDIA -> "Partial Media Access Active"
              StorageAccessLevel.DENIED -> "Media & File Permissions Not Granted"
            }
            Text(
              text = accessSummary,
              style = MaterialTheme.typography.bodyLarge,
              color = if (permissionState.hasFullFileManagementAccess) tokens.secondaryAccent else tokens.warning,
            )
            Text(
              text = "All Files Access lets you browse shared folders, downloads, archives, and APKs. Android still protects /Android/data and /Android/obb unless individually authorized via SAF.",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (permissionState.isAllFilesAccessSupported && !permissionState.allFilesAccessGranted) {
                Button(
                  onClick = onRequestAllFilesAccess,
                  modifier = Modifier.testTag("settings_grant_all_files_button"),
                ) {
                  Text("Grant All Files Access")
                }
              }
              OutlinedButton(
                onClick = onRequestMediaPermissions,
                modifier = Modifier.testTag("settings_media_permissions_button"),
              ) {
                Text("Media Permissions")
              }
              OutlinedButton(
                onClick = onAuthorizeSafFolder,
                modifier = Modifier.testTag("settings_authorize_saf_button"),
              ) {
                Text("Authorize Folder (SAF)")
              }
              OutlinedButton(
                onClick = onRefreshPermissions,
                modifier = Modifier.testTag("settings_refresh_permissions_button"),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh Status")
              }
              TextButton(onClick = onOpenAppSettings) {
                Text("App Info Settings")
              }
            }

            if (permissionState.persistedSafFolders.isNotEmpty()) {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Authorized SAF Folders (${permissionState.persistedSafFolders.size})",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textPrimary,
              )
              permissionState.persistedSafFolders.forEach { folder ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Default.FolderOpen, contentDescription = null, tint = tokens.primaryAccent)
                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .padding(horizontal = 10.dp),
                  ) {
                    Text(folder.label, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                    Text(
                      text = if (folder.canWrite) "Read & Write" else "Read-only",
                      style = MaterialTheme.typography.bodySmall,
                      color = tokens.textSecondary,
                    )
                  }
                  IconButton(
                    onClick = { onRevokeSafFolder(folder.uriString) },
                    modifier = Modifier.testTag("revoke_saf_${folder.label}"),
                  ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Revoke ${folder.label}", tint = tokens.danger)
                  }
                }
              }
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
            subtitle = "Disables blur, ambient lighting, and caps thumbnail resolution at 256px",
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

      // Thumbnails
      item {
        SettingsSectionCard("Thumbnail Settings", modifier = Modifier.testTag("settings_thumbnails_section")) {
          ToggleRow(
            title = "Enable File Thumbnails",
            subtitle = "Unified preview pipeline for List View and Grid View",
            checked = settings.thumbnailsEnabled,
            testTag = "toggle_thumbnails_enabled",
            onCheckedChange = { v -> onUpdateSettings { it.copy(thumbnailsEnabled = v) } },
          )
          ToggleRow(
            title = "Image Thumbnails",
            subtitle = "Decode JPG, PNG, WEBP, GIF, and BMP previews asynchronously",
            checked = settings.imageThumbnailsEnabled,
            testTag = "toggle_image_thumbnails",
            onCheckedChange = { v -> onUpdateSettings { it.copy(imageThumbnailsEnabled = v) } },
          )
          ToggleRow(
            title = "Video Frame Thumbnails",
            subtitle = "Extract representative video frames across MP4, MKV, and WEBM",
            checked = settings.videoThumbnailsEnabled,
            testTag = "toggle_video_thumbnails",
            onCheckedChange = { v -> onUpdateSettings { it.copy(videoThumbnailsEnabled = v) } },
          )
          Text("Thumbnail Resolution Quality", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ThumbnailQuality.entries.forEach { quality ->
              FilterChip(
                selected = settings.thumbnailQuality == quality,
                onClick = { onUpdateSettings { it.copy(thumbnailQuality = quality) } },
                label = { Text(quality.label) },
                modifier = Modifier.testTag("thumb_quality_${quality.name.lowercase()}"),
              )
            }
          }
          OutlinedButton(
            onClick = onClearThumbnailCache,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("clear_thumbnail_cache_button"),
          ) {
            Text("Clear Thumbnail Cache")
          }
        }
      }

      // Gestures
      item {
        SettingsSectionCard("File & List Gestures", modifier = Modifier.testTag("settings_gestures_section")) {
          ToggleRow(
            title = "Horizontal Row Swipe Actions",
            subtitle = "Swipe rows left or right to reveal a quick action button (never auto-deletes)",
            checked = settings.fileSwipeGesturesEnabled,
            testTag = "toggle_file_swipe_gestures",
            onCheckedChange = { v -> onUpdateSettings { it.copy(fileSwipeGesturesEnabled = v) } },
          )
          Text("Left Swipe Action (Revealed on Right)", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SwipeFileAction.entries) { action ->
              FilterChip(
                selected = settings.leftSwipeAction == action,
                onClick = { onUpdateSettings { it.copy(leftSwipeAction = action) } },
                label = { Text(action.label) },
                modifier = Modifier.testTag("left_swipe_${action.name.lowercase()}"),
              )
            }
          }
          Text("Right Swipe Action (Revealed on Left)", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SwipeFileAction.entries) { action ->
              FilterChip(
                selected = settings.rightSwipeAction == action,
                onClick = { onUpdateSettings { it.copy(rightSwipeAction = action) } },
                label = { Text(action.label) },
                modifier = Modifier.testTag("right_swipe_${action.name.lowercase()}"),
              )
            }
          }
          Text("Double-Tap Behavior", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FileDoubleTapBehavior.entries.forEach { behavior ->
              FilterChip(
                selected = settings.fileDoubleTapBehavior == behavior,
                onClick = { onUpdateSettings { it.copy(fileDoubleTapBehavior = behavior) } },
                label = { Text(behavior.label) },
                modifier = Modifier.testTag("double_tap_${behavior.name.lowercase()}"),
              )
            }
          }
          ToggleRow(
            title = "Long-Press Multi-Select",
            subtitle = "Hold any file or folder to enter selection mode",
            checked = settings.longPressSelectionEnabled,
            testTag = "toggle_long_press_selection",
            onCheckedChange = { v -> onUpdateSettings { it.copy(longPressSelectionEnabled = v) } },
          )
          ToggleRow(
            title = "Pull-to-Refresh Directory",
            subtitle = "Pull down inside Storage Browser to reload current folder",
            checked = settings.pullToRefreshEnabled,
            testTag = "toggle_pull_to_refresh",
            onCheckedChange = { v -> onUpdateSettings { it.copy(pullToRefreshEnabled = v) } },
          )
          ToggleRow(
            title = "Gesture Haptic Feedback",
            subtitle = "Vibrate subtly when long-pressing or snapping swipe reveal",
            checked = settings.gestureHapticFeedbackEnabled,
            testTag = "toggle_gesture_haptics",
            onCheckedChange = { v -> onUpdateSettings { it.copy(gestureHapticFeedbackEnabled = v) } },
          )
          Text("Swipe Sensitivity", style = MaterialTheme.typography.labelLarge, color = tokens.textSecondary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SwipeSensitivity.entries.forEach { sens ->
              FilterChip(
                selected = settings.swipeSensitivity == sens,
                onClick = { onUpdateSettings { it.copy(swipeSensitivity = sens) } },
                label = { Text(sens.label) },
                modifier = Modifier.testTag("swipe_sensitivity_${sens.name.lowercase()}"),
              )
            }
          }
          Text("Swipe Activation Threshold: ${settings.swipeActivationDistanceDp} dp", style = MaterialTheme.typography.bodySmall)
          Slider(
            value = settings.swipeActivationDistanceDp.toFloat(),
            onValueChange = { d -> onUpdateSettings { it.copy(swipeActivationDistanceDp = d.toInt()) } },
            valueRange = 32f..96f,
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
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  AetherGlassCard(modifier = modifier.fillMaxWidth()) {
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
