package com.example.domain

import androidx.compose.runtime.Immutable

enum class FileCategory(val label: String) {
  DOWNLOADS("Downloads"),
  IMAGES("Images"),
  VIDEOS("Videos"),
  AUDIO("Audio"),
  DOCUMENTS("Documents"),
  APPS("Apps"),
  FOLDERS("Folders"),
  OTHER("Other"),
}

enum class SortField(val label: String) {
  NAME("Name"),
  DATE_MODIFIED("Date modified"),
  SIZE("Size"),
  TYPE("Type"),
}

enum class SortDirection {
  ASCENDING,
  DESCENDING,
}

@Immutable
data class SortSpec(
  val field: SortField = SortField.DATE_MODIFIED,
  val direction: SortDirection = SortDirection.DESCENDING,
)

enum class LayoutMode {
  LIST,
  GRID,
}

@Immutable
data class FileItem(
  val uriString: String,
  val name: String,
  val extension: String,
  val mimeType: String,
  val category: FileCategory,
  val sizeBytes: Long,
  val dateModifiedMillis: Long,
  val relativePath: String,
  val bucketName: String = "",
  val isDirectory: Boolean = false,
  val isHidden: Boolean = false,
  val durationMs: Long = 0L,
  val width: Int = 0,
  val height: Int = 0,
  val artist: String? = null,
  val album: String? = null,
  val albumId: Long = 0L,
  val isMediaStoreItem: Boolean = true,
  val providerAuthority: String? = null,
  val contentHash: String? = null,
)

@Immutable
data class StorageVolumeInfo(
  val id: String,
  val label: String,
  val rootUriString: String,
  val totalBytes: Long,
  val freeBytes: Long,
  val usedBytes: Long,
  val isRemovable: Boolean,
  val isUsb: Boolean,
  val requiresSafAuthorization: Boolean,
  val hasPersistedPermission: Boolean,
)

@Immutable
data class CategorySummary(
  val category: FileCategory,
  val itemCount: Int,
  val totalBytes: Long,
)

@Immutable
data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
  val versionName: String,
  val versionCode: Long,
  val categoryLabel: String,
  val apkSizeBytes: Long,
  val isSystemApp: Boolean,
  val lastUpdateTime: Long,
)

@Immutable
data class DuplicateGroup(
  val sha256: String,
  val sizeBytes: Long,
  val files: List<FileItem>,
) {
  val wastedBytes: Long
    get() = if (files.size > 1) sizeBytes * (files.size - 1) else 0L
}

enum class CleanCategoryType {
  DUPLICATES,
  LARGE_FILES,
  OLD_DOWNLOADS,
  SCREENSHOTS,
  APP_TEMP_CACHE,
}

@Immutable
data class CleanRecommendation(
  val type: CleanCategoryType,
  val title: String,
  val subtitle: String,
  val files: List<FileItem>,
  val duplicateGroups: List<DuplicateGroup> = emptyList(),
  val totalReclaimableBytes: Long,
)

enum class FileOpType {
  COPY,
  MOVE,
  DELETE,
  RENAME,
  CREATE_FOLDER,
  TRASH,
  RESTORE,
}

enum class OperationStatus {
  PENDING,
  RUNNING,
  CONFLICT,
  COMPLETED,
  FAILED,
  CANCELLED,
}

enum class ConflictChoice {
  RENAME_INCOMING,
  CHOOSE_OTHER_DESTINATION,
  CANCEL,
}

@Immutable
data class OperationProgress(
  val id: String,
  val type: FileOpType,
  val sourceUri: String,
  val destinationUri: String?,
  val currentFileName: String,
  val processedBytes: Long = 0L,
  val totalBytes: Long = 0L,
  val processedCount: Int = 0,
  val totalCount: Int = 1,
  val status: OperationStatus = OperationStatus.PENDING,
  val errorMessage: String? = null,
  val conflictFileName: String? = null,
)

enum class GlobalThemeStyle(val label: String) {
  DARK("Dark"),
  AMOLED("AMOLED"),
  GRAPHITE("Graphite"),
}

enum class AccentPalette(val label: String) {
  COBALT("Cobalt Blue"),
  CYAN("Electric Cyan"),
  EMERALD("Jade Emerald"),
  AMBER("Warm Amber"),
  VIOLET("Prism Violet"),
}

enum class CardAppearance(val label: String) {
  GLASS("Frosted Glass"),
  SOLID("Elevated Solid"),
  OUTLINED("Crisp Border"),
}

enum class AudioPlayerTheme(val label: String) {
  DARK_GLASS("Dark Glass"),
  AMOLED("AMOLED"),
  MINIMAL("Minimal"),
  ARTWORK_FOCUS("Artwork Focus"),
  NEON_GLASS("Neon Glass"),
  WAVE("Wave"),
}

enum class AudioVisualizerStyle(val label: String) {
  SPECTRUM_BARS("Spectrum Bars"),
  WAVEFORM("Waveform"),
  CIRCULAR_SPECTRUM("Circular Spectrum"),
  SUBTLE_PULSE("Subtle Pulse"),
}

enum class VideoAspectMode(val label: String) {
  FIT("Fit"),
  FILL("Fill"),
  CROP("Crop"),
  ZOOM("Zoom"),
}

enum class DoubleTapAction(val label: String) {
  SEEK_10S("Seek 10s"),
  PLAY_PAUSE("Play / Pause"),
  NONE("Disabled"),
}

enum class StartupDestination(val label: String) {
  HOME("Home"),
  BROWSE("Storage Browser"),
  CLEAN("Clean"),
}

enum class SearchScope(val label: String) {
  ALL_FILES("All accessible files"),
  MEDIA_ONLY("Media only"),
  DOCUMENTS_ONLY("Documents & Downloads"),
}

@Immutable
data class AudioTrack(
  val uriString: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val albumId: Long = 0L,
  val mimeType: String = "audio/*",
  val sizeBytes: Long = 0L,
)

enum class RepeatModeState {
  OFF,
  ONE,
  ALL,
}

enum class ThumbnailQuality(val label: String, val maxPx: Int) {
  COMPACT("Compact (160px)", 160),
  BALANCED("Balanced (320px)", 320),
  HIGH("High (512px)", 512),
}

enum class SwipeFileAction(val label: String) {
  STAR("Star"),
  SHARE("Share"),
  RENAME("Rename"),
  COPY("Copy"),
  MOVE("Move"),
  INFO("Info"),
  TRASH("Trash"),
  NONE("None"),
}

enum class FileDoubleTapBehavior(val label: String) {
  DISABLED("Disabled"),
  OPEN("Open"),
  SELECT("Select"),
  INFO("Info"),
}

enum class SwipeSensitivity(val label: String, val triggerRatio: Float) {
  LOW("Low", 1.35f),
  BALANCED("Balanced", 1.0f),
  HIGH("High", 0.72f),
}

enum class NavigationStyle(val label: String) {
  BOTTOM_BAR("Bottom Bar"),
  NAV_RAIL("Navigation Rail"),
  DRAWER_ONLY("Drawer Focused"),
}

enum class NavigationLabelMode(val label: String) {
  ALWAYS("Always"),
  SELECTED_ONLY("Selected only"),
  HIDDEN("Hidden"),
}

enum class NavDestinationId(val label: String) {
  CLEAN("Clean"),
  BROWSE("Browse"),
  SAFE_FOLDER("Safe"),
  COLLECTIONS("Collections"),
  STARRED("Starred"),
  TRASH("Trash"),
  SETTINGS("Settings");

  companion object {
    val DEFAULT_ORDER: List<NavDestinationId> = listOf(
      CLEAN,
      BROWSE,
      SAFE_FOLDER,
      COLLECTIONS,
      STARRED,
      TRASH,
      SETTINGS,
    )

    val DEFAULT_VISIBLE: Set<NavDestinationId> = setOf(
      CLEAN,
      BROWSE,
      SAFE_FOLDER,
      SETTINGS,
    )
  }
}

