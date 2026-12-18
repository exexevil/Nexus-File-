package com.example.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

enum class StorageAccessLevel {
  FULL_MEDIA,
  PARTIAL_MEDIA,
  DENIED,
}

data class PermissionState(
  val accessLevel: StorageAccessLevel,
  val imagesGranted: Boolean,
  val videoGranted: Boolean,
  val audioGranted: Boolean,
  val notificationsGranted: Boolean,
  val persistedTreeCount: Int,
) {
  val hasAnyMediaAccess: Boolean
    get() = accessLevel != StorageAccessLevel.DENIED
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

  fun currentState(): PermissionState {
    val images = isMediaImagesGranted()
    val video = isMediaVideoGranted()
    val audio = isMediaAudioGranted()
    val visualSelected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
      isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

    val level = when {
      images && video && audio -> StorageAccessLevel.FULL_MEDIA
      images || video || audio || visualSelected -> StorageAccessLevel.PARTIAL_MEDIA
      else -> StorageAccessLevel.DENIED
    }

    val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      isGranted(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      true
    }

    val treeCount = context.contentResolver.persistedUriPermissions.count { it.isReadPermission }

    return PermissionState(
      accessLevel = level,
      imagesGranted = images || visualSelected,
      videoGranted = video || visualSelected,
      audioGranted = audio,
      notificationsGranted = notifications,
      persistedTreeCount = treeCount,
    )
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

  fun createAppSettingsIntent(): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
}
