package com.example.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.R
import com.example.core.AppContainer
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.ConfirmActionDialog
import com.example.core.ui.ConflictResolutionDialog
import com.example.core.ui.DestinationFolderDialog
import com.example.core.ui.FileInfoDialog
import com.example.core.ui.InternalDocumentViewerDialog
import com.example.core.ui.LocalAetherImageLoader
import com.example.core.ui.MiniAudioPlayerBar
import com.example.core.ui.OperationsProgressBanner
import com.example.core.ui.TextInputDialog
import com.example.data.preferences.AppSettings
import com.example.database.AudioFavoriteEntity
import com.example.database.AudioPlaylistEntity
import com.example.database.CustomCollectionEntity
import com.example.database.SafeFolderEntryEntity
import com.example.database.TrashEntryEntity
import com.example.database.VideoPlaylistEntity
import com.example.debug.PerformanceDiagnosticsScreen
import com.example.debug.PerformanceDiagnosticsViewModel
import com.example.domain.AudioTrack
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.FormatUtils
import com.example.domain.NavDestinationId
import com.example.domain.NavigationLabelMode
import com.example.domain.NavigationStyle
import com.example.domain.StartupDestination
import com.example.feature.browser.StorageBrowserScreen
import com.example.feature.browser.StorageBrowserViewModel
import com.example.feature.categories.AppsBrowserScreen
import com.example.feature.categories.CategoryLibraryScreen
import com.example.feature.clean.CleanScreen
import com.example.feature.clean.CleanViewModel
import com.example.feature.collections.CollectionsOverviewScreen
import com.example.feature.collections.SafeFolderScreen
import com.example.feature.collections.StarredScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.player.AudioPlayerScreen
import com.example.feature.player.AudioSettingsScreen
import com.example.feature.player.VideoPlayerScreen
import com.example.feature.settings.AppearanceScreen
import com.example.feature.settings.NavigationCustomizationScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.trash.TrashScreen
import com.example.security.PinHasher
import com.example.security.SafeImportOutcome
import com.example.security.SafeRestoreOutcome
import com.example.storage.RestoreResult
import com.example.storage.TrashMoveResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SafPickerPurpose {
  AUTHORIZE_VOLUME,
  COPY_MOVE_DESTINATION,
  CONFLICT_ALTERNATE_FOLDER,
  TRASH_RESTORE_FOLDER,
  SAFE_RESTORE_FOLDER,
}

private enum class TransferMode {
  COPY,
  MOVE,
}

@Composable
fun AetherAppShell(
  container: AppContainer,
  settings: AppSettings,
  openAudioTrigger: Int,
  onEnterPip: () -> Unit,
  onRouteVideoPlayerChanged: (Boolean) -> Unit,
  onHomeDrawn: () -> Unit,
) {
  val context = LocalContext.current
  val activity = context as? FragmentActivity
  val tokens = LocalAetherTokens.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val drawerState = rememberDrawerState(DrawerValue.Closed)

  val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(context, container))
  val browserViewModel: StorageBrowserViewModel = viewModel(factory = StorageBrowserViewModel.Factory(container))
  val cleanViewModel: CleanViewModel = viewModel(factory = CleanViewModel.Factory(container))
  val diagViewModel: PerformanceDiagnosticsViewModel = viewModel(factory = PerformanceDiagnosticsViewModel.Factory(container))

  val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
  val browserState by browserViewModel.uiState.collectAsStateWithLifecycle()
  val cleanState by cleanViewModel.uiState.collectAsStateWithLifecycle()
  val diagState by diagViewModel.uiState.collectAsStateWithLifecycle()

  val audioState by container.audioEngineController.uiState.collectAsStateWithLifecycle()
  val audioSpectrum by container.pcmVisualizerAudioProcessor.spectrum.collectAsStateWithLifecycle()
  val audioEffects by container.audioEffectController.state.collectAsStateWithLifecycle()
  val videoState by container.videoPlayerController.uiState.collectAsStateWithLifecycle()

  val operations by container.fileOperationManager.operations.collectAsStateWithLifecycle()
  val pendingConflict by container.fileOperationManager.pendingConflict.collectAsStateWithLifecycle()

  val trashEntries by container.trashManager.observeTrash().collectAsStateWithLifecycle(initialValue = emptyList())
  val safeEntries by container.safeFolderCryptoManager.observeEntries().collectAsStateWithLifecycle(initialValue = emptyList())
  val starredEntities by container.database.collectionsDao().observeStarred().collectAsStateWithLifecycle(initialValue = emptyList())
  val customCollections by container.database.collectionsDao().observeCustomCollections().collectAsStateWithLifecycle(initialValue = emptyList())

  val videoContinueWatching by container.database.videoPlaybackDao().observeContinueWatching().collectAsStateWithLifecycle(initialValue = emptyList())
  val videoFavorites by container.database.videoPlaybackDao().observeFavorites().collectAsStateWithLifecycle(initialValue = emptyList())
  val videoHistory by container.database.videoPlaybackDao().observeHistory().collectAsStateWithLifecycle(initialValue = emptyList())
  val videoPlaylists by container.database.videoPlaybackDao().observePlaylists().collectAsStateWithLifecycle(initialValue = emptyList())

  val audioFavorites by container.database.audioLibraryDao().observeFavorites().collectAsStateWithLifecycle(initialValue = emptyList())
  val audioRecent by container.database.audioLibraryDao().observeRecent().collectAsStateWithLifecycle(initialValue = emptyList())
  val audioPlaylists by container.database.audioLibraryDao().observePlaylists().collectAsStateWithLifecycle(initialValue = emptyList())

  val startDest: Any = remember {
    when (settings.startupDestination) {
      StartupDestination.HOME -> HomeRoute
      StartupDestination.CLEAN -> CleanRoute
      StartupDestination.BROWSE -> BrowserRoute("Internal Storage", homeViewModel.defaultInternalRootUri())
    }
  }
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = backStackEntry?.destination

  val isVideoPlayer = currentDest?.hasRoute<VideoPlayerRoute>() == true
  val isFullScreenMedia = isVideoPlayer ||
    currentDest?.hasRoute<AudioPlayerRoute>() == true ||
    currentDest?.hasRoute<AudioSettingsRoute>() == true

  LaunchedEffect(isVideoPlayer) {
    onRouteVideoPlayerChanged(isVideoPlayer)
  }

  LaunchedEffect(currentDest) {
    val routeName = currentDest?.route ?: "unknown"
    container.performanceMonitor.navigation.completeNavigation(routeName)
    container.performanceMonitor.frames.updateUiState("Screen", routeName.substringAfterLast('.'), activity)
  }

  LaunchedEffect(openAudioTrigger) {
    if (openAudioTrigger > 0) {
      navController.navigate(AudioPlayerRoute)
    }
  }

  LaunchedEffect(homeState.statusMessage) {
    homeState.statusMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      homeViewModel.clearStatusMessage()
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val previous = homeState.permissionState
        val refreshed = container.permissionManager.currentState()
        homeViewModel.refreshPermissionsAndStorage()
        if (refreshed.accessLevel != previous.accessLevel ||
          refreshed.allFilesAccessGranted != previous.allFilesAccessGranted
        ) {
          homeViewModel.forceRescan()
        }
        if (currentDest?.hasRoute<BrowserRoute>() == true) {
          browserViewModel.refresh()
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Modal & Operation UI State
  var infoTarget by remember { mutableStateOf<FileItem?>(null) }
  var renameTarget by remember { mutableStateOf<FileItem?>(null) }
  var docPreviewTarget by remember { mutableStateOf<FileItem?>(null) }
  var imagePreviewTarget by remember { mutableStateOf<FileItem?>(null) }
  var transferTargets by remember { mutableStateOf<List<FileItem>>(emptyList()) }
  var selectedTransferMode by remember { mutableStateOf<TransferMode?>(null) }
  var safPurpose by remember { mutableStateOf(SafPickerPurpose.AUTHORIZE_VOLUME) }
  var pendingTrashRestore by remember { mutableStateOf<TrashEntryEntity?>(null) }
  var pendingSafeRestore by remember { mutableStateOf<SafeFolderEntryEntity?>(null) }
  var pendingPostSafeDeleteUri by remember { mutableStateOf<String?>(null) }
  var pendingTrashConsentItem by remember { mutableStateOf<FileItem?>(null) }
  var pendingRestoreConsentTrashId by remember { mutableStateOf<String?>(null) }

  // Activity Result Launchers
  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    homeViewModel.refreshPermissionsAndStorage()
    homeViewModel.forceRescan()
  }

  val intentSenderLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartIntentSenderForResult(),
  ) { result ->
    val ok = result.resultCode == Activity.RESULT_OK
    pendingTrashConsentItem?.let { item ->
      pendingTrashConsentItem = null
      if (ok) {
        scope.launch {
          container.trashManager.recordMediaStoreTrashed(item, settings.trashRetentionDays)
          homeViewModel.forceRescan()
          homeViewModel.postMessage("Moved '${item.name}' to system Trash")
        }
      } else {
        homeViewModel.postMessage("System permission declined; file retained.")
      }
      return@rememberLauncherForActivityResult
    }

    pendingRestoreConsentTrashId?.let { id ->
      pendingRestoreConsentTrashId = null
      if (ok) {
        scope.launch {
          container.trashManager.markRestored(id)
          homeViewModel.forceRescan()
          homeViewModel.postMessage("Restored item from system Trash")
        }
      }
      return@rememberLauncherForActivityResult
    }

    if (ok) {
      homeViewModel.forceRescan()
      cleanViewModel.analyzeStorage()
      browserViewModel.refresh()
      homeViewModel.postMessage("File update completed")
    }
  }

  val safTreeLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocumentTree(),
  ) { treeUri ->
    if (treeUri == null) return@rememberLauncherForActivityResult
    container.safStorageBrowser.takePersistablePermission(treeUri)
    when (safPurpose) {
      SafPickerPurpose.AUTHORIZE_VOLUME -> {
        homeViewModel.persistSafTree(treeUri)
        val label = treeUri.lastPathSegment?.substringAfter(':') ?: "Authorized Folder"
        browserViewModel.openRoot(label.ifBlank { "Folder" }, treeUri.toString())
        navController.navigate(BrowserRoute(label.ifBlank { "Folder" }, treeUri.toString()))
      }
      SafPickerPurpose.COPY_MOVE_DESTINATION -> {
        val items = transferTargets
        val mode = selectedTransferMode
        transferTargets = emptyList()
        selectedTransferMode = null
        if (items.isNotEmpty() && mode != null) {
          if (mode == TransferMode.COPY) {
            container.fileOperationManager.copyFiles(items, treeUri.toString()) {
              homeViewModel.forceRescan()
              browserViewModel.refresh()
            }
          } else {
            container.fileOperationManager.moveFiles(items, treeUri.toString()) {
              homeViewModel.forceRescan()
              browserViewModel.refresh()
            }
          }
        }
      }
      SafPickerPurpose.CONFLICT_ALTERNATE_FOLDER -> {
        pendingConflict?.onChoice?.invoke(com.example.domain.ConflictChoice.CHOOSE_OTHER_DESTINATION, treeUri.toString())
      }
      SafPickerPurpose.TRASH_RESTORE_FOLDER -> {
        val entry = pendingTrashRestore
        pendingTrashRestore = null
        if (entry != null) {
          scope.launch {
            when (val res = container.trashManager.restoreEntry(entry, treeUri)) {
              is RestoreResult.Restored -> {
                homeViewModel.forceRescan()
                homeViewModel.postMessage("Restored '${entry.originalDisplayName}'")
              }
              is RestoreResult.Failed -> homeViewModel.postMessage(res.reason)
              else -> Unit
            }
          }
        }
      }
      SafPickerPurpose.SAFE_RESTORE_FOLDER -> {
        val entry = pendingSafeRestore
        pendingSafeRestore = null
        if (entry != null) {
          scope.launch {
            when (val res = container.safeFolderCryptoManager.restoreToTree(entry, treeUri)) {
              is SafeRestoreOutcome.Restored -> {
                homeViewModel.forceRescan()
                homeViewModel.postMessage("Decrypted and restored '${entry.originalName}'")
              }
              is SafeRestoreOutcome.Failed -> homeViewModel.postMessage(res.reason)
            }
          }
        }
      }
    }
  }

  val safeImportPicker = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isEmpty()) return@rememberLauncherForActivityResult
    scope.launch {
      var success = 0
      var firstOriginalToConfirm: String? = null
      for (uri in uris) {
        val doc = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)
        val name = doc?.name ?: "file_${System.currentTimeMillis()}"
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val size = doc?.length() ?: 0L
        val ext = name.substringAfterLast('.', "")
        val item = FileItem(
          uriString = uri.toString(),
          name = name,
          extension = ext,
          mimeType = mime,
          category = FileCategorizer.categorize(name, mime, "Imported", isDirectory = false),
          sizeBytes = size,
          dateModifiedMillis = System.currentTimeMillis(),
          relativePath = "Imported",
        )
        when (val outcome = container.safeFolderCryptoManager.importFile(item)) {
          is SafeImportOutcome.Imported -> {
            success++
            if (uris.size == 1) firstOriginalToConfirm = outcome.sourceUriToOptionalDelete
          }
          is SafeImportOutcome.Failed -> homeViewModel.postMessage(outcome.reason)
        }
      }
      if (success > 0) {
        homeViewModel.postMessage("Encrypted $success file(s) into Safe Folder")
        if (firstOriginalToConfirm != null) {
          pendingPostSafeDeleteUri = firstOriginalToConfirm
        }
      }
    }
  }

  fun navigateTracked(routeObj: Any, singleTop: Boolean = true) {
    container.performanceMonitor.navigation.startNavigation(routeObj::class.qualifiedName ?: "route")
    navController.navigate(routeObj) {
      launchSingleTop = singleTop
    }
  }

  fun requestAllPermissions() {
    val perms = container.permissionManager.requiredMediaPermissions().toMutableList()
    container.permissionManager.notificationPermissionIfNeeded()?.let { notif ->
      if (!homeState.permissionState.notificationsGranted) perms.add(notif)
    }
    permissionLauncher.launch(perms.toTypedArray())
  }

  fun requestAllFilesAccess() {
    val intent = container.permissionManager.createAllFilesAccessIntent()
    runCatching { context.startActivity(intent) }.onFailure {
      homeViewModel.postMessage("Unable to open All Files Access settings on this device.")
    }
  }

  fun launchExternalViewer(item: FileItem) {
    val intent = homeViewModel.buildExternalOpenIntent(item)
    if (intent == null) {
      homeViewModel.postMessage("File URI is unavailable.")
      return
    }
    val chooser = Intent.createChooser(intent, "Open ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val ok = runCatching { context.startActivity(chooser) }.isSuccess
    if (!ok) {
      homeViewModel.postMessage("No external app installed to open '${item.name}'.")
    }
  }

  fun shareItems(items: List<FileItem>) {
    val intent = homeViewModel.buildShareIntent(items)
    if (intent == null) {
      homeViewModel.postMessage("Nothing shareable selected.")
      return
    }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
      homeViewModel.postMessage("Unable to share selected item(s).")
    }
  }

  fun openFileItem(item: FileItem, siblingList: List<FileItem> = emptyList()) {
    if (item.isDirectory) {
      browserViewModel.openRoot(item.name, item.uriString)
      navigateTracked(BrowserRoute(item.name, item.uriString), singleTop = false)
      return
    }
    homeViewModel.recordRecentFile(item)
    when (item.category) {
      FileCategory.AUDIO -> {
        val audioSiblings = siblingList.filter { it.category == FileCategory.AUDIO && !it.isDirectory }
          .ifEmpty { listOf(item) }
        val tracks = audioSiblings.map {
          AudioTrack(
            uriString = it.uriString,
            title = it.name.substringBeforeLast('.'),
            artist = it.artist ?: "Unknown Artist",
            album = it.album ?: "",
            durationMs = it.durationMs,
            albumId = it.albumId,
          )
        }
        val idx = audioSiblings.indexOfFirst { it.uriString == item.uriString }.coerceAtLeast(0)
        container.audioEngineController.playQueue(tracks, idx)
        navigateTracked(AudioPlayerRoute)
      }
      FileCategory.VIDEOS -> {
        val videoSiblings = siblingList.filter { it.category == FileCategory.VIDEOS && !it.isDirectory }
          .ifEmpty { listOf(item) }
          .map { it.uriString to it.name }
        container.videoPlayerController.openVideo(
          uriString = item.uriString,
          title = item.name,
          playlist = videoSiblings,
          defaultSpeed = settings.videoDefaultSpeed,
          ambientEnabled = settings.videoAmbientLightEnabled,
          performanceMode = settings.performanceMode,
        )
        navigateTracked(VideoPlayerRoute)
      }
      FileCategory.IMAGES -> {
        imagePreviewTarget = item
      }
      FileCategory.DOCUMENTS -> {
        docPreviewTarget = item
      }
      else -> launchExternalViewer(item)
    }
  }

  fun trashOrDeleteItems(items: List<FileItem>) {
    if (items.isEmpty()) return
    scope.launch {
      if (items.size == 1) {
        val target = items.first()
        when (val res = container.trashManager.moveToTrash(target, settings.trashRetentionDays)) {
          is TrashMoveResult.MovedToAppTrash -> {
            homeViewModel.forceRescan()
            browserViewModel.refresh()
            homeViewModel.postMessage("Moved '${target.name}' to Trash")
          }
          is TrashMoveResult.RequiresSystemTrashConsent -> {
            pendingTrashConsentItem = target
            intentSenderLauncher.launch(IntentSenderRequest.Builder(res.pendingIntent).build())
          }
          is TrashMoveResult.Failed -> {
            homeViewModel.postMessage(res.reason)
          }
        }
      } else {
        container.fileOperationManager.deleteFiles(
          items = items,
          onNeedsConsent = { uris ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uris.isNotEmpty()) {
              val pi = MediaStore.createDeleteRequest(context.contentResolver, uris)
              intentSenderLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }
          },
          onCompleted = { deleted, failed ->
            homeViewModel.forceRescan()
            browserViewModel.refresh()
            homeViewModel.postMessage("Deleted $deleted item(s)" + if (failed > 0) ", $failed pending consent" else "")
          },
        )
      }
    }
  }

  fun importFileToSafeFolder(item: FileItem) {
    scope.launch {
      when (val outcome = container.safeFolderCryptoManager.importFile(item)) {
        is SafeImportOutcome.Imported -> {
          homeViewModel.postMessage("Encrypted '${item.name}' in Safe Folder")
          pendingPostSafeDeleteUri = outcome.sourceUriToOptionalDelete
        }
        is SafeImportOutcome.Failed -> homeViewModel.postMessage(outcome.reason)
      }
    }
  }

  val navGraphContent: @Composable (Modifier) -> Unit = { contentModifier ->
    NavHost(
      navController = navController,
      startDestination = startDest,
      modifier = contentModifier,
    ) {
      composable<HomeRoute> {
        LaunchedEffect(Unit) { onHomeDrawn() }
        HomeScreen(
          state = homeState,
          onOpenDrawer = { scope.launch { drawerState.open() } },
          onSearchActiveChange = homeViewModel::setSearchActive,
          onSearchQueryChange = homeViewModel::updateSearchQuery,
          onSearchSubmit = homeViewModel::commitSearchQuery,
          onSearchCategoryFilter = homeViewModel::setSearchCategoryFilter,
          onRemoveSearchHistory = homeViewModel::removeSearchHistoryItem,
          onClearSearchHistory = homeViewModel::clearSearchHistory,
          onRequestPermissions = ::requestAllPermissions,
          onRequestAllFilesAccess = ::requestAllFilesAccess,
          onOpenSystemSettings = { context.startActivity(container.permissionManager.createAppSettingsIntent()) },
          onAuthorizeSafFolder = {
            safPurpose = SafPickerPurpose.AUTHORIZE_VOLUME
            safTreeLauncher.launch(null)
          },
          onRefreshScan = {
            homeViewModel.refreshPermissionsAndStorage()
            homeViewModel.forceRescan()
          },
          onOpenCategory = { cat ->
            if (cat == FileCategory.APPS) navigateTracked(AppsRoute)
            else navigateTracked(CategoryRoute(cat.name), singleTop = false)
          },
          onOpenVolume = { vol ->
            if (vol.requiresSafAuthorization) {
              safPurpose = SafPickerPurpose.AUTHORIZE_VOLUME
              safTreeLauncher.launch(null)
            } else {
              browserViewModel.openRoot(vol.label, vol.rootUriString)
              navigateTracked(BrowserRoute(vol.label, vol.rootUriString), singleTop = false)
            }
          },
          onOpenStarred = { navigateTracked(StarredRoute) },
          onOpenSafeFolder = { navigateTracked(SafeFolderRoute) },
          onOpenCollections = { navigateTracked(CollectionsRoute) },
          onOpenTrash = { navigateTracked(TrashRoute) },
          onOpenFile = { item -> openFileItem(item, homeState.indexedFiles) },
          onShareFile = { item -> shareItems(listOf(item)) },
          onRenameFile = { item -> renameTarget = item },
          onMoveOrCopyFile = { item -> transferTargets = listOf(item) },
          onToggleStarFile = homeViewModel::toggleStarred,
          onMoveToSafeFolder = ::importFileToSafeFolder,
          onTrashOrDeleteFile = { item -> trashOrDeleteItems(listOf(item)) },
          onShowFileInfo = { item -> infoTarget = item },
          onRemoveRecent = homeViewModel::removeFromRecent,
        )
      }

      composable<CleanRoute> {
        CleanScreen(
          state = cleanState,
          confirmBeforeDelete = settings.confirmBeforeCleanDelete,
          onAnalyze = cleanViewModel::analyzeStorage,
          onToggleSelect = cleanViewModel::toggleSelectFile,
          onSelectAllCategory = cleanViewModel::selectAllInCategory,
          onExecuteClean = {
            cleanViewModel.executeCleanup { uris ->
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uris.isNotEmpty()) {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, uris)
                intentSenderLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
              }
            }
          },
          onDismissSummary = cleanViewModel::clearSummary,
        )
      }

      composable<TrashRoute> {
        TrashScreen(
          entries = trashEntries,
          retentionDays = settings.trashRetentionDays,
          onBack = { navController.popBackStack() },
          onRestore = { entry ->
            scope.launch {
              when (val res = container.trashManager.restoreEntry(entry)) {
                is RestoreResult.Restored -> {
                  homeViewModel.forceRescan()
                  homeViewModel.postMessage("Restored '${entry.originalDisplayName}'")
                }
                is RestoreResult.OriginalDestinationMissing -> {
                  pendingTrashRestore = res.entry
                  safPurpose = SafPickerPurpose.TRASH_RESTORE_FOLDER
                  safTreeLauncher.launch(null)
                }
                is RestoreResult.RequiresSystemRestoreConsent -> {
                  pendingRestoreConsentTrashId = entry.trashId
                  intentSenderLauncher.launch(IntentSenderRequest.Builder(res.pendingIntent).build())
                }
                is RestoreResult.Failed -> homeViewModel.postMessage(res.reason)
              }
            }
          },
          onPermanentDelete = { entry ->
            scope.launch {
              container.trashManager.permanentlyDelete(entry)
              homeViewModel.postMessage("Deleted '${entry.originalDisplayName}' permanently")
            }
          },
          onEmptyTrash = {
            scope.launch {
              val removed = container.trashManager.emptyAppTrash()
              homeViewModel.postMessage("Emptied $removed app-managed trash item(s)")
            }
          },
        )
      }

      composable<StarredRoute> {
        StarredScreen(
          starredItems = starredEntities,
          onBack = { navController.popBackStack() },
          onOpenStarred = { item -> openFileItem(item) },
          onShareStarred = { item -> shareItems(listOf(item)) },
          onUnstar = { uri ->
            scope.launch(Dispatchers.IO) { container.database.collectionsDao().unstar(uri) }
          },
        )
      }

      composable<CollectionsRoute> {
        CollectionsOverviewScreen(
          starredCount = starredEntities.size,
          safeFolderCount = safeEntries.size,
          recentFiles = homeState.recentFiles,
          customCollections = customCollections,
          onBack = { navController.popBackStack() },
          onOpenStarred = { navigateTracked(StarredRoute) },
          onOpenSafeFolder = { navigateTracked(SafeFolderRoute) },
          onCreateCollection = { name ->
            scope.launch(Dispatchers.IO) {
              container.database.collectionsDao().createCollection(
                CustomCollectionEntity(name = name, createdAt = System.currentTimeMillis()),
              )
            }
          },
          onDeleteCollection = { id ->
            scope.launch(Dispatchers.IO) {
              container.database.collectionsDao().deleteCollection(id)
            }
          },
        )
      }

      composable<SafeFolderRoute> {
        SafeFolderScreen(
          hasPinConfigured = !settings.safeFolderPinHash.isNullOrBlank() && !settings.safeFolderPinSalt.isNullOrBlank(),
          biometricAvailable = container.biometricAuthHelper.isBiometricAvailable(),
          biometricEnabled = settings.safeFolderBiometricEnabled,
          entries = safeEntries,
          cryptoManager = container.safeFolderCryptoManager,
          onBack = { navController.popBackStack() },
          onSetupPin = { pin ->
            val salt = PinHasher.generateSalt()
            val saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)
            val hash = PinHasher.hashPin(pin, salt)
            scope.launch {
              container.settingsDataStore.update {
                it.copy(safeFolderPinSalt = saltB64, safeFolderPinHash = hash)
              }
            }
          },
          onVerifyPin = { pin ->
            val salt = settings.safeFolderPinSalt ?: return@SafeFolderScreen false
            val expected = settings.safeFolderPinHash ?: return@SafeFolderScreen false
            PinHasher.verifyPin(pin, salt, expected)
          },
          onRequestBiometric = { onSuccess ->
            if (activity != null) {
              container.biometricAuthHelper.authenticate(
                activity = activity,
                onSuccess = onSuccess,
                onError = { err -> homeViewModel.postMessage(err) },
              )
            } else {
              homeViewModel.postMessage("Biometric prompt requires an active window.")
            }
          },
          onToggleBiometric = { enabled ->
            scope.launch {
              container.settingsDataStore.update { it.copy(safeFolderBiometricEnabled = enabled) }
            }
          },
          onImportFilesPicker = {
            safeImportPicker.launch(arrayOf("*/*"))
          },
          onRestoreEntry = { entry ->
            pendingSafeRestore = entry
            safPurpose = SafPickerPurpose.SAFE_RESTORE_FOLDER
            safTreeLauncher.launch(null)
          },
          onDeleteEntry = { entry ->
            scope.launch {
              container.safeFolderCryptoManager.permanentlyDeleteEntry(entry)
              homeViewModel.postMessage("Deleted '${entry.originalName}' from Safe Folder")
            }
          },
        )
      }

      composable<BrowserRoute> { entry ->
        val routeArgs = entry.toRoute<BrowserRoute>()
        LaunchedEffect(routeArgs.rootUri) {
          if (browserState.breadcrumbs.firstOrNull()?.uriString != routeArgs.rootUri) {
            browserViewModel.openRoot(routeArgs.title, routeArgs.rootUri)
          }
        }
        StorageBrowserScreen(
          state = browserState,
          thumbnailsEnabled = settings.thumbnailsEnabled,
          starredUris = homeState.starredUris,
          onBack = { navController.popBackStack() },
          onNavigateUp = browserViewModel::navigateUp,
          onCrumbClick = browserViewModel::navigateToCrumb,
          onOpenFolder = browserViewModel::openDirectory,
          onOpenFile = { item -> openFileItem(item, browserState.items) },
          onToggleLayout = browserViewModel::toggleLayoutMode,
          onSortChange = browserViewModel::setSortSpec,
          onFilterChange = browserViewModel::setFilterQuery,
          onToggleHidden = browserViewModel::toggleShowHidden,
          onRefresh = browserViewModel::refresh,
          onCreateFolder = { name ->
            browserViewModel.createFolder(name) { msg -> homeViewModel.postMessage(msg) }
          },
          onAuthorizeSafFolder = {
            safPurpose = SafPickerPurpose.AUTHORIZE_VOLUME
            safTreeLauncher.launch(null)
          },
          onToggleSelect = browserViewModel::toggleSelection,
          onSelectAll = browserViewModel::selectAll,
          onClearSelection = browserViewModel::clearSelection,
          onShareSelected = ::shareItems,
          onDeleteSelected = ::trashOrDeleteItems,
          onCopyOrMoveSelected = { items -> transferTargets = items },
          onRenameFile = { item -> renameTarget = item },
          onToggleStarFile = homeViewModel::toggleStarred,
          onMoveToSafeFolder = ::importFileToSafeFolder,
          onShowInfo = { item -> infoTarget = item },
          settings = settings,
          hasAllFilesAccess = homeState.permissionState.allFilesAccessGranted,
          isAllFilesAccessSupported = homeState.permissionState.isAllFilesAccessSupported,
          onRequestAllFilesAccess = ::requestAllFilesAccess,
        )
      }

      composable<CategoryRoute> { entry ->
        val args = entry.toRoute<CategoryRoute>()
        val category = runCatching { FileCategory.valueOf(args.categoryName) }.getOrDefault(FileCategory.DOCUMENTS)
        CategoryLibraryScreen(
          category = category,
          allFiles = homeState.indexedFiles,
          thumbnailsEnabled = settings.thumbnailsEnabled,
          defaultLayoutMode = settings.defaultLayoutMode,
          defaultSortSpec = com.example.domain.SortSpec(settings.defaultSortField, settings.defaultSortDirection),
          starredUris = homeState.starredUris,
          videoContinueWatching = videoContinueWatching,
          videoFavorites = videoFavorites,
          videoHistory = videoHistory,
          videoPlaylists = videoPlaylists,
          audioFavorites = audioFavorites,
          audioRecent = audioRecent,
          audioPlaylists = audioPlaylists,
          audioQueue = audioState.queue,
          onBack = { navController.popBackStack() },
          onOpenFile = { item, list -> openFileItem(item, list) },
          onShareFiles = ::shareItems,
          onRenameFile = { item -> renameTarget = item },
          onMoveOrCopyFiles = { items -> transferTargets = items },
          onDeleteFiles = ::trashOrDeleteItems,
          onToggleStarFile = homeViewModel::toggleStarred,
          onMoveToSafeFolder = ::importFileToSafeFolder,
          onShowInfo = { item -> infoTarget = item },
          onPlayAudioQueue = { tracks, idx ->
            container.audioEngineController.playQueue(tracks, idx)
            navigateTracked(AudioPlayerRoute)
          },
          onCreateVideoPlaylist = { name ->
            scope.launch(Dispatchers.IO) {
              container.database.videoPlaybackDao().createPlaylist(VideoPlaylistEntity(name = name, createdAt = System.currentTimeMillis()))
            }
          },
          onCreateAudioPlaylist = { name ->
            scope.launch(Dispatchers.IO) {
              container.database.audioLibraryDao().createPlaylist(AudioPlaylistEntity(name = name, createdAt = System.currentTimeMillis()))
            }
          },
          onClearVideoHistory = {
            scope.launch(Dispatchers.IO) { container.database.videoPlaybackDao().clearHistory() }
          },
          settings = settings,
        )
      }

      composable<AppsRoute> {
        AppsBrowserScreen(
          scanner = container.mediaStoreScanner,
          onBack = { navController.popBackStack() },
        )
      }

      composable<AudioPlayerRoute> {
        val currentTrack = audioState.currentTrack
        val isFav = currentTrack != null && audioFavorites.any { it.uriString == currentTrack.uriString }
        AudioPlayerScreen(
          playbackState = audioState,
          spectrum = audioSpectrum,
          settings = settings,
          isFavorite = isFav,
          onBack = { navController.popBackStack() },
          onTogglePlayPause = container.audioEngineController::togglePlayPause,
          onSeekTo = container.audioEngineController::seekTo,
          onNext = container.audioEngineController::next,
          onPrevious = container.audioEngineController::previous,
          onToggleShuffle = container.audioEngineController::toggleShuffle,
          onCycleRepeat = container.audioEngineController::cycleRepeatMode,
          onToggleFavorite = {
            val t = audioState.currentTrack ?: return@AudioPlayerScreen
            scope.launch(Dispatchers.IO) {
              val dao = container.database.audioLibraryDao()
              if (audioFavorites.any { it.uriString == t.uriString }) {
                dao.removeFavorite(t.uriString)
              } else {
                dao.addFavorite(
                  AudioFavoriteEntity(t.uriString, t.title, t.artist, t.album, t.durationMs, t.albumId, System.currentTimeMillis()),
                )
              }
            }
          },
          onSetSpeedAndPitch = container.audioEngineController::setSpeedAndPitch,
          onSelectTheme = { theme ->
            scope.launch { container.settingsDataStore.update { it.copy(audioPlayerTheme = theme) } }
          },
          onOpenAudioSettings = { navigateTracked(AudioSettingsRoute) },
          onSkipToQueueIndex = container.audioEngineController::skipToQueueIndex,
          onMoveQueueItem = container.audioEngineController::moveQueueItem,
          onRemoveQueueItem = container.audioEngineController::removeFromQueue,
        )
      }

      composable<AudioSettingsRoute> {
        AudioSettingsScreen(
          effectsState = audioEffects,
          settings = settings,
          onBack = { navController.popBackStack() },
          onToggleEqualizer = { en ->
            container.audioEffectController.setEqualizerEnabled(en)
            scope.launch { container.settingsDataStore.update { it.copy(audioEqualizerEnabled = en) } }
          },
          onSelectPreset = { idx ->
            container.audioEffectController.selectPreset(idx)
            scope.launch { container.settingsDataStore.update { it.copy(audioEqualizerPresetIndex = idx) } }
          },
          onSetBandLevel = container.audioEffectController::setBandLevel,
          onSetBassBoost = { str ->
            container.audioEffectController.setBassBoost(str)
            scope.launch { container.settingsDataStore.update { it.copy(audioBassBoostStrength = str) } }
          },
          onSetVirtualizer = { str ->
            container.audioEffectController.setVirtualizer(str)
            scope.launch { container.settingsDataStore.update { it.copy(audioVirtualizerStrength = str) } }
          },
          onResetEffects = container.audioEffectController::resetAll,
          onSelectTheme = { theme ->
            scope.launch { container.settingsDataStore.update { it.copy(audioPlayerTheme = theme) } }
          },
          onToggleVisualizer = { enabled ->
            container.pcmVisualizerAudioProcessor.enabled = enabled
            scope.launch { container.settingsDataStore.update { it.copy(audioVisualizerEnabled = enabled) } }
          },
          onSelectVisualizerStyle = { style ->
            scope.launch { container.settingsDataStore.update { it.copy(audioVisualizerStyle = style) } }
          },
          onToggleGapless = { g ->
            scope.launch { container.settingsDataStore.update { it.copy(audioGaplessEnabled = g) } }
          },
          onSetCrossfadeMs = { ms ->
            scope.launch { container.settingsDataStore.update { it.copy(audioCrossfadeMs = ms) } }
          },
          onSetSleepTimer = { mins ->
            container.audioEngineController.setSleepTimer(mins)
            homeViewModel.postMessage(if (mins == 0) "Sleep timer cleared" else "Sleep timer set for $mins min")
          },
          onToggleResume = { res ->
            scope.launch { container.settingsDataStore.update { it.copy(audioResumeOnLaunch = res) } }
          },
        )
      }

      composable<VideoPlayerRoute> {
        VideoPlayerScreen(
          player = container.videoPlayerController.getOrCreatePlayer(),
          state = videoState,
          settings = settings,
          onBack = {
            container.videoPlayerController.pauseAndPersist()
            navController.popBackStack()
          },
          onTogglePlayPause = container.videoPlayerController::togglePlayPause,
          onSeekTo = container.videoPlayerController::seekTo,
          onSeekBy = container.videoPlayerController::seekBy,
          onSetSpeed = container.videoPlayerController::setSpeed,
          onCycleAspectMode = container.videoPlayerController::cycleAspectMode,
          onToggleRepeat = container.videoPlayerController::toggleRepeat,
          onToggleFavorite = container.videoPlayerController::toggleFavorite,
          onNext = {
            container.videoPlayerController.playNextInList(settings.videoAmbientLightEnabled, settings.performanceMode)
          },
          onPrevious = {
            container.videoPlayerController.playPreviousInList(settings.videoAmbientLightEnabled, settings.performanceMode)
          },
          onSelectAudioLanguage = container.videoPlayerController::selectAudioLanguage,
          onSelectSubtitleLanguage = container.videoPlayerController::selectSubtitleLanguage,
          onEnterPip = onEnterPip,
        )
      }

      composable<SettingsRoute> {
        SettingsScreen(
          settings = settings,
          onBack = { navController.popBackStack() },
          onUpdateSettings = { block ->
            scope.launch {
              container.settingsDataStore.update(block)
              val updated = block(settings)
              container.performanceMonitor.modeController.updateManualMode(updated.performanceMode)
              container.pcmVisualizerAudioProcessor.minUpdateIntervalMs = if (updated.performanceMode) 125L else 42L
            }
          },
          onClearSearchHistory = {
            homeViewModel.clearSearchHistory()
            homeViewModel.postMessage("Search history cleared")
          },
          onOpenAppearance = { navigateTracked(AppearanceRoute) },
          onOpenAudioSettings = { navigateTracked(AudioSettingsRoute) },
          onOpenDiagnostics = { navigateTracked(DiagnosticsRoute) },
          permissionState = homeState.permissionState,
          onRequestAllFilesAccess = ::requestAllFilesAccess,
          onRequestMediaPermissions = ::requestAllPermissions,
          onRefreshPermissions = {
            homeViewModel.refreshPermissionsAndStorage()
            homeViewModel.forceRescan()
            homeViewModel.postMessage("Storage permissions refreshed")
          },
          onAuthorizeSafFolder = {
            safPurpose = SafPickerPurpose.AUTHORIZE_VOLUME
            safTreeLauncher.launch(null)
          },
          onRevokeSafFolder = homeViewModel::revokeSafFolder,
          onOpenAppSettings = { context.startActivity(container.permissionManager.createAppSettingsIntent()) },
          onClearThumbnailCache = {
            scope.launch {
              container.clearThumbnailCache()
              homeViewModel.postMessage("Thumbnail cache cleared")
            }
          },
          onOpenNavigationCustomization = { navigateTracked(NavigationCustomizationRoute) },
        )
      }

      composable<AppearanceRoute> {
        AppearanceScreen(
          settings = settings,
          onBack = { navController.popBackStack() },
          onUpdateSettings = { block ->
            scope.launch { container.settingsDataStore.update(block) }
          },
        )
      }

      composable<NavigationCustomizationRoute> {
        NavigationCustomizationScreen(
          settings = settings,
          onBack = { navController.popBackStack() },
          onUpdateSettings = { block ->
            scope.launch { container.settingsDataStore.update(block) }
          },
        )
      }

      if (BuildConfig.DEBUG) {
        composable<DiagnosticsRoute> {
          PerformanceDiagnosticsScreen(
            state = diagState,
            onBack = { navController.popBackStack() },
            onRefresh = diagViewModel::refreshMemory,
            onResetFrames = diagViewModel::resetFrameCounters,
          )
        }
      }
    }
  }

  val orderedVisibleNavs = remember(settings.navigationOrder, settings.visibleNavDestinations) {
    settings.navigationOrder.filter { it in settings.visibleNavDestinations }
  }

  fun isNavSelected(destId: NavDestinationId): Boolean = when (destId) {
    NavDestinationId.CLEAN -> currentDest?.hasRoute<CleanRoute>() == true
    NavDestinationId.BROWSE -> currentDest?.hasRoute<HomeRoute>() == true
    NavDestinationId.SAFE_FOLDER -> currentDest?.hasRoute<SafeFolderRoute>() == true
    NavDestinationId.COLLECTIONS -> currentDest?.hasRoute<CollectionsRoute>() == true
    NavDestinationId.STARRED -> currentDest?.hasRoute<StarredRoute>() == true
    NavDestinationId.TRASH -> currentDest?.hasRoute<TrashRoute>() == true
    NavDestinationId.SETTINGS -> currentDest?.hasRoute<SettingsRoute>() == true
  }

  fun navigateToNavDestination(destId: NavDestinationId) {
    when (destId) {
      NavDestinationId.CLEAN -> navigateTracked(CleanRoute)
      NavDestinationId.BROWSE -> navigateTracked(HomeRoute)
      NavDestinationId.SAFE_FOLDER -> navigateTracked(SafeFolderRoute)
      NavDestinationId.COLLECTIONS -> navigateTracked(CollectionsRoute)
      NavDestinationId.STARRED -> navigateTracked(StarredRoute)
      NavDestinationId.TRASH -> navigateTracked(TrashRoute)
      NavDestinationId.SETTINGS -> navigateTracked(SettingsRoute)
    }
  }

  val activePrimaryNavIndex = orderedVisibleNavs.indexOfFirst { isNavSelected(it) }

  CompositionLocalProvider(LocalAetherImageLoader provides container.imageLoader) {
    ModalNavigationDrawer(
      drawerState = drawerState,
      gesturesEnabled = !isFullScreenMedia && settings.edgeSwipeDrawerEnabled,
      drawerContent = {
        ModalDrawerSheet(
          drawerContainerColor = tokens.surface,
          modifier = Modifier.testTag("navigation_drawer"),
        ) {
          Column(
            modifier = Modifier
              .verticalScroll(rememberScrollState())
              .padding(16.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
              Image(
                painter = painterResource(id = R.drawable.ic_aether_logo_fg),
                contentDescription = "Aether Files logo",
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(12.dp)),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text("Aether Files", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                Text("Private Storage & Media", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
              }
            }
            HorizontalDivider(color = tokens.borderSubtle)
            Spacer(modifier = Modifier.height(8.dp))

            DrawerItemRow("Home", Icons.Default.Home, currentDest?.hasRoute<HomeRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(HomeRoute)
            }
            DrawerItemRow("Browse Storage", Icons.Default.Folder, currentDest?.hasRoute<BrowserRoute>() == true) {
              scope.launch { drawerState.close() }
              val uri = homeViewModel.defaultInternalRootUri()
              browserViewModel.openRoot("Internal Storage", uri)
              navigateTracked(BrowserRoute("Internal Storage", uri))
            }
            DrawerItemRow("Clean", Icons.Default.CleaningServices, currentDest?.hasRoute<CleanRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(CleanRoute)
            }
            DrawerItemRow("Trash (${trashEntries.size})", Icons.Default.DeleteOutline, currentDest?.hasRoute<TrashRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(TrashRoute)
            }
            DrawerItemRow("Starred (${starredEntities.size})", Icons.Default.Star, currentDest?.hasRoute<StarredRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(StarredRoute)
            }
            DrawerItemRow("Safe Folder (${safeEntries.size})", Icons.Default.Lock, currentDest?.hasRoute<SafeFolderRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(SafeFolderRoute)
            }
            DrawerItemRow("Collections", Icons.Default.CollectionsBookmark, currentDest?.hasRoute<CollectionsRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(CollectionsRoute)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = tokens.borderSubtle)

            DrawerItemRow("Customize Navigation", Icons.Default.Navigation, currentDest?.hasRoute<NavigationCustomizationRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(NavigationCustomizationRoute)
            }
            DrawerItemRow("Appearance", Icons.Default.Palette, currentDest?.hasRoute<AppearanceRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(AppearanceRoute)
            }
            DrawerItemRow("Settings", Icons.Default.Settings, currentDest?.hasRoute<SettingsRoute>() == true) {
              scope.launch { drawerState.close() }
              navigateTracked(SettingsRoute)
            }
            if (BuildConfig.DEBUG) {
              DrawerItemRow("Debug Diagnostics", Icons.Default.BugReport, currentDest?.hasRoute<DiagnosticsRoute>() == true) {
                scope.launch { drawerState.close() }
                navigateTracked(DiagnosticsRoute)
              }
            }
          }
        }
      },
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = !isFullScreenMedia &&
          settings.navigationStyle != NavigationStyle.DRAWER_ONLY &&
          (settings.navigationStyle == NavigationStyle.NAV_RAIL || maxWidth >= 600.dp) &&
          orderedVisibleNavs.isNotEmpty()
        val useBottomBar = !isFullScreenMedia &&
          !useNavRail &&
          settings.navigationStyle == NavigationStyle.BOTTOM_BAR &&
          settings.showBottomNavigation &&
          orderedVisibleNavs.isNotEmpty()

        Scaffold(
          containerColor = tokens.background,
          contentWindowInsets = if (isFullScreenMedia) WindowInsets(0, 0, 0, 0) else WindowInsets.navigationBars,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            if (!isFullScreenMedia && !useNavRail) {
              Column(modifier = Modifier.fillMaxWidth()) {
                OperationsProgressBanner(
                  operations = operations,
                  onCancel = container.fileOperationManager::cancelOperation,
                  onDismissCompleted = container.fileOperationManager::dismissCompletedOperations,
                )
                audioState.currentTrack?.let { track ->
                  MiniAudioPlayerBar(
                    track = track,
                    isPlaying = audioState.isPlaying,
                    onTogglePlayPause = container.audioEngineController::togglePlayPause,
                    onNext = container.audioEngineController::next,
                    onClick = { navigateTracked(AudioPlayerRoute) },
                  )
                }
                if (useBottomBar) {
                  val hasOverflow = orderedVisibleNavs.size > 5
                  val barItems = if (hasOverflow) orderedVisibleNavs.take(4) else orderedVisibleNavs
                  val overflowItems = if (hasOverflow) orderedVisibleNavs.drop(4) else emptyList()
                  var overflowMenuExpanded by remember { mutableStateOf(false) }

                  NavigationBar(
                    containerColor = tokens.surface,
                    modifier = if (settings.compactNavigationBar) Modifier.height(64.dp) else Modifier,
                  ) {
                    barItems.forEach { destId ->
                      val selected = isNavSelected(destId)
                      NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToNavDestination(destId) },
                        icon = { Icon(navDestinationIcon(destId), contentDescription = destId.label) },
                        label = when (settings.navigationLabelMode) {
                          NavigationLabelMode.ALWAYS -> ({ Text(destId.label) })
                          NavigationLabelMode.SELECTED_ONLY -> if (selected) ({ Text(destId.label) }) else null
                          NavigationLabelMode.HIDDEN -> null
                        },
                        alwaysShowLabel = settings.navigationLabelMode == NavigationLabelMode.ALWAYS,
                        modifier = Modifier.testTag(navDestinationTestTag(destId)),
                      )
                    }
                    if (hasOverflow) {
                      NavigationBarItem(
                        selected = overflowItems.any { isNavSelected(it) },
                        onClick = { overflowMenuExpanded = true },
                        icon = {
                          Box {
                            Icon(Icons.Default.MoreHoriz, contentDescription = "More destinations")
                            DropdownMenu(
                              expanded = overflowMenuExpanded,
                              onDismissRequest = { overflowMenuExpanded = false },
                            ) {
                              overflowItems.forEach { extra ->
                                DropdownMenuItem(
                                  text = { Text(extra.label) },
                                  leadingIcon = { Icon(navDestinationIcon(extra), contentDescription = null) },
                                  onClick = {
                                    overflowMenuExpanded = false
                                    navigateToNavDestination(extra)
                                  },
                                )
                              }
                            }
                          }
                        },
                        label = if (settings.navigationLabelMode != NavigationLabelMode.HIDDEN) ({ Text("More") }) else null,
                        modifier = Modifier.testTag("nav_more_overflow"),
                      )
                    }
                  }
                }
              }
            }
          },
        ) { innerPadding ->
          val density = LocalDensity.current
          val tabSwipeThresholdPx = remember(density) { with(density) { 80.dp.toPx() } }
          var tabDragAccum by remember { mutableFloatStateOf(0f) }
          val canTabSwipe = !isFullScreenMedia &&
            settings.horizontalTabSwipeEnabled &&
            activePrimaryNavIndex >= 0 &&
            orderedVisibleNavs.size > 1 &&
            currentDest?.hasRoute<BrowserRoute>() != true &&
            currentDest?.hasRoute<CategoryRoute>() != true

          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding)
              .let { if (!isFullScreenMedia) it.statusBarsPadding() else it }
              .draggable(
                state = rememberDraggableState { delta -> tabDragAccum += delta },
                orientation = Orientation.Horizontal,
                enabled = canTabSwipe,
                onDragStarted = { tabDragAccum = 0f },
                onDragStopped = {
                  if (canTabSwipe) {
                    if (tabDragAccum <= -tabSwipeThresholdPx && activePrimaryNavIndex + 1 < orderedVisibleNavs.size) {
                      navigateToNavDestination(orderedVisibleNavs[activePrimaryNavIndex + 1])
                    } else if (tabDragAccum >= tabSwipeThresholdPx && activePrimaryNavIndex > 0) {
                      navigateToNavDestination(orderedVisibleNavs[activePrimaryNavIndex - 1])
                    }
                  }
                  tabDragAccum = 0f
                },
              ),
          ) {
            if (useNavRail) {
              NavigationRail(
                containerColor = tokens.surface,
                modifier = Modifier.fillMaxHeight(),
              ) {
                orderedVisibleNavs.forEach { destId ->
                  val selected = isNavSelected(destId)
                  NavigationRailItem(
                    selected = selected,
                    onClick = { navigateToNavDestination(destId) },
                    icon = { Icon(navDestinationIcon(destId), contentDescription = destId.label) },
                    label = when (settings.navigationLabelMode) {
                      NavigationLabelMode.ALWAYS -> ({ Text(destId.label) })
                      NavigationLabelMode.SELECTED_ONLY -> if (selected) ({ Text(destId.label) }) else null
                      NavigationLabelMode.HIDDEN -> null
                    },
                    alwaysShowLabel = settings.navigationLabelMode == NavigationLabelMode.ALWAYS,
                    modifier = Modifier.testTag(navDestinationTestTag(destId)),
                  )
                }
              }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
              if (!isFullScreenMedia && useNavRail) {
                OperationsProgressBanner(
                  operations = operations,
                  onCancel = container.fileOperationManager::cancelOperation,
                  onDismissCompleted = container.fileOperationManager::dismissCompletedOperations,
                )
                audioState.currentTrack?.let { track ->
                  MiniAudioPlayerBar(
                    track = track,
                    isPlaying = audioState.isPlaying,
                    onTogglePlayPause = container.audioEngineController::togglePlayPause,
                    onNext = container.audioEngineController::next,
                    onClick = { navigateTracked(AudioPlayerRoute) },
                  )
                }
              }
              navGraphContent(Modifier.weight(1f).fillMaxWidth())
            }
          }
        }
      }
    }
  }

  // Global Interactive Dialogs
  infoTarget?.let { target ->
    FileInfoDialog(item = target, onDismiss = { infoTarget = null })
  }

  renameTarget?.let { target ->
    TextInputDialog(
      title = "Rename File",
      initialValue = target.name,
      label = "New filename",
      confirmLabel = "Rename",
      onConfirm = { newName ->
        renameTarget = null
        container.fileOperationManager.renameFile(target, newName) { res ->
          res.onSuccess {
            homeViewModel.forceRescan()
            browserViewModel.refresh()
            homeViewModel.postMessage("Renamed to '$newName'")
          }.onFailure { err ->
            homeViewModel.postMessage(err.message ?: "Rename failed")
          }
        }
      },
      onDismiss = { renameTarget = null },
    )
  }

  if (transferTargets.isNotEmpty() && selectedTransferMode == null) {
    AlertDialog(
      onDismissRequest = { transferTargets = emptyList() },
      title = { Text("Copy or Move ${transferTargets.size} item(s)") },
      text = {
        Text("Choose whether to keep a duplicate in the original location (Copy) or transfer and verify before removing the original (Move).")
      },
      confirmButton = {
        Button(onClick = { selectedTransferMode = TransferMode.COPY }) {
          Text("Copy")
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { selectedTransferMode = TransferMode.MOVE }) {
            Text("Move")
          }
          TextButton(onClick = { transferTargets = emptyList() }) {
            Text("Cancel")
          }
        }
      },
    )
  }

  if (transferTargets.isNotEmpty() && selectedTransferMode != null) {
    val mode = selectedTransferMode!!
    DestinationFolderDialog(
      title = if (mode == TransferMode.COPY) "Copy to…" else "Move to…",
      volumes = homeState.storageVolumes,
      onSelectDestinationUri = { destUri ->
        val items = transferTargets
        transferTargets = emptyList()
        selectedTransferMode = null
        if (mode == TransferMode.COPY) {
          container.fileOperationManager.copyFiles(items, destUri) {
            homeViewModel.forceRescan()
            browserViewModel.refresh()
          }
        } else {
          container.fileOperationManager.moveFiles(items, destUri) {
            homeViewModel.forceRescan()
            browserViewModel.refresh()
          }
        }
      },
      onPickSafFolder = {
        safPurpose = SafPickerPurpose.COPY_MOVE_DESTINATION
        safTreeLauncher.launch(null)
      },
      onDismiss = {
        transferTargets = emptyList()
        selectedTransferMode = null
      },
    )
  }

  pendingConflict?.let { conflict ->
    ConflictResolutionDialog(
      request = conflict,
      onPickAlternateDestination = {
        safPurpose = SafPickerPurpose.CONFLICT_ALTERNATE_FOLDER
        safTreeLauncher.launch(null)
      },
    )
  }

  docPreviewTarget?.let { doc ->
    InternalDocumentViewerDialog(
      item = doc,
      onOpenExternal = {
        docPreviewTarget = null
        launchExternalViewer(doc)
      },
      onDismiss = { docPreviewTarget = null },
    )
  }

  imagePreviewTarget?.let { img ->
    AlertDialog(
      onDismissRequest = { imagePreviewTarget = null },
      title = { Text(img.name, style = MaterialTheme.typography.titleMedium) },
      text = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          AsyncImage(
            model = ImageRequest.Builder(context).data(Uri.parse(img.uriString)).size(1024).build(),
            imageLoader = container.imageLoader,
            contentDescription = img.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 380.dp)
              .clip(RoundedCornerShape(12.dp)),
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "${FormatUtils.formatBytes(img.sizeBytes)} · ${if (img.width > 0) "${img.width}×${img.height}" else "Image"}",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          imagePreviewTarget = null
          launchExternalViewer(img)
        }) {
          Text("Open External")
        }
      },
      dismissButton = {
        TextButton(onClick = { imagePreviewTarget = null }) {
          Text("Close")
        }
      },
    )
  }

  pendingPostSafeDeleteUri?.let { originalUri ->
    ConfirmActionDialog(
      title = "Remove unencrypted original?",
      message = "Your file has been encrypted and tag-verified inside Safe Folder. Remove the original unencrypted copy?",
      confirmLabel = "Remove Original",
      isDestructive = true,
      onConfirm = {
        pendingPostSafeDeleteUri = null
        scope.launch {
          val deleted = container.safeFolderCryptoManager.deleteOriginalAfterUserConfirm(originalUri)
          if (deleted) {
            homeViewModel.forceRescan()
            homeViewModel.postMessage("Unencrypted original removed")
          } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
              val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(Uri.parse(originalUri)))
              intentSenderLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            } else {
              homeViewModel.postMessage("System declined deleting original; encrypted copy remains in Safe Folder.")
            }
          }
        }
      },
      onDismiss = { pendingPostSafeDeleteUri = null },
    )
  }
}

@Composable
private fun DrawerItemRow(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
) {
  NavigationDrawerItem(
    label = { Text(label) },
    icon = { Icon(icon, contentDescription = null) },
    selected = selected,
    onClick = onClick,
    modifier = Modifier.padding(vertical = 2.dp),
  )
}

private fun navDestinationIcon(id: NavDestinationId): androidx.compose.ui.graphics.vector.ImageVector = when (id) {
  NavDestinationId.CLEAN -> Icons.Default.CleaningServices
  NavDestinationId.BROWSE -> Icons.Default.Home
  NavDestinationId.SAFE_FOLDER -> Icons.Default.Lock
  NavDestinationId.COLLECTIONS -> Icons.Default.CollectionsBookmark
  NavDestinationId.STARRED -> Icons.Default.Star
  NavDestinationId.TRASH -> Icons.Default.DeleteOutline
  NavDestinationId.SETTINGS -> Icons.Default.Settings
}

private fun navDestinationTestTag(id: NavDestinationId): String = when (id) {
  NavDestinationId.CLEAN -> "nav_clean"
  NavDestinationId.BROWSE -> "nav_browse"
  NavDestinationId.SAFE_FOLDER -> "nav_safe"
  NavDestinationId.COLLECTIONS -> "nav_collections"
  NavDestinationId.STARRED -> "nav_starred"
  NavDestinationId.TRASH -> "nav_trash"
  NavDestinationId.SETTINGS -> "nav_settings"
}
