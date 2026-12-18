package com.example.data.preferences

import androidx.compose.runtime.Immutable
import com.example.domain.AccentPalette
import com.example.domain.AudioPlayerTheme
import com.example.domain.AudioVisualizerStyle
import com.example.domain.CardAppearance
import com.example.domain.DoubleTapAction
import com.example.domain.GlobalThemeStyle
import com.example.domain.LayoutMode
import com.example.domain.SearchScope
import com.example.domain.SortDirection
import com.example.domain.SortField
import com.example.domain.StartupDestination
import com.example.domain.VideoAspectMode

@Immutable
data class AppSettings(
  // General
  val languageTag: String = "system",
  val startupDestination: StartupDestination = StartupDestination.HOME,
  val defaultLayoutMode: LayoutMode = LayoutMode.LIST,
  val animationsEnabled: Boolean = true,
  val highContrastLabels: Boolean = false,
  val performanceMode: Boolean = false,

  // Search
  val pauseSearchHistory: Boolean = false,
  val smartSearchEnabled: Boolean = true,
  val searchScope: SearchScope = SearchScope.ALL_FILES,
  val searchSuggestionsEnabled: Boolean = true,

  // Browse
  val showHiddenFiles: Boolean = false,
  val hideAppSuggestions: Boolean = false,
  val defaultSortField: SortField = SortField.DATE_MODIFIED,
  val defaultSortDirection: SortDirection = SortDirection.DESCENDING,
  val thumbnailsEnabled: Boolean = true,

  // Clean
  val scanDuplicatesEnabled: Boolean = true,
  val largeFileThresholdMb: Int = 50,
  val confirmBeforeCleanDelete: Boolean = true,

  // Trash
  val trashRetentionDays: Int = 30,

  // Video Player
  val videoDefaultSpeed: Float = 1.0f,
  val videoSeekGestureEnabled: Boolean = true,
  val videoBrightnessGestureEnabled: Boolean = true,
  val videoVolumeGestureEnabled: Boolean = true,
  val videoDoubleTapAction: DoubleTapAction = DoubleTapAction.SEEK_10S,
  val videoAmbientLightEnabled: Boolean = true,
  val videoAmbientLightIntensity: Float = 0.65f,
  val videoAutoHideControlsSec: Int = 4,
  val videoPipEnabled: Boolean = true,
  val videoSubtitlesEnabled: Boolean = true,

  // Audio Player (independent theme + playback preferences)
  val audioPlayerTheme: AudioPlayerTheme = AudioPlayerTheme.DARK_GLASS,
  val audioVisualizerEnabled: Boolean = true,
  val audioVisualizerStyle: AudioVisualizerStyle = AudioVisualizerStyle.SPECTRUM_BARS,
  val audioSpeed: Float = 1.0f,
  val audioPitch: Float = 1.0f,
  val audioEqualizerEnabled: Boolean = false,
  val audioEqualizerPresetIndex: Int = 0,
  val audioBassBoostStrength: Int = 0,
  val audioVirtualizerStrength: Int = 0,
  val audioGaplessEnabled: Boolean = true,
  val audioCrossfadeMs: Int = 0,
  val audioResumeOnLaunch: Boolean = true,
  val audioDefaultSleepMinutes: Int = 0,
  val audioLastUri: String? = null,
  val audioLastPositionMs: Long = 0L,

  // Global Appearance
  val globalThemeStyle: GlobalThemeStyle = GlobalThemeStyle.DARK,
  val accentPalette: AccentPalette = AccentPalette.COBALT,
  val cardAppearance: CardAppearance = CardAppearance.GLASS,
  val glassIntensity: Float = 0.72f,
  val cornerRadiusDp: Int = 20,
  val animationIntensity: Float = 1.0f,

  // Safe Folder (salted PBKDF2 hash; never stores plaintext PIN or encryption key)
  val safeFolderPinHash: String? = null,
  val safeFolderPinSalt: String? = null,
  val safeFolderBiometricEnabled: Boolean = false,
)
