package com.example.feature.collections

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.core.ui.ConfirmActionDialog
import com.example.core.ui.EmptyStateView
import com.example.core.ui.TextInputDialog
import com.example.database.CustomCollectionEntity
import com.example.database.RecentFileEntity
import com.example.database.SafeFolderEntryEntity
import com.example.database.StarredFileEntity
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.FormatUtils
import com.example.security.SafeFolderCryptoManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredScreen(
  starredItems: List<StarredFileEntity>,
  onBack: () -> Unit,
  onOpenStarred: (FileItem) -> Unit,
  onShareStarred: (FileItem) -> Unit,
  onUnstar: (String) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Starred (${starredItems.size})", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    if (starredItems.isEmpty()) {
      EmptyStateView(
        icon = Icons.Default.Star,
        title = "No Starred files",
        subtitle = "Star important documents, photos, or media from any file menu for instant access.",
        modifier = Modifier
          .fillMaxSize()
          .padding(padding),
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .testTag("starred_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(starredItems, key = { it.uriString }) { item ->
          val fileItem = FileItem(
            uriString = item.uriString,
            name = item.name,
            extension = item.name.substringAfterLast('.', ""),
            mimeType = item.mimeType,
            category = runCatching { FileCategory.valueOf(item.category) }.getOrDefault(FileCategory.OTHER),
            sizeBytes = item.sizeBytes,
            dateModifiedMillis = item.starredAt,
            relativePath = item.relativePath,
          )
          AetherGlassCard(
            onClick = { onOpenStarred(fileItem) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Star, contentDescription = null, tint = tokens.warning)
              Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                Text(
                  text = "${FormatUtils.formatBytes(item.sizeBytes)} · ${item.relativePath.ifBlank { "Device" }}",
                  style = MaterialTheme.typography.bodySmall,
                  color = tokens.textSecondary,
                )
              }
              IconButton(onClick = { onShareStarred(fileItem) }) {
                Icon(Icons.Default.Share, contentDescription = "Share ${item.name}", tint = tokens.textSecondary)
              }
              IconButton(onClick = { onUnstar(item.uriString) }) {
                Icon(Icons.Default.Star, contentDescription = "Remove ${item.name} from Starred", tint = tokens.warning)
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsOverviewScreen(
  starredCount: Int,
  safeFolderCount: Int,
  recentFiles: List<RecentFileEntity>,
  customCollections: List<CustomCollectionEntity>,
  onBack: () -> Unit,
  onOpenStarred: () -> Unit,
  onOpenSafeFolder: () -> Unit,
  onCreateCollection: (String) -> Unit,
  onDeleteCollection: (Long) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  var showCreateDialog by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Collections", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { showCreateDialog = true }) {
            Icon(Icons.Default.Add, contentDescription = "Create collection")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        AetherGlassCard(onClick = onOpenStarred, modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Star, contentDescription = null, tint = tokens.warning)
            Column(modifier = Modifier.padding(start = 12.dp)) {
              Text("Starred", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
              Text("$starredCount pinned items", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
          }
        }
      }
      item {
        AetherGlassCard(onClick = onOpenSafeFolder, modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = tokens.primaryAccent)
            Column(modifier = Modifier.padding(start = 12.dp)) {
              Text("Safe Folder", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
              Text("$safeFolderCount encrypted items (AES-256-GCM)", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
          }
        }
      }
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CollectionsBookmark, contentDescription = null, tint = tokens.secondaryAccent)
            Column(modifier = Modifier.padding(start = 12.dp)) {
              Text("Recently Opened", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
              Text("${recentFiles.size} recent entries tracked locally", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
            }
          }
        }
      }
      if (customCollections.isNotEmpty()) {
        item {
          Text("Custom Collections", style = MaterialTheme.typography.titleSmall, color = tokens.textSecondary)
        }
        items(customCollections, key = { it.id }) { col ->
          AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.CollectionsBookmark, contentDescription = null, tint = tokens.primaryAccent)
              Text(
                text = col.name,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.textPrimary,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
              )
              IconButton(onClick = { onDeleteCollection(col.id) }) {
                Icon(Icons.Default.DeleteForever, contentDescription = "Delete collection ${col.name}", tint = tokens.danger)
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    TextInputDialog(
      title = "New Collection",
      initialValue = "",
      label = "Collection name",
      confirmLabel = "Create",
      onConfirm = { name ->
        showCreateDialog = false
        onCreateCollection(name)
      },
      onDismiss = { showCreateDialog = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeFolderScreen(
  hasPinConfigured: Boolean,
  biometricAvailable: Boolean,
  biometricEnabled: Boolean,
  entries: List<SafeFolderEntryEntity>,
  cryptoManager: SafeFolderCryptoManager,
  onBack: () -> Unit,
  onSetupPin: (String) -> Unit,
  onVerifyPin: (String) -> Boolean,
  onRequestBiometric: (onSuccess: () -> Unit) -> Unit,
  onToggleBiometric: (Boolean) -> Unit,
  onImportFilesPicker: () -> Unit,
  onRestoreEntry: (SafeFolderEntryEntity) -> Unit,
  onDeleteEntry: (SafeFolderEntryEntity) -> Unit,
) {
  val context = LocalContext.current
  val tokens = LocalAetherTokens.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var unlocked by remember { mutableStateOf(false) }
  var pinInput by remember { mutableStateOf("") }
  var confirmPinInput by remember { mutableStateOf("") }
  var authError by remember { mutableStateOf<String?>(null) }
  var showSecurityInfo by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<SafeFolderEntryEntity?>(null) }

  // Auto-lock when app goes to background or user leaves Safe Folder
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) {
        unlocked = false
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)

    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      unlocked = false
    }
  }

  DisposableEffect(context, unlocked) {
    val activity = context as? Activity
    if (unlocked) {
      activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    onDispose {
      activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
  }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Safe Folder", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { showSecurityInfo = true }) {
            Icon(Icons.Default.Info, contentDescription = "Security and recovery info")
          }
          if (unlocked) {
            IconButton(onClick = { unlocked = false }) {
              Icon(Icons.Default.Lock, contentDescription = "Lock Safe Folder")
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    if (!unlocked) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .verticalScroll(rememberScrollState())
          .padding(20.dp)
          .testTag("safe_folder_lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_vault_banner),
          contentDescription = "Encrypted Safe Folder",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(20.dp)),
        )
        Text(
          text = if (hasPinConfigured) "Enter PIN to unlock" else "Create a 4–12 digit Safe Folder PIN",
          style = MaterialTheme.typography.titleMedium,
          color = tokens.textPrimary,
        )
        Text(
          text = "Files are encrypted locally with Android Keystore AES-256-GCM and excluded from search, recent files, and cloud backups.",
          style = MaterialTheme.typography.bodySmall,
          color = tokens.textSecondary,
        )
        OutlinedTextField(
          value = pinInput,
          onValueChange = { if (it.length <= 12 && it.all { ch -> ch.isDigit() }) pinInput = it },
          label = { Text("PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("safe_pin_input"),
        )
        if (!hasPinConfigured) {
          OutlinedTextField(
            value = confirmPinInput,
            onValueChange = { if (it.length <= 12 && it.all { ch -> ch.isDigit() }) confirmPinInput = it },
            label = { Text("Confirm PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("safe_pin_confirm_input"),
          )
        }
        authError?.let { err ->
          Text(err, style = MaterialTheme.typography.bodySmall, color = tokens.danger)
        }
        Button(
          onClick = {
            if (!hasPinConfigured) {
              if (pinInput.length < 4) {
                authError = "PIN must be at least 4 digits."
              } else if (pinInput != confirmPinInput) {
                authError = "PIN entries do not match."
              } else {
                onSetupPin(pinInput)
                authError = null
                pinInput = ""
                confirmPinInput = ""
                unlocked = true
              }
            } else {
              if (onVerifyPin(pinInput)) {
                authError = null
                pinInput = ""
                unlocked = true
              } else {
                authError = "Incorrect PIN."
              }
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("safe_unlock_button"),
        ) {
          Icon(Icons.Default.LockOpen, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (hasPinConfigured) "Unlock" else "Create Vault PIN")
        }

        if (hasPinConfigured && biometricAvailable && biometricEnabled) {
          OutlinedButton(
            onClick = {
              onRequestBiometric {
                authError = null
                unlocked = true
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.Fingerprint, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Unlock with Biometrics")
          }
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .testTag("safe_folder_unlocked"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(onClick = onImportFilesPicker, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Encrypt File Into Vault")
          }
          if (biometricAvailable) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 12.dp),
            ) {
              Text("Biometric", style = MaterialTheme.typography.bodySmall)
              Switch(
                checked = biometricEnabled,
                onCheckedChange = onToggleBiometric,
                modifier = Modifier.padding(start = 6.dp),
              )
            }
          }
        }

        if (entries.isEmpty()) {
          EmptyStateView(
            icon = Icons.Default.Lock,
            title = "Safe Folder is empty",
            subtitle = "Import files to store them with AES-256-GCM authenticated encryption inside app-private noBackup storage.",
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(entries, key = { it.entryId }) { entry ->
              SafeEntryRow(
                entry = entry,
                cryptoManager = cryptoManager,
                onRestore = { onRestoreEntry(entry) },
                onDelete = { pendingDelete = entry },
              )
            }
          }
        }
      }
    }
  }

  if (showSecurityInfo) {
    AlertDialog(
      onDismissRequest = { showSecurityInfo = false },
      title = { Text("Safe Folder Security & Limits") },
      text = {
        Text(
          "• Encryption: Files and thumbnails are encrypted with a 256-bit AES-GCM key managed by Android Keystore.\n" +
            "• Local-Only Storage: Encrypted files reside strictly inside this app's noBackup directory and are excluded from backups and search.\n" +
            "• Recovery Limitation: If you forget your PIN (and biometrics are disabled/unavailable), clear app data, or uninstall Aether Files, encrypted files cannot be recovered by anyone.\n" +
            "• Verified Import: Originals are never deleted automatically before encryption and tag verification succeed.",
          style = MaterialTheme.typography.bodySmall,
        )
      },
      confirmButton = {
        TextButton(onClick = { showSecurityInfo = false }) { Text("Understood") }
      },
    )
  }

  pendingDelete?.let { entry ->
    ConfirmActionDialog(
      title = "Permanently delete encrypted file?",
      message = "Delete '${entry.originalName}' from Safe Folder forever? This cannot be recovered.",
      confirmLabel = "Delete Forever",
      isDestructive = true,
      onConfirm = {
        pendingDelete = null
        onDeleteEntry(entry)
      },
      onDismiss = { pendingDelete = null },
    )
  }
}

@Composable
private fun SafeEntryRow(
  entry: SafeFolderEntryEntity,
  cryptoManager: SafeFolderCryptoManager,
  onRestore: () -> Unit,
  onDelete: () -> Unit,
) {
  val tokens = LocalAetherTokens.current
  var thumbBitmap by remember(entry.entryId) { mutableStateOf<android.graphics.Bitmap?>(null) }

  LaunchedEffect(entry.entryId) {
    if (entry.encryptedThumbName != null) {
      val bytes = cryptoManager.decryptThumbnail(entry)
      if (bytes != null) {
        thumbBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      }
    }
  }

  AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        val bmp = thumbBitmap
        if (bmp != null) {
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = entry.originalName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(Icons.Default.Lock, contentDescription = null, tint = tokens.primaryAccent)
        }
      }
      Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Text(entry.originalName, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
        Text(
          text = "${FormatUtils.formatBytes(entry.originalSizeBytes)} · Encrypted ${FormatUtils.formatDate(entry.importedAt)}",
          style = MaterialTheme.typography.bodySmall,
          color = tokens.textSecondary,
        )
      }
      IconButton(onClick = onRestore) {
        Icon(Icons.Default.Restore, contentDescription = "Restore ${entry.originalName}", tint = tokens.success)
      }
      IconButton(onClick = onDelete) {
        Icon(Icons.Default.DeleteForever, contentDescription = "Delete ${entry.originalName}", tint = tokens.danger)
      }
    }
  }
}
