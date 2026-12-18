package com.example.feature.clean

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AppContainer
import com.example.domain.CleanRecommendation
import com.example.domain.FileItem
import com.example.domain.StorageVolumeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CleanUiState(
  val isAnalyzing: Boolean = false,
  val primaryVolume: StorageVolumeInfo? = null,
  val recommendations: List<CleanRecommendation> = emptyList(),
  val selectedUris: Set<String> = emptySet(),
  val lastCleanupSummary: String? = null,
) {
  val selectedFiles: List<FileItem>
    get() = recommendations.flatMap { it.files }.distinctBy { it.uriString }.filter { it.uriString in selectedUris }

  val selectedTotalBytes: Long
    get() = selectedFiles.sumOf { it.sizeBytes }
}

class CleanViewModel(private val container: AppContainer) : ViewModel() {

  private val _uiState = MutableStateFlow(CleanUiState())
  val uiState: StateFlow<CleanUiState> = _uiState.asStateFlow()

  fun analyzeStorage() {
    viewModelScope.launch {
      _uiState.update { it.copy(isAnalyzing = true) }
      val settings = container.settingsDataStore.settingsFlow.first()
      val files = container.database.indexedFileDao().getAllSnapshot().map { it.toDomain() }
      val volumes = container.mediaStoreScanner.queryStorageVolumes()
      val recs = container.cleanAnalyzer.analyze(
        files = files,
        scanDuplicates = settings.scanDuplicatesEnabled,
        largeFileThresholdMb = settings.largeFileThresholdMb,
      )
      _uiState.update {
        it.copy(
          isAnalyzing = false,
          primaryVolume = volumes.firstOrNull(),
          recommendations = recs,
          selectedUris = emptySet(),
        )
      }
    }
  }

  fun toggleSelectFile(uriString: String) {
    _uiState.update { state ->
      val next = if (uriString in state.selectedUris) state.selectedUris - uriString else state.selectedUris + uriString
      state.copy(selectedUris = next)
    }
  }

  fun selectAllInCategory(rec: CleanRecommendation) {
    _uiState.update { state ->
      val uris = rec.files.map { it.uriString }.toSet()
      val allSelected = uris.all { it in state.selectedUris }
      val next = if (allSelected) state.selectedUris - uris else state.selectedUris + uris
      state.copy(selectedUris = next)
    }
  }

  fun executeCleanup(
    onNeedsConsent: (List<android.net.Uri>) -> Unit,
  ) {
    val targets = _uiState.value.selectedFiles
    if (targets.isEmpty()) return
    val expectedBytes = targets.sumOf { it.sizeBytes }
    container.fileOperationManager.deleteFiles(
      items = targets,
      onNeedsConsent = onNeedsConsent,
      onCompleted = { deletedCount, failedCount ->
        val summary = if (failedCount == 0) {
          "Removed $deletedCount file(s) (${com.example.domain.FormatUtils.formatBytes(expectedBytes)} reclaimed)."
        } else {
          "Removed $deletedCount file(s); $failedCount item(s) await system confirmation or remain untouched."
        }
        _uiState.update { it.copy(lastCleanupSummary = summary) }
        analyzeStorage()
      },
    )
  }

  fun clearSummary() {
    _uiState.update { it.copy(lastCleanupSummary = null) }
  }

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return CleanViewModel(container) as T
    }
  }
}
