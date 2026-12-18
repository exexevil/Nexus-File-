package com.example.feature.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AppContainer
import com.example.core.permissions.PermissionState
import com.example.data.preferences.AppSettings
import com.example.database.RecentFileEntity
import com.example.database.SearchHistoryEntity
import com.example.database.StarredFileEntity
import com.example.domain.CategorySummary
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.SearchFilterEngine
import com.example.domain.StorageVolumeInfo
import com.example.storage.MediaIndexingWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HomeUiState(
  val permissionState: PermissionState,
  val settings: AppSettings = AppSettings(),
  val recentFiles: List<RecentFileEntity> = emptyList(),
  val categorySummaries: List<CategorySummary> = emptyList(),
  val storageVolumes: List<StorageVolumeInfo> = emptyList(),
  val starredCount: Int = 0,
  val safeFolderCount: Int = 0,
  val trashCount: Int = 0,
  val searchQuery: String = "",
  val searchCategoryFilter: FileCategory? = null,
  val searchResults: List<FileItem> = emptyList(),
  val searchHistory: List<String> = emptyList(),
  val isSearchActive: Boolean = false,
  val isScanning: Boolean = false,
  val indexedFiles: List<FileItem> = emptyList(),
  val starredUris: Set<String> = emptySet(),
  val statusMessage: String? = null,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
  private val appContext: Context,
  private val container: AppContainer,
) : ViewModel() {

  private val permissionStateFlow = MutableStateFlow(container.permissionManager.currentState())
  private val storageVolumesFlow = MutableStateFlow<List<StorageVolumeInfo>>(emptyList())
  private val installedAppCountFlow = MutableStateFlow(0)
  private val searchQueryFlow = MutableStateFlow("")
  private val searchCategoryFlow = MutableStateFlow<FileCategory?>(null)
  private val isSearchActiveFlow = MutableStateFlow(false)
  private val statusMessageFlow = MutableStateFlow<String?>(null)

  private val indexedFilesFlow = container.database.indexedFileDao().observeAll()
    .map { entities -> entities.map { it.toDomain() } }
    .flowOn(Dispatchers.Default)

  private val debouncedSearchResults = combine(
    searchQueryFlow.debounce(180L),
    searchCategoryFlow,
    indexedFilesFlow,
    container.settingsDataStore.settingsFlow,
  ) { query, catFilter, allFiles, settings ->
    Triple(query, catFilter, allFiles to settings)
  }.flatMapLatest { (query, catFilter, filesAndSettings) ->
    kotlinx.coroutines.flow.flow {
      val (files, settings) = filesAndSettings
      if (query.isBlank() && catFilter == null) {
        emit(emptyList())
      } else {
        emit(
          SearchFilterEngine.filter(
            items = files,
            query = query,
            categoryFilter = catFilter,
            scope = settings.searchScope,
            showHidden = settings.showHiddenFiles,
          ),
        )
      }
    }.flowOn(Dispatchers.Default)
  }

  val uiState: StateFlow<HomeUiState> = combine(
    permissionStateFlow,
    container.settingsDataStore.settingsFlow,
    container.database.recentFileDao().observeRecent(),
    indexedFilesFlow,
    storageVolumesFlow,
    container.database.collectionsDao().observeStarred(),
    container.database.safeFolderDao().observeEntries(),
    container.database.trashDao().observeTrash(),
    searchQueryFlow,
    searchCategoryFlow,
    debouncedSearchResults,
    container.database.searchHistoryDao().observeHistory(),
    isSearchActiveFlow,
    container.performanceMonitor.storageScan.snapshot,
    installedAppCountFlow,
    statusMessageFlow,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val perm = values[0] as PermissionState
    val settings = values[1] as AppSettings
    @Suppress("UNCHECKED_CAST")
    val recents = values[2] as List<RecentFileEntity>
    @Suppress("UNCHECKED_CAST")
    val files = values[3] as List<FileItem>
    @Suppress("UNCHECKED_CAST")
    val volumes = values[4] as List<StorageVolumeInfo>
    @Suppress("UNCHECKED_CAST")
    val starred = values[5] as List<StarredFileEntity>
    @Suppress("UNCHECKED_CAST")
    val safeEntries = values[6] as List<*>
    @Suppress("UNCHECKED_CAST")
    val trashEntries = values[7] as List<*>
    val query = values[8] as String
    val searchCat = values[9] as FileCategory?
    @Suppress("UNCHECKED_CAST")
    val searchRes = values[10] as List<FileItem>
    @Suppress("UNCHECKED_CAST")
    val history = values[11] as List<SearchHistoryEntity>
    val searchActive = values[12] as Boolean
    val scanSnap = values[13] as com.example.performance.StorageScanMetricsSnapshot
    val appCount = values[14] as Int
    val statusMsg = values[15] as String?

    val visibleFiles = if (settings.showHiddenFiles) files else files.filter { !it.isHidden }
    val summaries = buildCategorySummaries(visibleFiles, appCount)

    HomeUiState(
      permissionState = perm,
      settings = settings,
      recentFiles = recents,
      categorySummaries = summaries,
      storageVolumes = volumes,
      starredCount = starred.size,
      safeFolderCount = safeEntries.size,
      trashCount = trashEntries.size,
      searchQuery = query,
      searchCategoryFilter = searchCat,
      searchResults = searchRes,
      searchHistory = if (settings.searchSuggestionsEnabled) history.map { it.query } else emptyList(),
      isSearchActive = searchActive,
      isScanning = scanSnap.isScanning,
      indexedFiles = visibleFiles,
      starredUris = starred.map { it.uriString }.toSet(),
      statusMessage = statusMsg,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = HomeUiState(permissionState = container.permissionManager.currentState()),
  )

  init {
    refreshPermissionsAndStorage()
  }

  fun refreshPermissionsAndStorage() {
    permissionStateFlow.value = container.permissionManager.currentState()
    viewModelScope.launch {
      storageVolumesFlow.value = container.mediaStoreScanner.queryStorageVolumes()
      installedAppCountFlow.value = container.mediaStoreScanner.queryInstalledApps().size
      if (permissionStateFlow.value.hasAnyMediaAccess) {
        MediaIndexingWorker.enqueueIfIdle(appContext)
      }
    }
  }

  fun forceRescan() {
    viewModelScope.launch(Dispatchers.IO) {
      container.performanceMonitor.storageScan.markScanStarted()
      val start = android.os.SystemClock.elapsedRealtime()
      val settings = uiState.value.settings
      val scanned = container.mediaStoreScanner.scanAccessibleFiles(settings.showHiddenFiles)
      val entities = scanned.map { com.example.database.IndexedFileEntity.fromDomain(it) }
      container.database.indexedFileDao().replaceMediaStoreSnapshot(entities)
      storageVolumesFlow.value = container.mediaStoreScanner.queryStorageVolumes()
      container.performanceMonitor.storageScan.markScanCompleted(
        android.os.SystemClock.elapsedRealtime() - start,
        entities.size,
      )
    }
  }

  fun setSearchActive(active: Boolean) {
    isSearchActiveFlow.value = active
    if (!active) {
      searchQueryFlow.value = ""
      searchCategoryFlow.value = null
    }
  }

  fun updateSearchQuery(query: String) {
    searchQueryFlow.value = query
  }

  fun setSearchCategoryFilter(cat: FileCategory?) {
    searchCategoryFlow.value = cat
  }

  fun commitSearchQuery(query: String) {
    val clean = query.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      if (!uiState.value.settings.pauseSearchHistory) {
        container.database.searchHistoryDao().upsert(SearchHistoryEntity(clean, System.currentTimeMillis()))
      }
    }
  }

  fun removeSearchHistoryItem(query: String) {
    viewModelScope.launch(Dispatchers.IO) {
      container.database.searchHistoryDao().deleteQuery(query)
    }
  }

  fun clearSearchHistory() {
    viewModelScope.launch(Dispatchers.IO) {
      container.database.searchHistoryDao().clearAll()
    }
  }

  fun recordRecentFile(item: FileItem) {
    viewModelScope.launch(Dispatchers.IO) {
      container.database.recentFileDao().upsert(
        RecentFileEntity(
          uriString = item.uriString,
          name = item.name,
          category = item.category.name,
          mimeType = item.mimeType,
          locationLabel = item.relativePath.ifBlank { item.bucketName }.ifBlank { "Device Storage" },
          sizeBytes = item.sizeBytes,
          accessedAt = System.currentTimeMillis(),
        ),
      )
    }
  }

  fun removeFromRecent(uriString: String) {
    viewModelScope.launch(Dispatchers.IO) {
      container.database.recentFileDao().remove(uriString)
    }
  }

  fun toggleStarred(item: FileItem) {
    viewModelScope.launch(Dispatchers.IO) {
      val dao = container.database.collectionsDao()
      if (item.uriString in uiState.value.starredUris) {
        dao.unstar(item.uriString)
        statusMessageFlow.value = "Removed '${item.name}' from Starred"
      } else {
        dao.star(
          StarredFileEntity(
            uriString = item.uriString,
            name = item.name,
            category = item.category.name,
            mimeType = item.mimeType,
            sizeBytes = item.sizeBytes,
            relativePath = item.relativePath,
            starredAt = System.currentTimeMillis(),
          ),
        )
        statusMessageFlow.value = "Added '${item.name}' to Starred"
      }
    }
  }

  fun persistSafTree(uri: Uri) {
    container.safStorageBrowser.takePersistablePermission(uri)
    refreshPermissionsAndStorage()
    statusMessageFlow.value = "Folder access authorized"
  }

  fun revokeSafFolder(uriString: String) {
    container.permissionManager.revokeSafFolder(uriString)
    refreshPermissionsAndStorage()
    statusMessageFlow.value = "Folder permission removed"
  }

  fun buildShareIntent(items: List<FileItem>): Intent? {
    if (items.isEmpty()) return null
    val uris = ArrayList(items.mapNotNull { resolveShareableUri(it.uriString) })
    if (uris.isEmpty()) return null
    return if (uris.size == 1) {
      Intent(Intent.ACTION_SEND).apply {
        type = items.first().mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, uris.first())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    } else {
      Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "*/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }
  }

  fun buildExternalOpenIntent(item: FileItem): Intent? {
    val uri = resolveShareableUri(item.uriString) ?: return null
    return Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  private fun resolveShareableUri(uriString: String): Uri? {
    val uri = Uri.parse(uriString)
    if (uri.scheme != "file") return uri
    val file = File(uri.path ?: return null)
    if (!file.exists()) return null
    return runCatching {
      FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }.getOrNull()
  }

  fun clearStatusMessage() {
    statusMessageFlow.value = null
  }

  fun postMessage(message: String) {
    statusMessageFlow.value = message
  }

  fun defaultInternalRootUri(): String {
    return "file://${Environment.getExternalStorageDirectory().absolutePath}"
  }

  private fun buildCategorySummaries(files: List<FileItem>, appCount: Int): List<CategorySummary> {
    val downloads = files.filter { FileCategorizer.isDownloadPath(it.relativePath) || it.category == FileCategory.DOWNLOADS }
    val images = files.filter { it.category == FileCategory.IMAGES }
    val videos = files.filter { it.category == FileCategory.VIDEOS }
    val audio = files.filter { it.category == FileCategory.AUDIO }
    val docs = files.filter { it.category == FileCategory.DOCUMENTS }

    return listOf(
      CategorySummary(FileCategory.DOWNLOADS, downloads.size, downloads.sumOf { it.sizeBytes }),
      CategorySummary(FileCategory.IMAGES, images.size, images.sumOf { it.sizeBytes }),
      CategorySummary(FileCategory.VIDEOS, videos.size, videos.sumOf { it.sizeBytes }),
      CategorySummary(FileCategory.AUDIO, audio.size, audio.sumOf { it.sizeBytes }),
      CategorySummary(FileCategory.DOCUMENTS, docs.size, docs.sumOf { it.sizeBytes }),
      CategorySummary(FileCategory.APPS, appCount, 0L),
    )
  }

  class Factory(
    private val context: Context,
    private val container: AppContainer,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return HomeViewModel(context.applicationContext, container) as T
    }
  }
}
