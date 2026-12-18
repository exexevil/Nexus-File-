package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AccentPalette
import com.example.domain.AudioPlayerTheme
import com.example.domain.AudioVisualizerStyle
import com.example.domain.CardAppearance
import com.example.domain.DoubleTapAction
import com.example.domain.FileDoubleTapBehavior
import com.example.domain.GlobalThemeStyle
import com.example.domain.LayoutMode
import com.example.domain.NavDestinationId
import com.example.domain.NavigationLabelMode
import com.example.domain.NavigationStyle
import com.example.domain.SearchScope
import com.example.domain.SortDirection
import com.example.domain.SortField
import com.example.domain.StartupDestination
import com.example.domain.SwipeFileAction
import com.example.domain.SwipeSensitivity
import com.example.domain.ThumbnailQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.aetherDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "aether_settings"
)

class SettingsDataStore(private val context: Context) {

  private object Keys {
    val LANGUAGE_TAG = stringPreferencesKey("language_tag")
    val STARTUP_DEST = stringPreferencesKey("startup_dest")
    val DEFAULT_LAYOUT = stringPreferencesKey("default_layout")
    val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
    val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
    val PERFORMANCE_MODE = booleanPreferencesKey("performance_mode")

    val PAUSE_SEARCH_HISTORY = booleanPreferencesKey("pause_search_history")
    val SMART_SEARCH = booleanPreferencesKey("smart_search")
    val SEARCH_SCOPE = stringPreferencesKey("search_scope")
    val SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions")

    val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
    val HIDE_SUGGESTIONS = booleanPreferencesKey("hide_suggestions")
    val SORT_FIELD = stringPreferencesKey("sort_field")
    val SORT_DIRECTION = stringPreferencesKey("sort_direction")
    val THUMBNAILS_ENABLED = booleanPreferencesKey("thumbnails_enabled")

    val SCAN_DUPLICATES = booleanPreferencesKey("scan_duplicates")
    val LARGE_FILE_MB = intPreferencesKey("large_file_mb")
    val CONFIRM_CLEAN_DELETE = booleanPreferencesKey("confirm_clean_delete")
    val TRASH_RETENTION_DAYS = intPreferencesKey("trash_retention_days")

    val VIDEO_SPEED = floatPreferencesKey("video_speed")
    val VIDEO_SEEK_GESTURE = booleanPreferencesKey("video_seek_gesture")
    val VIDEO_BRIGHTNESS_GESTURE = booleanPreferencesKey("video_brightness_gesture")
    val VIDEO_VOLUME_GESTURE = booleanPreferencesKey("video_volume_gesture")
    val VIDEO_DOUBLE_TAP = stringPreferencesKey("video_double_tap")
    val VIDEO_AMBIENT_ENABLED = booleanPreferencesKey("video_ambient_enabled")
    val VIDEO_AMBIENT_INTENSITY = floatPreferencesKey("video_ambient_intensity")
    val VIDEO_AUTO_HIDE_SEC = intPreferencesKey("video_auto_hide_sec")
    val VIDEO_PIP_ENABLED = booleanPreferencesKey("video_pip_enabled")
    val VIDEO_SUBTITLES_ENABLED = booleanPreferencesKey("video_subtitles_enabled")

    val AUDIO_THEME = stringPreferencesKey("audio_theme")
    val AUDIO_VISUALIZER_ENABLED = booleanPreferencesKey("audio_visualizer_enabled")
    val AUDIO_VISUALIZER_STYLE = stringPreferencesKey("audio_visualizer_style")
    val AUDIO_SPEED = floatPreferencesKey("audio_speed")
    val AUDIO_PITCH = floatPreferencesKey("audio_pitch")
    val AUDIO_EQ_ENABLED = booleanPreferencesKey("audio_eq_enabled")
    val AUDIO_EQ_PRESET = intPreferencesKey("audio_eq_preset")
    val AUDIO_BASS_BOOST = intPreferencesKey("audio_bass_boost")
    val AUDIO_VIRTUALIZER = intPreferencesKey("audio_virtualizer")
    val AUDIO_GAPLESS = booleanPreferencesKey("audio_gapless")
    val AUDIO_CROSSFADE_MS = intPreferencesKey("audio_crossfade_ms")
    val AUDIO_RESUME = booleanPreferencesKey("audio_resume")
    val AUDIO_SLEEP_MIN = intPreferencesKey("audio_sleep_min")
    val AUDIO_LAST_URI = stringPreferencesKey("audio_last_uri")
    val AUDIO_LAST_POS = longPreferencesKey("audio_last_pos")

    val GLOBAL_THEME = stringPreferencesKey("global_theme")
    val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
    val CARD_APPEARANCE = stringPreferencesKey("card_appearance")
    val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
    val CORNER_RADIUS = intPreferencesKey("corner_radius")
    val ANIMATION_INTENSITY = floatPreferencesKey("animation_intensity")

    val SAFE_PIN_HASH = stringPreferencesKey("safe_pin_hash")
    val SAFE_PIN_SALT = stringPreferencesKey("safe_pin_salt")
    val SAFE_BIOMETRIC = booleanPreferencesKey("safe_biometric")

    val IMAGE_THUMBNAILS_ENABLED = booleanPreferencesKey("image_thumbnails_enabled")
    val VIDEO_THUMBNAILS_ENABLED = booleanPreferencesKey("video_thumbnails_enabled")
    val THUMBNAIL_QUALITY = stringPreferencesKey("thumbnail_quality")

    val FILE_SWIPE_ENABLED = booleanPreferencesKey("file_swipe_enabled")
    val LEFT_SWIPE_ACTION = stringPreferencesKey("left_swipe_action")
    val RIGHT_SWIPE_ACTION = stringPreferencesKey("right_swipe_action")
    val FILE_DOUBLE_TAP = stringPreferencesKey("file_double_tap")
    val LONG_PRESS_SELECT = booleanPreferencesKey("long_press_select")
    val PULL_TO_REFRESH = booleanPreferencesKey("pull_to_refresh")
    val GESTURE_HAPTICS = booleanPreferencesKey("gesture_haptics")
    val SWIPE_SENSITIVITY = stringPreferencesKey("swipe_sensitivity")
    val SWIPE_ACTIVATION_DP = intPreferencesKey("swipe_activation_dp")

    val NAV_STYLE = stringPreferencesKey("nav_style")
    val NAV_ORDER = stringPreferencesKey("nav_order")
    val NAV_VISIBLE = stringPreferencesKey("nav_visible")
    val NAV_LABEL_MODE = stringPreferencesKey("nav_label_mode")
    val NAV_COMPACT = booleanPreferencesKey("nav_compact")
    val NAV_SHOW_BOTTOM = booleanPreferencesKey("nav_show_bottom")
    val NAV_EDGE_DRAWER = booleanPreferencesKey("nav_edge_drawer")
    val NAV_HORIZONTAL_SWIPE = booleanPreferencesKey("nav_horizontal_swipe")
  }

  val settingsFlow: Flow<AppSettings> = context.aetherDataStore.data
    .catch { err ->
      if (err is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
      else throw err
    }
    .map { prefs ->
      AppSettings(
        languageTag = prefs[Keys.LANGUAGE_TAG] ?: "system",
        startupDestination = enumOrDefault(prefs[Keys.STARTUP_DEST], StartupDestination.HOME),
        defaultLayoutMode = enumOrDefault(prefs[Keys.DEFAULT_LAYOUT], LayoutMode.LIST),
        animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
        highContrastLabels = prefs[Keys.HIGH_CONTRAST] ?: false,
        performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,

        pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: false,
        smartSearchEnabled = prefs[Keys.SMART_SEARCH] ?: true,
        searchScope = enumOrDefault(prefs[Keys.SEARCH_SCOPE], SearchScope.ALL_FILES),
        searchSuggestionsEnabled = prefs[Keys.SEARCH_SUGGESTIONS] ?: true,

        showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
        hideAppSuggestions = prefs[Keys.HIDE_SUGGESTIONS] ?: false,
        defaultSortField = enumOrDefault(prefs[Keys.SORT_FIELD], SortField.DATE_MODIFIED),
        defaultSortDirection = enumOrDefault(prefs[Keys.SORT_DIRECTION], SortDirection.DESCENDING),
        thumbnailsEnabled = prefs[Keys.THUMBNAILS_ENABLED] ?: true,

        scanDuplicatesEnabled = prefs[Keys.SCAN_DUPLICATES] ?: true,
        largeFileThresholdMb = prefs[Keys.LARGE_FILE_MB] ?: 50,
        confirmBeforeCleanDelete = prefs[Keys.CONFIRM_CLEAN_DELETE] ?: true,
        trashRetentionDays = prefs[Keys.TRASH_RETENTION_DAYS] ?: 30,

        videoDefaultSpeed = prefs[Keys.VIDEO_SPEED] ?: 1.0f,
        videoSeekGestureEnabled = prefs[Keys.VIDEO_SEEK_GESTURE] ?: true,
        videoBrightnessGestureEnabled = prefs[Keys.VIDEO_BRIGHTNESS_GESTURE] ?: true,
        videoVolumeGestureEnabled = prefs[Keys.VIDEO_VOLUME_GESTURE] ?: true,
        videoDoubleTapAction = enumOrDefault(prefs[Keys.VIDEO_DOUBLE_TAP], DoubleTapAction.SEEK_10S),
        videoAmbientLightEnabled = prefs[Keys.VIDEO_AMBIENT_ENABLED] ?: true,
        videoAmbientLightIntensity = prefs[Keys.VIDEO_AMBIENT_INTENSITY] ?: 0.65f,
        videoAutoHideControlsSec = prefs[Keys.VIDEO_AUTO_HIDE_SEC] ?: 4,
        videoPipEnabled = prefs[Keys.VIDEO_PIP_ENABLED] ?: true,
        videoSubtitlesEnabled = prefs[Keys.VIDEO_SUBTITLES_ENABLED] ?: true,

        audioPlayerTheme = enumOrDefault(prefs[Keys.AUDIO_THEME], AudioPlayerTheme.DARK_GLASS),
        audioVisualizerEnabled = prefs[Keys.AUDIO_VISUALIZER_ENABLED] ?: true,
        audioVisualizerStyle = enumOrDefault(prefs[Keys.AUDIO_VISUALIZER_STYLE], AudioVisualizerStyle.SPECTRUM_BARS),
        audioSpeed = prefs[Keys.AUDIO_SPEED] ?: 1.0f,
        audioPitch = prefs[Keys.AUDIO_PITCH] ?: 1.0f,
        audioEqualizerEnabled = prefs[Keys.AUDIO_EQ_ENABLED] ?: false,
        audioEqualizerPresetIndex = prefs[Keys.AUDIO_EQ_PRESET] ?: 0,
        audioBassBoostStrength = prefs[Keys.AUDIO_BASS_BOOST] ?: 0,
        audioVirtualizerStrength = prefs[Keys.AUDIO_VIRTUALIZER] ?: 0,
        audioGaplessEnabled = prefs[Keys.AUDIO_GAPLESS] ?: true,
        audioCrossfadeMs = prefs[Keys.AUDIO_CROSSFADE_MS] ?: 0,
        audioResumeOnLaunch = prefs[Keys.AUDIO_RESUME] ?: true,
        audioDefaultSleepMinutes = prefs[Keys.AUDIO_SLEEP_MIN] ?: 0,
        audioLastUri = prefs[Keys.AUDIO_LAST_URI],
        audioLastPositionMs = prefs[Keys.AUDIO_LAST_POS] ?: 0L,

        globalThemeStyle = enumOrDefault(prefs[Keys.GLOBAL_THEME], GlobalThemeStyle.DARK),
        accentPalette = enumOrDefault(prefs[Keys.ACCENT_PALETTE], AccentPalette.COBALT),
        cardAppearance = enumOrDefault(prefs[Keys.CARD_APPEARANCE], CardAppearance.GLASS),
        glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 0.72f,
        cornerRadiusDp = prefs[Keys.CORNER_RADIUS] ?: 20,
        animationIntensity = prefs[Keys.ANIMATION_INTENSITY] ?: 1.0f,

        safeFolderPinHash = prefs[Keys.SAFE_PIN_HASH],
        safeFolderPinSalt = prefs[Keys.SAFE_PIN_SALT],
        safeFolderBiometricEnabled = prefs[Keys.SAFE_BIOMETRIC] ?: false,

        imageThumbnailsEnabled = prefs[Keys.IMAGE_THUMBNAILS_ENABLED] ?: true,
        videoThumbnailsEnabled = prefs[Keys.VIDEO_THUMBNAILS_ENABLED] ?: true,
        thumbnailQuality = enumOrDefault(prefs[Keys.THUMBNAIL_QUALITY], ThumbnailQuality.BALANCED),

        fileSwipeGesturesEnabled = prefs[Keys.FILE_SWIPE_ENABLED] ?: true,
        leftSwipeAction = enumOrDefault(prefs[Keys.LEFT_SWIPE_ACTION], SwipeFileAction.INFO),
        rightSwipeAction = enumOrDefault(prefs[Keys.RIGHT_SWIPE_ACTION], SwipeFileAction.STAR),
        fileDoubleTapBehavior = enumOrDefault(prefs[Keys.FILE_DOUBLE_TAP], FileDoubleTapBehavior.DISABLED),
        longPressSelectionEnabled = prefs[Keys.LONG_PRESS_SELECT] ?: true,
        pullToRefreshEnabled = prefs[Keys.PULL_TO_REFRESH] ?: true,
        gestureHapticFeedbackEnabled = prefs[Keys.GESTURE_HAPTICS] ?: true,
        swipeSensitivity = enumOrDefault(prefs[Keys.SWIPE_SENSITIVITY], SwipeSensitivity.BALANCED),
        swipeActivationDistanceDp = (prefs[Keys.SWIPE_ACTIVATION_DP] ?: 56).coerceIn(32, 110),

        navigationStyle = enumOrDefault(prefs[Keys.NAV_STYLE], NavigationStyle.BOTTOM_BAR),
        navigationOrder = parseNavOrder(prefs[Keys.NAV_ORDER]),
        visibleNavDestinations = parseVisibleNavs(prefs[Keys.NAV_VISIBLE]),
        navigationLabelMode = enumOrDefault(prefs[Keys.NAV_LABEL_MODE], NavigationLabelMode.ALWAYS),
        compactNavigationBar = prefs[Keys.NAV_COMPACT] ?: false,
        showBottomNavigation = prefs[Keys.NAV_SHOW_BOTTOM] ?: true,
        edgeSwipeDrawerEnabled = prefs[Keys.NAV_EDGE_DRAWER] ?: true,
        horizontalTabSwipeEnabled = prefs[Keys.NAV_HORIZONTAL_SWIPE] ?: false,
      )
    }

  suspend fun update(block: (AppSettings) -> AppSettings) {
    context.aetherDataStore.edit { prefs ->
      val current = AppSettings(
        languageTag = prefs[Keys.LANGUAGE_TAG] ?: "system",
        startupDestination = enumOrDefault(prefs[Keys.STARTUP_DEST], StartupDestination.HOME),
        defaultLayoutMode = enumOrDefault(prefs[Keys.DEFAULT_LAYOUT], LayoutMode.LIST),
        animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
        highContrastLabels = prefs[Keys.HIGH_CONTRAST] ?: false,
        performanceMode = prefs[Keys.PERFORMANCE_MODE] ?: false,
        pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: false,
        smartSearchEnabled = prefs[Keys.SMART_SEARCH] ?: true,
        searchScope = enumOrDefault(prefs[Keys.SEARCH_SCOPE], SearchScope.ALL_FILES),
        searchSuggestionsEnabled = prefs[Keys.SEARCH_SUGGESTIONS] ?: true,
        showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
        hideAppSuggestions = prefs[Keys.HIDE_SUGGESTIONS] ?: false,
        defaultSortField = enumOrDefault(prefs[Keys.SORT_FIELD], SortField.DATE_MODIFIED),
        defaultSortDirection = enumOrDefault(prefs[Keys.SORT_DIRECTION], SortDirection.DESCENDING),
        thumbnailsEnabled = prefs[Keys.THUMBNAILS_ENABLED] ?: true,
        scanDuplicatesEnabled = prefs[Keys.SCAN_DUPLICATES] ?: true,
        largeFileThresholdMb = prefs[Keys.LARGE_FILE_MB] ?: 50,
        confirmBeforeCleanDelete = prefs[Keys.CONFIRM_CLEAN_DELETE] ?: true,
        trashRetentionDays = prefs[Keys.TRASH_RETENTION_DAYS] ?: 30,
        videoDefaultSpeed = prefs[Keys.VIDEO_SPEED] ?: 1.0f,
        videoSeekGestureEnabled = prefs[Keys.VIDEO_SEEK_GESTURE] ?: true,
        videoBrightnessGestureEnabled = prefs[Keys.VIDEO_BRIGHTNESS_GESTURE] ?: true,
        videoVolumeGestureEnabled = prefs[Keys.VIDEO_VOLUME_GESTURE] ?: true,
        videoDoubleTapAction = enumOrDefault(prefs[Keys.VIDEO_DOUBLE_TAP], DoubleTapAction.SEEK_10S),
        videoAmbientLightEnabled = prefs[Keys.VIDEO_AMBIENT_ENABLED] ?: true,
        videoAmbientLightIntensity = prefs[Keys.VIDEO_AMBIENT_INTENSITY] ?: 0.65f,
        videoAutoHideControlsSec = prefs[Keys.VIDEO_AUTO_HIDE_SEC] ?: 4,
        videoPipEnabled = prefs[Keys.VIDEO_PIP_ENABLED] ?: true,
        videoSubtitlesEnabled = prefs[Keys.VIDEO_SUBTITLES_ENABLED] ?: true,
        audioPlayerTheme = enumOrDefault(prefs[Keys.AUDIO_THEME], AudioPlayerTheme.DARK_GLASS),
        audioVisualizerEnabled = prefs[Keys.AUDIO_VISUALIZER_ENABLED] ?: true,
        audioVisualizerStyle = enumOrDefault(prefs[Keys.AUDIO_VISUALIZER_STYLE], AudioVisualizerStyle.SPECTRUM_BARS),
        audioSpeed = prefs[Keys.AUDIO_SPEED] ?: 1.0f,
        audioPitch = prefs[Keys.AUDIO_PITCH] ?: 1.0f,
        audioEqualizerEnabled = prefs[Keys.AUDIO_EQ_ENABLED] ?: false,
        audioEqualizerPresetIndex = prefs[Keys.AUDIO_EQ_PRESET] ?: 0,
        audioBassBoostStrength = prefs[Keys.AUDIO_BASS_BOOST] ?: 0,
        audioVirtualizerStrength = prefs[Keys.AUDIO_VIRTUALIZER] ?: 0,
        audioGaplessEnabled = prefs[Keys.AUDIO_GAPLESS] ?: true,
        audioCrossfadeMs = prefs[Keys.AUDIO_CROSSFADE_MS] ?: 0,
        audioResumeOnLaunch = prefs[Keys.AUDIO_RESUME] ?: true,
        audioDefaultSleepMinutes = prefs[Keys.AUDIO_SLEEP_MIN] ?: 0,
        audioLastUri = prefs[Keys.AUDIO_LAST_URI],
        audioLastPositionMs = prefs[Keys.AUDIO_LAST_POS] ?: 0L,
        globalThemeStyle = enumOrDefault(prefs[Keys.GLOBAL_THEME], GlobalThemeStyle.DARK),
        accentPalette = enumOrDefault(prefs[Keys.ACCENT_PALETTE], AccentPalette.COBALT),
        cardAppearance = enumOrDefault(prefs[Keys.CARD_APPEARANCE], CardAppearance.GLASS),
        glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 0.72f,
        cornerRadiusDp = prefs[Keys.CORNER_RADIUS] ?: 20,
        animationIntensity = prefs[Keys.ANIMATION_INTENSITY] ?: 1.0f,
        safeFolderPinHash = prefs[Keys.SAFE_PIN_HASH],
        safeFolderPinSalt = prefs[Keys.SAFE_PIN_SALT],
        safeFolderBiometricEnabled = prefs[Keys.SAFE_BIOMETRIC] ?: false,
        imageThumbnailsEnabled = prefs[Keys.IMAGE_THUMBNAILS_ENABLED] ?: true,
        videoThumbnailsEnabled = prefs[Keys.VIDEO_THUMBNAILS_ENABLED] ?: true,
        thumbnailQuality = enumOrDefault(prefs[Keys.THUMBNAIL_QUALITY], ThumbnailQuality.BALANCED),
        fileSwipeGesturesEnabled = prefs[Keys.FILE_SWIPE_ENABLED] ?: true,
        leftSwipeAction = enumOrDefault(prefs[Keys.LEFT_SWIPE_ACTION], SwipeFileAction.INFO),
        rightSwipeAction = enumOrDefault(prefs[Keys.RIGHT_SWIPE_ACTION], SwipeFileAction.STAR),
        fileDoubleTapBehavior = enumOrDefault(prefs[Keys.FILE_DOUBLE_TAP], FileDoubleTapBehavior.DISABLED),
        longPressSelectionEnabled = prefs[Keys.LONG_PRESS_SELECT] ?: true,
        pullToRefreshEnabled = prefs[Keys.PULL_TO_REFRESH] ?: true,
        gestureHapticFeedbackEnabled = prefs[Keys.GESTURE_HAPTICS] ?: true,
        swipeSensitivity = enumOrDefault(prefs[Keys.SWIPE_SENSITIVITY], SwipeSensitivity.BALANCED),
        swipeActivationDistanceDp = (prefs[Keys.SWIPE_ACTIVATION_DP] ?: 56).coerceIn(32, 110),
        navigationStyle = enumOrDefault(prefs[Keys.NAV_STYLE], NavigationStyle.BOTTOM_BAR),
        navigationOrder = parseNavOrder(prefs[Keys.NAV_ORDER]),
        visibleNavDestinations = parseVisibleNavs(prefs[Keys.NAV_VISIBLE]),
        navigationLabelMode = enumOrDefault(prefs[Keys.NAV_LABEL_MODE], NavigationLabelMode.ALWAYS),
        compactNavigationBar = prefs[Keys.NAV_COMPACT] ?: false,
        showBottomNavigation = prefs[Keys.NAV_SHOW_BOTTOM] ?: true,
        edgeSwipeDrawerEnabled = prefs[Keys.NAV_EDGE_DRAWER] ?: true,
        horizontalTabSwipeEnabled = prefs[Keys.NAV_HORIZONTAL_SWIPE] ?: false,
      )
      val next = block(current)
      prefs[Keys.LANGUAGE_TAG] = next.languageTag
      prefs[Keys.STARTUP_DEST] = next.startupDestination.name
      prefs[Keys.DEFAULT_LAYOUT] = next.defaultLayoutMode.name
      prefs[Keys.ANIMATIONS_ENABLED] = next.animationsEnabled
      prefs[Keys.HIGH_CONTRAST] = next.highContrastLabels
      prefs[Keys.PERFORMANCE_MODE] = next.performanceMode
      prefs[Keys.PAUSE_SEARCH_HISTORY] = next.pauseSearchHistory
      prefs[Keys.SMART_SEARCH] = next.smartSearchEnabled
      prefs[Keys.SEARCH_SCOPE] = next.searchScope.name
      prefs[Keys.SEARCH_SUGGESTIONS] = next.searchSuggestionsEnabled
      prefs[Keys.SHOW_HIDDEN] = next.showHiddenFiles
      prefs[Keys.HIDE_SUGGESTIONS] = next.hideAppSuggestions
      prefs[Keys.SORT_FIELD] = next.defaultSortField.name
      prefs[Keys.SORT_DIRECTION] = next.defaultSortDirection.name
      prefs[Keys.THUMBNAILS_ENABLED] = next.thumbnailsEnabled
      prefs[Keys.SCAN_DUPLICATES] = next.scanDuplicatesEnabled
      prefs[Keys.LARGE_FILE_MB] = next.largeFileThresholdMb
      prefs[Keys.CONFIRM_CLEAN_DELETE] = next.confirmBeforeCleanDelete
      prefs[Keys.TRASH_RETENTION_DAYS] = next.trashRetentionDays
      prefs[Keys.VIDEO_SPEED] = next.videoDefaultSpeed
      prefs[Keys.VIDEO_SEEK_GESTURE] = next.videoSeekGestureEnabled
      prefs[Keys.VIDEO_BRIGHTNESS_GESTURE] = next.videoBrightnessGestureEnabled
      prefs[Keys.VIDEO_VOLUME_GESTURE] = next.videoVolumeGestureEnabled
      prefs[Keys.VIDEO_DOUBLE_TAP] = next.videoDoubleTapAction.name
      prefs[Keys.VIDEO_AMBIENT_ENABLED] = next.videoAmbientLightEnabled
      prefs[Keys.VIDEO_AMBIENT_INTENSITY] = next.videoAmbientLightIntensity
      prefs[Keys.VIDEO_AUTO_HIDE_SEC] = next.videoAutoHideControlsSec
      prefs[Keys.VIDEO_PIP_ENABLED] = next.videoPipEnabled
      prefs[Keys.VIDEO_SUBTITLES_ENABLED] = next.videoSubtitlesEnabled
      prefs[Keys.AUDIO_THEME] = next.audioPlayerTheme.name
      prefs[Keys.AUDIO_VISUALIZER_ENABLED] = next.audioVisualizerEnabled
      prefs[Keys.AUDIO_VISUALIZER_STYLE] = next.audioVisualizerStyle.name
      prefs[Keys.AUDIO_SPEED] = next.audioSpeed
      prefs[Keys.AUDIO_PITCH] = next.audioPitch
      prefs[Keys.AUDIO_EQ_ENABLED] = next.audioEqualizerEnabled
      prefs[Keys.AUDIO_EQ_PRESET] = next.audioEqualizerPresetIndex
      prefs[Keys.AUDIO_BASS_BOOST] = next.audioBassBoostStrength
      prefs[Keys.AUDIO_VIRTUALIZER] = next.audioVirtualizerStrength
      prefs[Keys.AUDIO_GAPLESS] = next.audioGaplessEnabled
      prefs[Keys.AUDIO_CROSSFADE_MS] = next.audioCrossfadeMs
      prefs[Keys.AUDIO_RESUME] = next.audioResumeOnLaunch
      prefs[Keys.AUDIO_SLEEP_MIN] = next.audioDefaultSleepMinutes
      if (next.audioLastUri != null) prefs[Keys.AUDIO_LAST_URI] = next.audioLastUri else prefs.remove(Keys.AUDIO_LAST_URI)
      prefs[Keys.AUDIO_LAST_POS] = next.audioLastPositionMs
      prefs[Keys.GLOBAL_THEME] = next.globalThemeStyle.name
      prefs[Keys.ACCENT_PALETTE] = next.accentPalette.name
      prefs[Keys.CARD_APPEARANCE] = next.cardAppearance.name
      prefs[Keys.GLASS_INTENSITY] = next.glassIntensity
      prefs[Keys.CORNER_RADIUS] = next.cornerRadiusDp
      prefs[Keys.ANIMATION_INTENSITY] = next.animationIntensity
      if (next.safeFolderPinHash != null) prefs[Keys.SAFE_PIN_HASH] = next.safeFolderPinHash else prefs.remove(Keys.SAFE_PIN_HASH)
      if (next.safeFolderPinSalt != null) prefs[Keys.SAFE_PIN_SALT] = next.safeFolderPinSalt else prefs.remove(Keys.SAFE_PIN_SALT)
      prefs[Keys.SAFE_BIOMETRIC] = next.safeFolderBiometricEnabled

      prefs[Keys.IMAGE_THUMBNAILS_ENABLED] = next.imageThumbnailsEnabled
      prefs[Keys.VIDEO_THUMBNAILS_ENABLED] = next.videoThumbnailsEnabled
      prefs[Keys.THUMBNAIL_QUALITY] = next.thumbnailQuality.name
      prefs[Keys.FILE_SWIPE_ENABLED] = next.fileSwipeGesturesEnabled
      prefs[Keys.LEFT_SWIPE_ACTION] = next.leftSwipeAction.name
      prefs[Keys.RIGHT_SWIPE_ACTION] = next.rightSwipeAction.name
      prefs[Keys.FILE_DOUBLE_TAP] = next.fileDoubleTapBehavior.name
      prefs[Keys.LONG_PRESS_SELECT] = next.longPressSelectionEnabled
      prefs[Keys.PULL_TO_REFRESH] = next.pullToRefreshEnabled
      prefs[Keys.GESTURE_HAPTICS] = next.gestureHapticFeedbackEnabled
      prefs[Keys.SWIPE_SENSITIVITY] = next.swipeSensitivity.name
      prefs[Keys.SWIPE_ACTIVATION_DP] = next.swipeActivationDistanceDp.coerceIn(32, 110)
      prefs[Keys.NAV_STYLE] = next.navigationStyle.name
      prefs[Keys.NAV_ORDER] = normalizeNavOrder(next.navigationOrder).joinToString(",") { it.name }
      prefs[Keys.NAV_VISIBLE] = next.visibleNavDestinations.joinToString(",") { it.name }
      prefs[Keys.NAV_LABEL_MODE] = next.navigationLabelMode.name
      prefs[Keys.NAV_COMPACT] = next.compactNavigationBar
      prefs[Keys.NAV_SHOW_BOTTOM] = next.showBottomNavigation
      prefs[Keys.NAV_EDGE_DRAWER] = next.edgeSwipeDrawerEnabled
      prefs[Keys.NAV_HORIZONTAL_SWIPE] = next.horizontalTabSwipeEnabled
    }
  }

  private fun parseNavOrder(raw: String?): List<NavDestinationId> {
    if (raw.isNullOrBlank()) return NavDestinationId.DEFAULT_ORDER
    val parsed = raw.split(",")
      .mapNotNull { token -> runCatching { enumValueOf<NavDestinationId>(token.trim()) }.getOrNull() }
    return normalizeNavOrder(parsed)
  }

  private fun normalizeNavOrder(input: List<NavDestinationId>): List<NavDestinationId> {
    val distinct = input.distinct()
    val missing = NavDestinationId.DEFAULT_ORDER.filter { it !in distinct }
    return distinct + missing
  }

  private fun parseVisibleNavs(raw: String?): Set<NavDestinationId> {
    if (raw == null) return NavDestinationId.DEFAULT_VISIBLE
    if (raw.isBlank()) return emptySet()
    val parsed = raw.split(",")
      .mapNotNull { token -> runCatching { enumValueOf<NavDestinationId>(token.trim()) }.getOrNull() }
      .toSet()
    return parsed
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw == null) return default
    return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
  }
}
