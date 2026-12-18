package com.example.feature.categories

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.core.ui.EmptyStateView
import com.example.core.ui.LoadingStateView
import com.example.domain.FormatUtils
import com.example.domain.InstalledAppInfo
import com.example.storage.MediaStoreScanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsBrowserScreen(
  scanner: MediaStoreScanner,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val tokens = LocalAetherTokens.current
  var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var query by remember { mutableStateOf("") }
  var includeSystem by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    isLoading = true
    apps = scanner.queryInstalledApps()
    isLoading = false
  }

  val filtered = remember(apps, query, includeSystem) {
    apps.filter { app ->
      (includeSystem || !app.isSystemApp) &&
        (query.isBlank() ||
          app.appName.contains(query, ignoreCase = true) ||
          app.packageName.contains(query, ignoreCase = true))
    }
  }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Installed Apps", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "${filtered.size} visible applications",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("apps_browser_screen"),
    ) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search installed apps or package…") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp),
      )
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = !includeSystem,
          onClick = { includeSystem = false },
          label = { Text("User Apps") },
        )
        FilterChip(
          selected = includeSystem,
          onClick = { includeSystem = true },
          label = { Text("Include System") },
        )
      }

      when {
        isLoading -> LoadingStateView("Reading installed launcher apps…")
        filtered.isEmpty() -> EmptyStateView(
          icon = Icons.Default.Apps,
          title = "No matching applications",
          subtitle = "Android package visibility limits apps to launcher-declared packages.",
        )
        else -> {
          LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(filtered, key = { it.packageName }) { app ->
              AppRowCard(
                app = app,
                onOpenApp = {
                  context.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                  }
                },
                onOpenSettings = {
                  val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${app.packageName}"),
                  ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  context.startActivity(intent)
                },
                onUninstall = {
                  @Suppress("DEPRECATION")
                  val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  runCatching { context.startActivity(intent) }
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AppRowCard(
  app: InstalledAppInfo,
  onOpenApp: () -> Unit,
  onOpenSettings: () -> Unit,
  onUninstall: () -> Unit,
) {
  val context = LocalContext.current
  val tokens = LocalAetherTokens.current
  val iconBitmap: Bitmap? = remember(app.packageName) {
    runCatching { context.packageManager.getApplicationIcon(app.packageName).toBitmap(96, 96) }.getOrNull()
  }

  AetherGlassCard(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (iconBitmap != null) {
        Image(
          bitmap = iconBitmap.asImageBitmap(),
          contentDescription = app.appName,
          modifier = Modifier.size(44.dp),
        )
      } else {
        Icon(Icons.Default.Apps, contentDescription = app.appName, modifier = Modifier.size(44.dp), tint = tokens.primaryAccent)
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(app.appName, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
        Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "v${app.versionName} · ${app.categoryLabel} · APK ${FormatUtils.formatBytes(app.apkSizeBytes)}",
          style = MaterialTheme.typography.labelSmall,
          color = tokens.textSecondary,
        )
      }
      IconButton(onClick = onOpenApp) {
        Icon(Icons.Default.OpenInNew, contentDescription = "Launch ${app.appName}", tint = tokens.primaryAccent)
      }
      IconButton(onClick = onOpenSettings) {
        Icon(Icons.Default.Settings, contentDescription = "App info ${app.appName}", tint = tokens.textSecondary)
      }
      if (!app.isSystemApp) {
        IconButton(onClick = onUninstall) {
          Icon(Icons.Default.DeleteOutline, contentDescription = "Uninstall ${app.appName}", tint = tokens.danger)
        }
      }
    }
  }
}
