package com.example.feature.browser

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AppContainer
import com.example.domain.FileItem
import com.example.domain.FileSorter
import com.example.domain.LayoutMode
import com.example.domain.SearchFilterEngine
import com.example.domain.SortSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CrumbEntry(
  val title: String,
  val uriString: String,
)

data class StorageBrowserUiState(
  val breadcrumbs: List<CrumbEntry> = emptyList(),
  val items: List<FileItem> = emptyList(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val sortSpec: SortSpec = SortSpec(),
  val layoutMode: LayoutMode = LayoutMode.LIST,
  val filterQuery: String = "",
  val showHidden: Boolean = false,
  val selectedUris: Set<String> = emptySet(),
  val folderCount: Int = 0,
  val fileCount: Int = 0,
) {
  val currentCrumb: CrumbEntry? get() = breadcrumbs.lastOrNull()
  val selectionMode: Boolean get() = selectedUris.isNotEmpty()
}

class StorageBrowserViewModel(
  private val container: AppContainer,
) : ViewModel() {

  private val _uiState = MutableStateFlow(StorageBrowserUiState())
  val uiState: StateFlow<StorageBrowserUiState> = _uiState.asStateFlow()

  private var rawItems: List<FileItem> = emptyList()

  fun openRoot(title: String, uriString: String) {
    viewModelScope.launch {
      val settings = container.settingsDataStore.settingsFlow.first()
      _uiState.update {
        it.copy(
          breadcrumbs = listOf(CrumbEntry(title, uriString)),
          sortSpec = SortSpec(settings.defaultSortField, settings.defaultSortDirection),
          layoutMode = settings.defaultLayoutMode,
          showHidden = settings.showHiddenFiles,
          selectedUris = emptySet(),
          filterQuery = "",
        )
      }
      loadCurrentDirectory()
    }
  }

  fun openDirectory(item: FileItem) {
    if (!item.isDirectory) return
    _uiState.update {
      it.copy(
        breadcrumbs = it.breadcrumbs + CrumbEntry(item.name, item.uriString),
        selectedUris = emptySet(),
      )
    }
    loadCurrentDirectory()
  }

  fun navigateToCrumb(index: Int) {
    val crumbs = _uiState.value.breadcrumbs
    if (index !in crumbs.indices) return
    _uiState.update {
      it.copy(breadcrumbs = crumbs.take(index + 1), selectedUris = emptySet())
    }
    loadCurrentDirectory()
  }

  fun navigateUp(): Boolean {
    val crumbs = _uiState.value.breadcrumbs
    if (crumbs.size <= 1) return false
    navigateToCrumb(crumbs.lastIndex - 1)
    return true
  }

  fun refresh() {
    loadCurrentDirectory()
  }

  fun setSortSpec(spec: SortSpec) {
    _uiState.update { it.copy(sortSpec = spec) }
    applyFilterAndSort()
  }

  fun toggleLayoutMode() {
    _uiState.update {
      it.copy(layoutMode = if (it.layoutMode == LayoutMode.LIST) LayoutMode.GRID else LayoutMode.LIST)
    }
  }

  fun setFilterQuery(query: String) {
    _uiState.update { it.copy(filterQuery = query) }
    applyFilterAndSort()
  }

  fun toggleShowHidden() {
    _uiState.update { it.copy(showHidden = !it.showHidden) }
    loadCurrentDirectory()
  }

  fun toggleSelection(uriString: String) {
    _uiState.update { state ->
      val next = if (uriString in state.selectedUris) state.selectedUris - uriString else state.selectedUris + uriString
      state.copy(selectedUris = next)
    }
  }

  fun selectAll() {
    _uiState.update { state ->
      state.copy(selectedUris = state.items.map { it.uriString }.toSet())
    }
  }

  fun clearSelection() {
    _uiState.update { it.copy(selectedUris = emptySet()) }
  }

  fun createFolder(name: String, onMessage: (String) -> Unit) {
    val currentUri = _uiState.value.currentCrumb?.uriString ?: return
    viewModelScope.launch {
      container.safStorageBrowser.createFolder(currentUri, name)
        .onSuccess {
          onMessage("Folder '$name' created")
          loadCurrentDirectory()
        }
        .onFailure { err ->
          onMessage(err.message ?: "Failed to create folder")
        }
    }
  }

  fun persistSafAndNavigate(treeUri: Uri) {
    container.safStorageBrowser.takePersistablePermission(treeUri)
    val name = treeUri.lastPathSegment?.substringAfter(':') ?: "Authorized Folder"
    openRoot(name.ifBlank { "Folder" }, treeUri.toString())
  }

  private fun loadCurrentDirectory() {
    val current = _uiState.value.currentCrumb ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      container.safStorageBrowser.listChildren(current.uriString, _uiState.value.showHidden)
        .onSuccess { children ->
          rawItems = children
          applyFilterAndSort()
          _uiState.update { it.copy(isLoading = false) }
        }
        .onFailure { err ->
          rawItems = emptyList()
          _uiState.update {
            it.copy(
              isLoading = false,
              items = emptyList(),
              folderCount = 0,
              fileCount = 0,
              errorMessage = err.message ?: "Unable to read this directory.",
            )
          }
        }
    }
  }

  private fun applyFilterAndSort() {
    val state = _uiState.value
    val filtered = SearchFilterEngine.filter(
      items = rawItems,
      query = state.filterQuery,
      showHidden = state.showHidden,
    )
    val sorted = FileSorter.sort(filtered, state.sortSpec, foldersFirst = true)
    _uiState.update {
      it.copy(
        items = sorted,
        folderCount = sorted.count { item -> item.isDirectory },
        fileCount = sorted.count { item -> !item.isDirectory },
      )
    }
  }

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return StorageBrowserViewModel(container) as T
    }
  }
}
