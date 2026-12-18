package com.example.feature.categories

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.core.ui.EmptyStateView
import com.example.core.ui.FileGridCard
import com.example.core.ui.FileListRow
import com.example.core.ui.SelectionTopBar
import com.example.core.ui.SortMenuSheet
import com.example.core.ui.TextInputDialog
import com.example.data.preferences.AppSettings
import com.example.database.AudioFavoriteEntity
import com.example.database.AudioPlaylistEntity
import com.example.database.AudioRecentEntity
import com.example.database.VideoPlaybackEntity
import com.example.database.VideoPlaylistEntity
import com.example.domain.AudioTrack
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileDoubleTapBehavior
import com.example.domain.FileItem
import com.example.domain.FileSorter
import com.example.domain.FormatUtils
import com.example.domain.LayoutMode
import com.example.domain.SearchFilterEngine
import com.example.domain.SortSpec
import com.example.domain.SwipeFileAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryLibraryScreen(
  category: FileCategory,
  allFiles: List<FileItem>,
  thumbnailsEnabled: Boolean,
  defaultLayoutMode: LayoutMode,
  defaultSortSpec: SortSpec,
  starredUris: Set<String>,
  videoContinueWatching: List<VideoPlaybackEntity>,
  videoFavorites: List<VideoPlaybackEntity>,
  videoHistory: List<VideoPlaybackEntity>,
  videoPlaylists: List<VideoPlaylistEntity>,
  audioFavorites: List<AudioFavoriteEntity>,
  audioRecent: List<AudioRecentEntity>,
  audioPlaylists: List<AudioPlaylistEntity>,
  audioQueue: List<AudioTrack>,
  onBack: () -> Unit,
  onOpenFile: (FileItem, List<FileItem>) -> Unit,
  onShareFiles: (List<FileItem>) -> Unit,
  onRenameFile: (FileItem) -> Unit,
  onMoveOrCopyFiles: (List<FileItem>) -> Unit,
  onDeleteFiles: (List<FileItem>) -> Unit,
  onToggleStarFile: (FileItem) -> Unit,
  onMoveToSafeFolder: (FileItem) -> Unit,
  onShowInfo: (FileItem) -> Unit,
  onPlayAudioQueue: (List<AudioTrack>, Int) -> Unit,
  onCreateVideoPlaylist: (String) -> Unit,
  onCreateAudioPlaylist: (String) -> Unit,
  onClearVideoHistory: () -> Unit,
  settings: AppSettings = AppSettings(),
) {
  val tokens = LocalAetherTokens.current
  var layoutMode by remember(category, defaultLayoutMode) {
    mutableStateOf(if (category == FileCategory.IMAGES) LayoutMode.GRID else defaultLayoutMode)
  }
  var sortSpec by remember(category, defaultSortSpec) { mutableStateOf(defaultSortSpec) }
  var filterQuery by remember { mutableStateOf("") }
  var selectedUris by remember { mutableStateOf(emptySet<String>()) }
  var showSortSheet by remember { mutableStateOf(false) }
  var activeSubTab by remember(category) { mutableIntStateOf(0) }
  var showCreatePlaylistDialog by remember { mutableStateOf(false) }
  var activeSwipedUri by remember(category, activeSubTab) { mutableStateOf<String?>(null) }

  val baseItems = remember(category, allFiles) {
    when (category) {
      FileCategory.DOWNLOADS -> allFiles.filter {
        FileCategorizer.isDownloadPath(it.relativePath) || it.category == FileCategory.DOWNLOADS
      }
      else -> allFiles.filter { it.category == category }
    }
  }

  val filteredAndSorted = remember(baseItems, filterQuery, sortSpec) {
    val filtered = SearchFilterEngine.filter(baseItems, filterQuery, showHidden = true)
    FileSorter.sort(filtered, sortSpec, foldersFirst = false)
  }

  val selectedItems = remember(filteredAndSorted, selectedUris) {
    filteredAndSorted.filter { it.uriString in selectedUris }
  }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      if (selectedUris.isNotEmpty()) {
        SelectionTopBar(
          selectedCount = selectedUris.size,
          onClearSelection = { selectedUris = emptySet() },
          onSelectAll = {
            selectedUris = if (selectedUris.size == filteredAndSorted.size && filteredAndSorted.isNotEmpty()) {
              emptySet()
            } else {
              filteredAndSorted.map { it.uriString }.toSet()
            }
          },
          onShare = { onShareFiles(selectedItems) },
          onDelete = { onDeleteFiles(selectedItems) },
          onCopyOrMove = { onMoveOrCopyFiles(selectedItems) },
        )
      } else {
        TopAppBar(
          title = {
            Column {
              Text(category.label, style = MaterialTheme.typography.titleMedium)
              Text(
                text = "${filteredAndSorted.size} items · ${FormatUtils.formatBytes(filteredAndSorted.sumOf { it.sizeBytes })}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
              )
            }
          },
          navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("category_back_button")) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
          actions = {
            if (category == FileCategory.VIDEOS || category == FileCategory.AUDIO) {
              IconButton(onClick = { showCreatePlaylistDialog = true }) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Create playlist")
              }
            }
            IconButton(onClick = {
              layoutMode = if (layoutMode == LayoutMode.LIST) LayoutMode.GRID else LayoutMode.LIST
            }) {
              Icon(
                imageVector = if (layoutMode == LayoutMode.LIST) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                contentDescription = "Toggle grid or list",
              )
            }
            IconButton(onClick = { showSortSheet = true }) {
              Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
        )
      }
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("category_screen_${category.name.lowercase()}"),
    ) {
      OutlinedTextField(
        value = filterQuery,
        onValueChange = { filterQuery = it },
        placeholder = { Text("Search ${category.label.lowercase()}…") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
      )

      // Video or Audio specialized collection tabs
      if (category == FileCategory.VIDEOS) {
        val tabs = listOf("All Videos", "Continue Watching", "Favorites", "Watch History", "Playlists", "Folders")
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(tabs.indices.toList()) { idx ->
            FilterChip(
              selected = activeSubTab == idx,
              onClick = { activeSubTab = idx },
              label = { Text(tabs[idx]) },
            )
          }
        }
      } else if (category == FileCategory.AUDIO) {
        val tabs = listOf("All Tracks", "Favorites", "Recently Played", "Playlists", "Queue")
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(tabs.indices.toList()) { idx ->
            FilterChip(
              selected = activeSubTab == idx,
              onClick = { activeSubTab = idx },
              label = { Text(tabs[idx]) },
            )
          }
        }
      }

      when {
        category == FileCategory.VIDEOS && activeSubTab == 1 -> {
          VideoCollectionList(
            title = "Continue Watching",
            entries = videoContinueWatching,
            emptySubtitle = "Videos you pause mid-playback appear here with saved progress.",
            onOpenUri = { uri, title ->
              val found = filteredAndSorted.firstOrNull { it.uriString == uri }
                ?: FileItem(uri, title, "", "video/*", FileCategory.VIDEOS, 0L, 0L, "")
              onOpenFile(found, filteredAndSorted)
            },
          )
        }
        category == FileCategory.VIDEOS && activeSubTab == 2 -> {
          VideoCollectionList(
            title = "Favorite Videos",
            entries = videoFavorites,
            emptySubtitle = "Tap the heart icon inside the video player to save favorites.",
            onOpenUri = { uri, title ->
              val found = filteredAndSorted.firstOrNull { it.uriString == uri }
                ?: FileItem(uri, title, "", "video/*", FileCategory.VIDEOS, 0L, 0L, "")
              onOpenFile(found, filteredAndSorted)
            },
          )
        }
        category == FileCategory.VIDEOS && activeSubTab == 3 -> {
          Column(modifier = Modifier.fillMaxSize()) {
            if (videoHistory.isNotEmpty()) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(onClick = onClearVideoHistory) {
                  Icon(Icons.Default.DeleteSweep, contentDescription = null)
                  Text("Clear Watch History", modifier = Modifier.padding(start = 6.dp))
                }
              }
            }
            VideoCollectionList(
              title = "Watch History",
              entries = videoHistory,
              emptySubtitle = "Played videos are recorded here without modifying your original files.",
              onOpenUri = { uri, title ->
                val found = filteredAndSorted.firstOrNull { it.uriString == uri }
                  ?: FileItem(uri, title, "", "video/*", FileCategory.VIDEOS, 0L, 0L, "")
                onOpenFile(found, filteredAndSorted)
              },
            )
          }
        }
        category == FileCategory.VIDEOS && activeSubTab == 4 -> {
          PlaylistNamesList(
            names = videoPlaylists.map { it.name },
            emptyText = "Create a video playlist using the + button above.",
          )
        }
        category == FileCategory.VIDEOS && activeSubTab == 5 -> {
          val folderGroups = filteredAndSorted.groupBy { it.bucketName.ifBlank { it.relativePath }.ifBlank { "Device" } }
          LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(folderGroups.entries.toList(), key = { it.key }) { (folder, vids) ->
              AetherGlassCard(
                onClick = { onOpenFile(vids.first(), vids) },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Default.FolderOpen, contentDescription = null, tint = tokens.primaryAccent)
                  Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(folder, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                    Text("${vids.size} videos · ${FormatUtils.formatBytes(vids.sumOf { it.sizeBytes })}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                  }
                }
              }
            }
          }
        }
        category == FileCategory.AUDIO && activeSubTab == 1 -> {
          val tracks = audioFavorites.map {
            AudioTrack(it.uriString, it.title, it.artist, it.album, it.durationMs, it.albumId)
          }
          AudioTracksSimpleList(
            tracks = tracks,
            emptySubtitle = "Mark tracks as favorite inside the audio player.",
            onPlayIndex = { idx -> onPlayAudioQueue(tracks, idx) },
          )
        }
        category == FileCategory.AUDIO && activeSubTab == 2 -> {
          val tracks = audioRecent.map {
            AudioTrack(it.uriString, it.title, it.artist, it.album, it.durationMs, it.albumId)
          }
          AudioTracksSimpleList(
            tracks = tracks,
            emptySubtitle = "Tracks you play appear here automatically.",
            onPlayIndex = { idx -> onPlayAudioQueue(tracks, idx) },
          )
        }
        category == FileCategory.AUDIO && activeSubTab == 3 -> {
          PlaylistNamesList(
            names = audioPlaylists.map { it.name },
            emptyText = "Create an audio playlist using the + button above.",
          )
        }
        category == FileCategory.AUDIO && activeSubTab == 4 -> {
          AudioTracksSimpleList(
            tracks = audioQueue,
            emptySubtitle = "Start playing any audio track to build an active playback queue.",
            onPlayIndex = { idx -> onPlayAudioQueue(audioQueue, idx) },
          )
        }
        filteredAndSorted.isEmpty() -> {
          EmptyStateView(
            icon = Icons.Default.FolderOpen,
            title = "No ${category.label.lowercase()} found",
            subtitle = "Files matching ${category.label} on accessible device storage will appear here.",
          )
        }
        category == FileCategory.IMAGES && layoutMode == LayoutMode.GRID -> {
          val grouped = remember(filteredAndSorted) {
            filteredAndSorted.groupBy { FormatUtils.formatDate(it.dateModifiedMillis) }
          }
          LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            grouped.forEach { (dateLabel, groupItems) ->
              item(key = "hdr_$dateLabel") {
                Text(
                  text = dateLabel,
                  style = MaterialTheme.typography.titleSmall,
                  color = tokens.textSecondary,
                  modifier = Modifier.padding(horizontal = 4.dp),
                )
              }
              val rows = groupItems.chunked(3)
              items(rows) { row ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  row.forEach { item ->
                    FileGridCard(
                      item = item,
                      thumbnailsEnabled = thumbnailsEnabled,
                      imageThumbnailsEnabled = settings.imageThumbnailsEnabled,
                      videoThumbnailsEnabled = settings.videoThumbnailsEnabled,
                      thumbnailQuality = settings.thumbnailQuality,
                      isSelected = item.uriString in selectedUris,
                      onClick = {
                        if (selectedUris.isNotEmpty()) {
                          selectedUris = toggleUri(selectedUris, item.uriString)
                        } else {
                          onOpenFile(item, filteredAndSorted)
                        }
                      },
                      onLongClick = { selectedUris = toggleUri(selectedUris, item.uriString) },
                      longPressSelectionEnabled = settings.longPressSelectionEnabled,
                      onMoreClick = { selectedUris = toggleUri(selectedUris, item.uriString) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  if (row.size < 3) {
                    repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                  }
                }
              }
            }
          }
        }
        layoutMode == LayoutMode.GRID -> {
          LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 154.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(filteredAndSorted, key = { it.uriString }) { item ->
              FileGridCard(
                item = item,
                thumbnailsEnabled = thumbnailsEnabled,
                imageThumbnailsEnabled = settings.imageThumbnailsEnabled,
                videoThumbnailsEnabled = settings.videoThumbnailsEnabled,
                thumbnailQuality = settings.thumbnailQuality,
                isSelected = item.uriString in selectedUris,
                onClick = {
                  if (selectedUris.isNotEmpty()) selectedUris = toggleUri(selectedUris, item.uriString)
                  else onOpenFile(item, filteredAndSorted)
                },
                onLongClick = { selectedUris = toggleUri(selectedUris, item.uriString) },
                longPressSelectionEnabled = settings.longPressSelectionEnabled,
                onMoreClick = { selectedUris = toggleUri(selectedUris, item.uriString) },
              )
            }
          }
        }
        else -> {
          LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(filteredAndSorted, key = { it.uriString }) { item ->
              FileListRow(
                item = item,
                thumbnailsEnabled = thumbnailsEnabled,
                imageThumbnailsEnabled = settings.imageThumbnailsEnabled,
                videoThumbnailsEnabled = settings.videoThumbnailsEnabled,
                thumbnailQuality = settings.thumbnailQuality,
                isSelected = item.uriString in selectedUris,
                selectionMode = selectedUris.isNotEmpty(),
                isStarred = item.uriString in starredUris,
                onClick = {
                  if (selectedUris.isNotEmpty()) selectedUris = toggleUri(selectedUris, item.uriString)
                  else onOpenFile(item, filteredAndSorted)
                },
                onLongClick = { selectedUris = toggleUri(selectedUris, item.uriString) },
                onOpen = { onOpenFile(item, filteredAndSorted) },
                onShare = { onShareFiles(listOf(item)) },
                onRename = { onRenameFile(item) },
                onMoveOrCopy = { onMoveOrCopyFiles(listOf(item)) },
                onStarToggle = { onToggleStarFile(item) },
                onMoveToSafeFolder = { onMoveToSafeFolder(item) },
                onTrashOrDelete = { onDeleteFiles(listOf(item)) },
                onInfo = { onShowInfo(item) },
                longPressSelectionEnabled = settings.longPressSelectionEnabled,
                doubleTapBehavior = settings.fileDoubleTapBehavior,
                onDoubleTap = {
                  when (settings.fileDoubleTapBehavior) {
                    FileDoubleTapBehavior.OPEN -> onOpenFile(item, filteredAndSorted)
                    FileDoubleTapBehavior.SELECT -> selectedUris = toggleUri(selectedUris, item.uriString)
                    FileDoubleTapBehavior.INFO -> onShowInfo(item)
                    FileDoubleTapBehavior.DISABLED -> Unit
                  }
                },
                swipeGesturesEnabled = settings.fileSwipeGesturesEnabled,
                leftSwipeAction = settings.leftSwipeAction,
                rightSwipeAction = settings.rightSwipeAction,
                swipeSensitivity = settings.swipeSensitivity,
                swipeActivationDistanceDp = settings.swipeActivationDistanceDp,
                gestureHapticFeedbackEnabled = settings.gestureHapticFeedbackEnabled,
                activeSwipedUri = activeSwipedUri,
                onSwipeRevealChanged = { activeSwipedUri = it },
                onSwipeAction = { action ->
                  when (action) {
                    SwipeFileAction.STAR -> onToggleStarFile(item)
                    SwipeFileAction.SHARE -> onShareFiles(listOf(item))
                    SwipeFileAction.RENAME -> onRenameFile(item)
                    SwipeFileAction.COPY, SwipeFileAction.MOVE -> onMoveOrCopyFiles(listOf(item))
                    SwipeFileAction.INFO -> onShowInfo(item)
                    SwipeFileAction.TRASH -> onDeleteFiles(listOf(item))
                    SwipeFileAction.NONE -> Unit
                  }
                },
              )
            }
          }
        }
      }
    }
  }

  if (showSortSheet) {
    SortMenuSheet(
      currentSort = sortSpec,
      onSelect = { sortSpec = it },
      onDismiss = { showSortSheet = false },
    )
  }

  if (showCreatePlaylistDialog) {
    TextInputDialog(
      title = "New Playlist",
      initialValue = "",
      label = "Playlist name",
      confirmLabel = "Create",
      onConfirm = { name ->
        showCreatePlaylistDialog = false
        if (category == FileCategory.VIDEOS) onCreateVideoPlaylist(name)
        else onCreateAudioPlaylist(name)
      },
      onDismiss = { showCreatePlaylistDialog = false },
    )
  }
}

@Composable
private fun VideoCollectionList(
  title: String,
  entries: List<VideoPlaybackEntity>,
  emptySubtitle: String,
  onOpenUri: (String, String) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  if (entries.isEmpty()) {
    EmptyStateView(icon = Icons.Default.VideoLibrary, title = "No $title", subtitle = emptySubtitle)
    return
  }
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    items(entries, key = { it.uriString }) { entry ->
      val ratio = if (entry.durationMs > 0L) (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
      AetherGlassCard(
        onClick = { onOpenUri(entry.uriString, entry.title) },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = tokens.primaryAccent)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
              Text(entry.title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
              Text(
                text = "${FormatUtils.formatDuration(entry.positionMs)} / ${FormatUtils.formatDuration(entry.durationMs)} · ${FormatUtils.formatDate(entry.lastWatchedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
              )
            }
            if (entry.isFavorite) {
              Icon(Icons.Default.Favorite, contentDescription = "Favorite", tint = tokens.danger)
            }
          }
          if (ratio > 0f) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
          }
        }
      }
    }
  }
}

@Composable
private fun AudioTracksSimpleList(
  tracks: List<AudioTrack>,
  emptySubtitle: String,
  onPlayIndex: (Int) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  if (tracks.isEmpty()) {
    EmptyStateView(icon = Icons.Default.QueueMusic, title = "Nothing here yet", subtitle = emptySubtitle)
    return
  }
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(tracks.indices.toList()) { idx ->
      val track = tracks[idx]
      AetherGlassCard(onClick = { onPlayIndex(idx) }, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.AudioFile, contentDescription = null, tint = tokens.primaryAccent)
          Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
            Text("${track.artist} · ${FormatUtils.formatDuration(track.durationMs)}", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
          }
          Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = tokens.primaryAccent)
        }
      }
    }
  }
}

@Composable
private fun PlaylistNamesList(names: List<String>, emptyText: String) {
  val tokens = LocalAetherTokens.current
  if (names.isEmpty()) {
    EmptyStateView(icon = Icons.Default.QueueMusic, title = "No playlists", subtitle = emptyText)
    return
  }
  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items(names) { name ->
      AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.QueueMusic, contentDescription = null, tint = tokens.primaryAccent)
          Text(name, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary, modifier = Modifier.padding(start = 12.dp))
        }
      }
    }
  }
}

private fun toggleUri(current: Set<String>, uri: String): Set<String> =
  if (uri in current) current - uri else current + uri
