package com.example.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.core.ui.AetherSearchBar
import com.example.core.ui.CategoryCard
import com.example.core.ui.CollectionCard
import com.example.core.ui.EmptyStateView
import com.example.core.ui.FileListRow
import com.example.core.ui.FileThumbnail
import com.example.core.ui.PermissionExplanationCard
import com.example.core.ui.StorageOverviewCard
import com.example.database.RecentFileEntity
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.StorageVolumeInfo
import com.example.domain.ThumbnailQuality

@Composable
fun HomeScreen(
  state: HomeUiState,
  onOpenDrawer: () -> Unit,
  onSearchActiveChange: (Boolean) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSearchSubmit: (String) -> Unit,
  onSearchCategoryFilter: (FileCategory?) -> Unit,
  onRemoveSearchHistory: (String) -> Unit,
  onClearSearchHistory: () -> Unit,
  onRequestPermissions: () -> Unit,
  onOpenSystemSettings: () -> Unit,
  onAuthorizeSafFolder: () -> Unit,
  onRefreshScan: () -> Unit,
  onOpenCategory: (FileCategory) -> Unit,
  onOpenVolume: (StorageVolumeInfo) -> Unit,
  onOpenStarred: () -> Unit,
  onOpenSafeFolder: () -> Unit,
  onOpenCollections: () -> Unit,
  onOpenTrash: () -> Unit,
  onOpenFile: (FileItem) -> Unit,
  onShareFile: (FileItem) -> Unit,
  onRenameFile: (FileItem) -> Unit,
  onMoveOrCopyFile: (FileItem) -> Unit,
  onToggleStarFile: (FileItem) -> Unit,
  onMoveToSafeFolder: (FileItem) -> Unit,
  onTrashOrDeleteFile: (FileItem) -> Unit,
  onShowFileInfo: (FileItem) -> Unit,
  onRemoveRecent: (String) -> Unit,
  modifier: Modifier = Modifier,
  onRequestAllFilesAccess: () -> Unit = onRequestPermissions,
) {
  val tokens = LocalAetherTokens.current

  Column(
    modifier = modifier
      .fillMaxSize()
      .testTag("home_screen"),
  ) {
    // Persistent Top Search Bar
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
      AetherSearchBar(
        query = state.searchQuery,
        isSearchActive = state.isSearchActive,
        onQueryChange = onSearchQueryChange,
        onSearchSubmit = { onSearchSubmit(state.searchQuery) },
        onActiveChange = onSearchActiveChange,
        onOpenDrawer = onOpenDrawer,
      )
    }

    if (state.isScanning) {
      LinearProgressIndicator(
        modifier = Modifier
          .fillMaxWidth()
          .height(2.dp),
        color = tokens.primaryAccent,
        trackColor = Color.Transparent,
      )
    }

    if (state.isSearchActive) {
      SearchOverlayContent(
        state = state,
        onQuerySelect = {
          onSearchQueryChange(it)
          onSearchSubmit(it)
        },
        onCategoryFilter = onSearchCategoryFilter,
        onRemoveHistory = onRemoveSearchHistory,
        onClearHistory = onClearSearchHistory,
        onOpenFile = {
          onSearchSubmit(state.searchQuery)
          onOpenFile(it)
        },
        onShareFile = onShareFile,
        onRenameFile = onRenameFile,
        onMoveOrCopyFile = onMoveOrCopyFile,
        onToggleStarFile = onToggleStarFile,
        onMoveToSafeFolder = onMoveToSafeFolder,
        onTrashOrDeleteFile = onTrashOrDeleteFile,
        onShowFileInfo = onShowFileInfo,
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        if (!state.permissionState.hasFullFileManagementAccess) {
          item(key = "permission_card") {
            PermissionExplanationCard(
              isPartial = state.permissionState.accessLevel == com.example.core.permissions.StorageAccessLevel.PARTIAL_MEDIA,
              hasAllFilesAccess = state.permissionState.allFilesAccessGranted,
              isAllFilesAccessSupported = state.permissionState.isAllFilesAccessSupported,
              onGrantClick = onRequestPermissions,
              onGrantAllFilesClick = onRequestAllFilesAccess,
              onOpenSettingsClick = onOpenSystemSettings,
              onAuthorizeSafClick = onAuthorizeSafFolder,
            )
          }
        }

        // Recent Files Horizontal Section
        if (state.recentFiles.isNotEmpty()) {
          item(key = "recent_header") {
            SectionHeader(
              title = "Recent",
              actionLabel = "Refresh",
              onAction = onRefreshScan,
            )
          }
          item(key = "recent_carousel") {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.testTag("recent_files_row"),
            ) {
              items(state.recentFiles, key = { it.uriString }) { recent ->
                val matchingItem = state.indexedFiles.firstOrNull { it.uriString == recent.uriString }
                  ?: FileItem(
                    uriString = recent.uriString,
                    name = recent.name,
                    extension = FileCategorizer.extractExtension(recent.name),
                    mimeType = recent.mimeType,
                    category = runCatching { FileCategory.valueOf(recent.category) }.getOrDefault(FileCategory.OTHER),
                    sizeBytes = recent.sizeBytes,
                    dateModifiedMillis = recent.accessedAt,
                    relativePath = recent.locationLabel,
                  )
                RecentCardItem(
                  recent = recent,
                  fileItem = matchingItem,
                  thumbnailsEnabled = state.settings.thumbnailsEnabled,
                  imageThumbnailsEnabled = state.settings.imageThumbnailsEnabled,
                  videoThumbnailsEnabled = state.settings.videoThumbnailsEnabled,
                  thumbnailQuality = state.settings.thumbnailQuality,
                  isStarred = recent.uriString in state.starredUris,
                  onOpen = { onOpenFile(matchingItem) },
                  onShare = { onShareFile(matchingItem) },
                  onRename = { onRenameFile(matchingItem) },
                  onToggleStar = { onToggleStarFile(matchingItem) },
                  onRemoveRecent = { onRemoveRecent(recent.uriString) },
                )
              }
            }
          }
        }

        // Categories Grid
        item(key = "categories_header") {
          SectionHeader(
            title = "Categories",
            actionIcon = Icons.Default.Refresh,
            onAction = onRefreshScan,
          )
        }
        item(key = "categories_grid") {
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth > 620.dp) 3 else 2
            val rows = state.categorySummaries.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              rows.forEach { rowItems ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  rowItems.forEach { summary ->
                    CategoryCard(
                      summary = summary,
                      onClick = { onOpenCategory(summary.category) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  if (rowItems.size < columns) {
                    repeat(columns - rowItems.size) {
                      Spacer(modifier = Modifier.weight(1f))
                    }
                  }
                }
              }
            }
          }
        }

        // Collections
        item(key = "collections_header") {
          SectionHeader(
            title = "Collections",
            actionLabel = "All",
            onAction = onOpenCollections,
          )
        }
        item(key = "collections_cards") {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              CollectionCard(
                title = "Starred",
                subtitle = "${state.starredCount} items",
                icon = Icons.Default.Star,
                accent = tokens.warning,
                onClick = onOpenStarred,
                modifier = Modifier
                  .weight(1f)
                  .testTag("collection_starred_card"),
              )
              CollectionCard(
                title = "Safe Folder",
                subtitle = "${state.safeFolderCount} encrypted",
                icon = Icons.Default.Lock,
                accent = tokens.primaryAccent,
                onClick = onOpenSafeFolder,
                modifier = Modifier
                  .weight(1f)
                  .testTag("collection_safe_folder_card"),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              CollectionCard(
                title = "Trash",
                subtitle = "${state.trashCount} items",
                icon = Icons.Default.DeleteOutline,
                accent = tokens.danger,
                onClick = onOpenTrash,
                modifier = Modifier
                  .weight(1f)
                  .testTag("collection_trash_card"),
              )
              CollectionCard(
                title = "All Collections",
                subtitle = "Custom & Recent",
                icon = Icons.Default.CollectionsBookmark,
                accent = tokens.secondaryAccent,
                onClick = onOpenCollections,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        // Storage Devices
        item(key = "storage_header") {
          SectionHeader(
            title = "Storage Devices",
            actionLabel = "Add Folder",
            onAction = onAuthorizeSafFolder,
          )
        }
        items(state.storageVolumes, key = { it.id }) { volume ->
          StorageOverviewCard(
            volume = volume,
            onClick = { onOpenVolume(volume) },
          )
        }
      }
    }
  }
}

@Composable
private fun SectionHeader(
  title: String,
  actionLabel: String? = null,
  actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
  onAction: (() -> Unit)? = null,
) {
  val tokens = LocalAetherTokens.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = tokens.textPrimary,
      modifier = Modifier.weight(1f),
    )
    if (actionLabel != null && onAction != null) {
      TextButton(onClick = onAction) {
        Text(actionLabel, color = tokens.primaryAccent)
      }
    } else if (actionIcon != null && onAction != null) {
      IconButton(onClick = onAction) {
        Icon(actionIcon, contentDescription = "Refresh $title", tint = tokens.textSecondary)
      }
    }
  }
}

@Composable
private fun RecentCardItem(
  recent: RecentFileEntity,
  fileItem: FileItem,
  thumbnailsEnabled: Boolean,
  imageThumbnailsEnabled: Boolean,
  videoThumbnailsEnabled: Boolean,
  thumbnailQuality: ThumbnailQuality,
  isStarred: Boolean,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onToggleStar: () -> Unit,
  onRemoveRecent: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  var menuOpen by remember { mutableStateOf(false) }

  AetherGlassCard(
    onClick = onOpen,
    modifier = Modifier
      .width(156.dp)
      .testTag("recent_card_${recent.name}"),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        FileThumbnail(
          item = fileItem,
          thumbnailsEnabled = thumbnailsEnabled,
          size = 86.dp,
          cornerRadius = 14.dp,
          imageThumbnailsEnabled = imageThumbnailsEnabled,
          videoThumbnailsEnabled = videoThumbnailsEnabled,
          thumbnailQuality = thumbnailQuality,
        )
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
          IconButton(onClick = { menuOpen = true }) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = "Recent item options",
              tint = tokens.textSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
          DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text("Open") }, onClick = { menuOpen = false; onOpen() })
            DropdownMenuItem(text = { Text("Share") }, onClick = { menuOpen = false; onShare() })
            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
            DropdownMenuItem(
              text = { Text(if (isStarred) "Remove Star" else "Add to Starred") },
              onClick = { menuOpen = false; onToggleStar() },
            )
            DropdownMenuItem(text = { Text("Remove from Recent") }, onClick = { menuOpen = false; onRemoveRecent() })
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = recent.name,
        style = MaterialTheme.typography.labelLarge,
        color = tokens.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${fileItem.category.label} · ${recent.locationLabel}",
        style = MaterialTheme.typography.bodySmall,
        color = tokens.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SearchOverlayContent(
  state: HomeUiState,
  onQuerySelect: (String) -> Unit,
  onCategoryFilter: (FileCategory?) -> Unit,
  onRemoveHistory: (String) -> Unit,
  onClearHistory: () -> Unit,
  onOpenFile: (FileItem) -> Unit,
  onShareFile: (FileItem) -> Unit,
  onRenameFile: (FileItem) -> Unit,
  onMoveOrCopyFile: (FileItem) -> Unit,
  onToggleStarFile: (FileItem) -> Unit,
  onMoveToSafeFolder: (FileItem) -> Unit,
  onTrashOrDeleteFile: (FileItem) -> Unit,
  onShowFileInfo: (FileItem) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  Column(modifier = Modifier.fillMaxSize()) {
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val filterable = listOf(null, FileCategory.IMAGES, FileCategory.VIDEOS, FileCategory.AUDIO, FileCategory.DOCUMENTS, FileCategory.DOWNLOADS)
      items(filterable) { cat ->
        FilterChip(
          selected = state.searchCategoryFilter == cat,
          onClick = { onCategoryFilter(cat) },
          label = { Text(cat?.label ?: "All") },
        )
      }
    }

    if (state.searchQuery.isBlank() && state.searchCategoryFilter == null) {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (state.searchHistory.isNotEmpty()) {
          item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "Recent searches",
                style = MaterialTheme.typography.titleSmall,
                color = tokens.textSecondary,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = onClearHistory) { Text("Clear all") }
            }
          }
          items(state.searchHistory, key = { it }) { q ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onQuerySelect(q) }
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Default.History, contentDescription = null, tint = tokens.textSecondary)
              Text(
                text = q,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.textPrimary,
                modifier = Modifier
                  .weight(1f)
                  .padding(horizontal = 12.dp),
              )
              IconButton(onClick = { onRemoveHistory(q) }) {
                Icon(Icons.Default.Close, contentDescription = "Remove search $q", tint = tokens.textSecondary)
              }
            }
          }
        } else {
          item {
            EmptyStateView(
              icon = Icons.Default.History,
              title = "Search your device",
              subtitle = "Type a filename, extension (pdf, mp3), folder name, or MIME type. Safe Folder files are excluded.",
            )
          }
        }
      }
    } else if (state.searchResults.isEmpty()) {
      EmptyStateView(
        icon = Icons.Default.SearchOff,
        title = "No matching files",
        subtitle = "No accessible files matched '${state.searchQuery}'.",
      )
    } else {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag("search_results_list"),
      ) {
        items(state.searchResults, key = { it.uriString }) { item ->
          FileListRow(
            item = item,
            thumbnailsEnabled = state.settings.thumbnailsEnabled,
            imageThumbnailsEnabled = state.settings.imageThumbnailsEnabled,
            videoThumbnailsEnabled = state.settings.videoThumbnailsEnabled,
            thumbnailQuality = state.settings.thumbnailQuality,
            isSelected = false,
            selectionMode = false,
            isStarred = item.uriString in state.starredUris,
            onClick = { onOpenFile(item) },
            onLongClick = {},
            onOpen = { onOpenFile(item) },
            onShare = { onShareFile(item) },
            onRename = { onRenameFile(item) },
            onMoveOrCopy = { onMoveOrCopyFile(item) },
            onStarToggle = { onToggleStarFile(item) },
            onMoveToSafeFolder = { onMoveToSafeFolder(item) },
            onTrashOrDelete = { onTrashOrDeleteFile(item) },
            onInfo = { onShowFileInfo(item) },
          )
        }
      }
    }
  }
}
