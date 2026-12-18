package com.example.feature.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.EmptyStateView
import com.example.core.ui.FileGridCard
import com.example.core.ui.FileListRow
import com.example.core.ui.LoadingStateView
import com.example.core.ui.SelectionTopBar
import com.example.core.ui.SortMenuSheet
import com.example.core.ui.TextInputDialog
import com.example.domain.FileItem
import com.example.domain.LayoutMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageBrowserScreen(
  state: StorageBrowserUiState,
  thumbnailsEnabled: Boolean,
  starredUris: Set<String>,
  onBack: () -> Unit,
  onNavigateUp: () -> Boolean,
  onCrumbClick: (Int) -> Unit,
  onOpenFolder: (FileItem) -> Unit,
  onOpenFile: (FileItem) -> Unit,
  onToggleLayout: () -> Unit,
  onSortChange: (com.example.domain.SortSpec) -> Unit,
  onFilterChange: (String) -> Unit,
  onToggleHidden: () -> Unit,
  onRefresh: () -> Unit,
  onCreateFolder: (String) -> Unit,
  onAuthorizeSafFolder: () -> Unit,
  onToggleSelect: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearSelection: () -> Unit,
  onShareSelected: (List<FileItem>) -> Unit,
  onDeleteSelected: (List<FileItem>) -> Unit,
  onCopyOrMoveSelected: (List<FileItem>) -> Unit,
  onRenameFile: (FileItem) -> Unit,
  onToggleStarFile: (FileItem) -> Unit,
  onMoveToSafeFolder: (FileItem) -> Unit,
  onShowInfo: (FileItem) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  var showSortSheet by remember { mutableStateOf(false) }
  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }

  BackHandler {
    if (state.selectionMode) {
      onClearSelection()
    } else if (!onNavigateUp()) {
      onBack()
    }
  }

  val selectedItems = remember(state.items, state.selectedUris) {
    state.items.filter { it.uriString in state.selectedUris }
  }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      if (state.selectionMode) {
        SelectionTopBar(
          selectedCount = state.selectedUris.size,
          onClearSelection = onClearSelection,
          onSelectAll = onSelectAll,
          onShare = { onShareSelected(selectedItems) },
          onDelete = { onDeleteSelected(selectedItems) },
          onCopyOrMove = { onCopyOrMoveSelected(selectedItems) },
        )
      } else {
        TopAppBar(
          title = {
            Column {
              Text(
                text = state.currentCrumb?.title ?: "Storage",
                style = MaterialTheme.typography.titleMedium,
                color = tokens.textPrimary,
              )
              Text(
                text = "${state.folderCount} folders · ${state.fileCount} files",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
              )
            }
          },
          navigationIcon = {
            IconButton(onClick = { if (!onNavigateUp()) onBack() }) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
          actions = {
            IconButton(onClick = onToggleLayout) {
              Icon(
                imageVector = if (state.layoutMode == LayoutMode.LIST) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                contentDescription = "Switch grid or list view",
              )
            }
            IconButton(onClick = { showSortSheet = true }) {
              Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
            }
            IconButton(onClick = { showMoreMenu = true }) {
              Icon(Icons.Default.MoreVert, contentDescription = "Browser options")
            }
            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
              DropdownMenuItem(
                text = { Text(if (state.showHidden) "Hide hidden files" else "Show hidden files") },
                onClick = { showMoreMenu = false; onToggleHidden() },
              )
              DropdownMenuItem(
                text = { Text("Authorize folder (SAF)") },
                onClick = { showMoreMenu = false; onAuthorizeSafFolder() },
              )
              DropdownMenuItem(
                text = { Text("Refresh") },
                onClick = { showMoreMenu = false; onRefresh() },
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
        )
      }
    },
    floatingActionButton = {
      if (!state.selectionMode && state.errorMessage == null) {
        FloatingActionButton(
          onClick = { showCreateFolderDialog = true },
          containerColor = tokens.primaryAccent,
          contentColor = tokens.background,
          modifier = Modifier.testTag("create_folder_fab"),
        ) {
          Icon(Icons.Default.CreateNewFolder, contentDescription = "Create folder")
        }
      }
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding),
    ) {
      // Breadcrumbs
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        itemsIndexed(state.breadcrumbs) { idx, crumb ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = crumb.title,
              style = MaterialTheme.typography.labelLarge,
              color = if (idx == state.breadcrumbs.lastIndex) tokens.primaryAccent else tokens.textSecondary,
              modifier = Modifier
                .clickable { onCrumbClick(idx) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            )
            if (idx < state.breadcrumbs.lastIndex) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.textSecondary,
              )
            }
          }
        }
      }

      // Filter input
      OutlinedTextField(
        value = state.filterQuery,
        onValueChange = onFilterChange,
        placeholder = { Text("Filter current folder…") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
      )

      when {
        state.isLoading -> LoadingStateView("Reading directory…")
        state.errorMessage != null -> EmptyStateView(
          icon = Icons.Default.FolderOpen,
          title = "Folder access restricted",
          subtitle = state.errorMessage,
          actionLabel = "Authorize via SAF",
          onAction = onAuthorizeSafFolder,
        )
        state.items.isEmpty() -> EmptyStateView(
          icon = Icons.Default.FolderOpen,
          title = "Empty folder",
          subtitle = "No visible files in this directory.",
          actionLabel = "Refresh",
          onAction = onRefresh,
        )
        state.layoutMode == LayoutMode.GRID -> {
          LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(state.items, key = { it.uriString }) { item ->
              val isSelected = item.uriString in state.selectedUris
              FileGridCard(
                item = item,
                thumbnailsEnabled = thumbnailsEnabled,
                isSelected = isSelected,
                onClick = {
                  if (state.selectionMode) onToggleSelect(item.uriString)
                  else if (item.isDirectory) onOpenFolder(item)
                  else onOpenFile(item)
                },
                onMoreClick = { onToggleSelect(item.uriString) },
              )
            }
          }
        }
        else -> {
          LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(state.items, key = { it.uriString }) { item ->
              val isSelected = item.uriString in state.selectedUris
              FileListRow(
                item = item,
                thumbnailsEnabled = thumbnailsEnabled,
                isSelected = isSelected,
                selectionMode = state.selectionMode,
                isStarred = item.uriString in starredUris,
                onClick = {
                  if (state.selectionMode) onToggleSelect(item.uriString)
                  else if (item.isDirectory) onOpenFolder(item)
                  else onOpenFile(item)
                },
                onLongClick = { onToggleSelect(item.uriString) },
                onOpen = { if (item.isDirectory) onOpenFolder(item) else onOpenFile(item) },
                onShare = { onShareSelected(listOf(item)) },
                onRename = { onRenameFile(item) },
                onMoveOrCopy = { onCopyOrMoveSelected(listOf(item)) },
                onStarToggle = { onToggleStarFile(item) },
                onMoveToSafeFolder = { onMoveToSafeFolder(item) },
                onTrashOrDelete = { onDeleteSelected(listOf(item)) },
                onInfo = { onShowInfo(item) },
              )
            }
          }
        }
      }
    }
  }

  if (showSortSheet) {
    SortMenuSheet(
      currentSort = state.sortSpec,
      onSelect = onSortChange,
      onDismiss = { showSortSheet = false },
    )
  }

  if (showCreateFolderDialog) {
    TextInputDialog(
      title = "New folder",
      initialValue = "",
      label = "Folder name",
      confirmLabel = "Create",
      onConfirm = { name ->
        showCreateFolderDialog = false
        onCreateFolder(name)
      },
      onDismiss = { showCreateFolderDialog = false },
    )
  }
}
