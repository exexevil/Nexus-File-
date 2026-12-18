package com.example.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class StorageAccessLevel {
  ALL_FILES,
  FULL_MEDIA,
  PARTIAL_MEDIA,
  DENIED,
}

data class PersistedSafFolder(
  val uriString: String,
  val label: String,
  val canWrite: Boolean,
)

data class PermissionState(
  val accessLevel: StorageAccessLevel,
  val imagesGranted: Boolean,
  val videoGranted: Boolean,
  val audioGranted: Boolean,
  val notificationsGranted: Boolean,
  val persistedTreeCount: Int,
  val allFilesAccessGranted: Boolean = false,
  val isAllFilesAccessSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
  val persistedSafFolders: List<PersistedSafFolder> = emptyList(),
) {
  val hasAnyMediaAccess: Boolean
    get() = allFilesAccessGranted || accessLevel != StorageAccessLevel.DENIED

  val hasFullFileManagementAccess: Boolean
    get() = allFilesAccessGranted ||
      (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && accessLevel == StorageAccessLevel.FULL_MEDIA)
}

class StoragePermissionManager(private val context: Context) {

  fun requiredMediaPermissions(): Array<String> {
    return when {
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
      )
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
      )
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
      )
      else -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
      )
    }
  }

  fun notificationPermissionIfNeeded(): String? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.POST_NOTIFICATIONS
    } else {
      null
    }
  }

  fun hasAllFilesAccess(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
    } else {
      isGranted(Manifest.permission.READ_EXTERNAL_STORAGE) &&
        isGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
  }

  fun currentState(): PermissionState {
    val allFiles = hasAllFilesAccess()
    val images = allFiles || isMediaImagesGranted()
    val video = allFiles || isMediaVideoGranted()
    val audio = allFiles || isMediaAudioGranted()
    val visualSelected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
      isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

    val level = when {
      allFiles -> StorageAccessLevel.ALL_FILES
      images && video && audio -> StorageAccessLevel.FULL_MEDIA
      images || video || audio || visualSelected -> StorageAccessLevel.PARTIAL_MEDIA
      else -> StorageAccessLevel.DENIED
    }

    val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      isGranted(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      true
    }

    val persisted = context.contentResolver.persistedUriPermissions
      .filter { it.isReadPermission }
      .map { perm ->
        val label = perm.uri.lastPathSegment?.substringAfter(':')?.ifBlank { "Authorized Folder" }
          ?: perm.uri.toString()
        PersistedSafFolder(
          uriString = perm.uri.toString(),
          label = label,
          canWrite = perm.isWritePermission,
        )
      }

    return PermissionState(
      accessLevel = level,
      allFilesAccessGranted = allFiles,
      isAllFilesAccessSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
      imagesGranted = images || visualSelected,
      videoGranted = video || visualSelected,
      audioGranted = audio,
      notificationsGranted = notifications,
      persistedTreeCount = persisted.size,
      persistedSafFolders = persisted,
    )
  }

  fun revokeSafFolder(uriString: String) {
    runCatching {
      val uri = Uri.parse(uriString)
      context.contentResolver.releasePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
      )
    }
  }

  private fun isMediaImagesGranted(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      isGranted(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
      isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
  }

  private fun isMediaVideoGranted(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      isGranted(Manifest.permission.READ_MEDIA_VIDEO)
    } else {
      isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
  }

  private fun isMediaAudioGranted(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      isGranted(Manifest.permission.READ_MEDIA_AUDIO)
    } else {
      isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
  }

  private fun isGranted(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
  }

  fun createAllFilesAccessIntent(): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val packageIntent = Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (packageIntent.resolveActivity(context.packageManager) != null) {
        packageIntent
      } else {
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    } else {
      createAppSettingsIntent()
    }
  }

  fun createAppSettingsIntent(): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
}
