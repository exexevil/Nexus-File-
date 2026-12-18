package com.example.storage

import android.app.usage.StorageStatsManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import com.example.core.permissions.StoragePermissionManager
import com.example.domain.FileCategorizer
import com.example.domain.FileCategory
import com.example.domain.FileItem
import com.example.domain.InstalledAppInfo
import com.example.domain.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MediaStoreScanner(
  private val context: Context,
  private val permissionManager: StoragePermissionManager,
) {

  suspend fun scanAccessibleFiles(includeHidden: Boolean): List<FileItem> = withContext(Dispatchers.IO) {
    val state = permissionManager.currentState()
    if (!state.hasAnyMediaAccess) {
      return@withContext emptyList()
    }

    val collected = LinkedHashMap<String, FileItem>()
    val resolver = context.contentResolver

    if (state.imagesGranted) {
      queryImages(resolver, includeHidden).forEach { collected[it.uriString] = it }
    }
    if (state.videoGranted) {
      queryVideos(resolver, includeHidden).forEach { collected[it.uriString] = it }
    }
    if (state.audioGranted) {
      queryAudio(resolver, includeHidden).forEach { collected[it.uriString] = it }
    }
    // Downloads & Files (documents/archives) accessible via MediaStore
    queryDownloadsAndDocuments(resolver, includeHidden).forEach { item ->
      collected.putIfAbsent(item.uriString, item)
    }

    // When All Files Access is granted, also index shared-storage non-MediaStore files
    // (e.g. APKs, archives, custom folders) while skipping OS-restricted /Android/data & /Android/obb.
    if (state.allFilesAccessGranted) {
      val root = Environment.getExternalStorageDirectory()
      scanSharedStorageFallback(root, includeHidden, collected)
    }

    collected.values.toList()
  }

  private fun scanSharedStorageFallback(
    root: File,
    includeHidden: Boolean,
    collected: LinkedHashMap<String, FileItem>,
    maxEntries: Int = 1200,
  ) {
    if (!root.exists() || !root.isDirectory || !root.canRead()) return
    val existingNamesAndSizes = collected.values
      .mapTo(HashSet()) { "${it.name}|${it.sizeBytes}" }
    val queue = ArrayDeque<Pair<File, Int>>()
    queue.add(root to 0)
    var added = 0
    val rootPath = root.absolutePath.trimEnd('/')

    while (queue.isNotEmpty() && added < maxEntries) {
      val (dir, depth) = queue.removeFirst()
      val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
      for (child in children) {
        val name = child.name
        val hidden = name.startsWith(".")
        if (!includeHidden && hidden) continue
        val path = child.absolutePath
        if (isOsRestrictedAndroidPath(path, rootPath)) continue
        if (child.isDirectory) {
          if (depth < 3) queue.add(child to depth + 1)
          continue
        }
        val size = child.length().coerceAtLeast(0L)
        if ("$name|$size" in existingNamesAndSizes) continue
        val uriString = Uri.fromFile(child).toString()
        if (collected.containsKey(uriString)) continue
        val relPath = path.removePrefix(rootPath).trimStart('/')
        val parentRel = relPath.substringBeforeLast('/', "")
        val ext = FileCategorizer.extractExtension(name)
        val mime = guessMime(ext)
        val cat = FileCategorizer.categorize(name = name, mimeType = mime, relativePath = parentRel, isDirectory = false)
        collected[uriString] = FileItem(
          uriString = uriString,
          name = name,
          extension = ext,
          mimeType = mime,
          category = if (FileCategorizer.isDownloadPath(parentRel) && cat == FileCategory.OTHER) FileCategory.DOWNLOADS else cat,
          sizeBytes = size,
          dateModifiedMillis = child.lastModified(),
          relativePath = parentRel,
          bucketName = dir.name,
          isHidden = hidden,
          isMediaStoreItem = false,
        )
        added++
        if (added >= maxEntries) break
      }
    }
  }

  private fun isOsRestrictedAndroidPath(path: String, rootPath: String): Boolean {
    val rel = path.removePrefix(rootPath).trimStart('/').lowercase()
    return rel == "android/data" || rel.startsWith("android/data/") ||
      rel == "android/obb" || rel.startsWith("android/obb/")
  }

  private fun guessMime(ext: String): String = when (ext.lowercase()) {
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "bmp" -> "image/bmp"
    "heic", "heif" -> "image/heic"
    "mp4", "m4v" -> "video/mp4"
    "mkv" -> "video/x-matroska"
    "webm" -> "video/webm"
    "mov" -> "video/quicktime"
    "avi" -> "video/x-msvideo"
    "mp3" -> "audio/mpeg"
    "flac" -> "audio/flac"
    "wav" -> "audio/wav"
    "m4a" -> "audio/mp4"
    "pdf" -> "application/pdf"
    "txt", "log", "md", "csv", "json", "xml" -> "text/plain"
    "zip" -> "application/zip"
    "apk" -> "application/vnd.android.package-archive"
    else -> "application/octet-stream"
  }

  private fun queryImages(resolver: ContentResolver, includeHidden: Boolean): List<FileItem> {
    val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
      add(MediaStore.Images.Media._ID)
      add(MediaStore.Images.Media.DISPLAY_NAME)
      add(MediaStore.Images.Media.MIME_TYPE)
      add(MediaStore.Images.Media.SIZE)
      add(MediaStore.Images.Media.DATE_MODIFIED)
      add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
      add(MediaStore.Images.Media.WIDTH)
      add(MediaStore.Images.Media.HEIGHT)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.Images.Media.RELATIVE_PATH)
      }
    }.toTypedArray()

    val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      "${MediaStore.MediaColumns.IS_TRASHED} = 0"
    } else null

    val result = mutableListOf<FileItem>()
    runCatching {
      resolver.query(uri, projection, selection, null, "${MediaStore.Images.Media.DATE_MODIFIED} DESC")?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val mimeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
        val sizeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
        val modCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
        val bucketCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val widthCol = c.getColumnIndex(MediaStore.Images.Media.WIDTH)
        val heightCol = c.getColumnIndex(MediaStore.Images.Media.HEIGHT)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH) else -1

        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val name = c.getString(nameCol) ?: "image_$id"
          val hidden = name.startsWith(".")
          if (!includeHidden && hidden) continue
          val relPath = if (relCol >= 0) c.getString(relCol).orEmpty() else ""
          val mime = c.getString(mimeCol) ?: "image/*"
          val itemUri = ContentUris.withAppendedId(uri, id).toString()
          result.add(
            FileItem(
              uriString = itemUri,
              name = name,
              extension = FileCategorizer.extractExtension(name),
              mimeType = mime,
              category = FileCategory.IMAGES,
              sizeBytes = c.getLong(sizeCol).coerceAtLeast(0L),
              dateModifiedMillis = c.getLong(modCol) * 1000L,
              relativePath = relPath,
              bucketName = if (bucketCol >= 0) c.getString(bucketCol).orEmpty() else "",
              isHidden = hidden,
              width = if (widthCol >= 0) c.getInt(widthCol) else 0,
              height = if (heightCol >= 0) c.getInt(heightCol) else 0,
              isMediaStoreItem = true,
            ),
          )
        }
      }
    }
    return result
  }

  private fun queryVideos(resolver: ContentResolver, includeHidden: Boolean): List<FileItem> {
    val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
      add(MediaStore.Video.Media._ID)
      add(MediaStore.Video.Media.DISPLAY_NAME)
      add(MediaStore.Video.Media.MIME_TYPE)
      add(MediaStore.Video.Media.SIZE)
      add(MediaStore.Video.Media.DATE_MODIFIED)
      add(MediaStore.Video.Media.DURATION)
      add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
      add(MediaStore.Video.Media.WIDTH)
      add(MediaStore.Video.Media.HEIGHT)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.Video.Media.RELATIVE_PATH)
      }
    }.toTypedArray()

    val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      "${MediaStore.MediaColumns.IS_TRASHED} = 0"
    } else null

    val result = mutableListOf<FileItem>()
    runCatching {
      resolver.query(uri, projection, selection, null, "${MediaStore.Video.Media.DATE_MODIFIED} DESC")?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
        val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        val modCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
        val durCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
        val bucketCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        val widthCol = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
        val heightCol = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH) else -1

        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val name = c.getString(nameCol) ?: "video_$id"
          val hidden = name.startsWith(".")
          if (!includeHidden && hidden) continue
          val relPath = if (relCol >= 0) c.getString(relCol).orEmpty() else ""
          val mime = c.getString(mimeCol) ?: "video/*"
          val itemUri = ContentUris.withAppendedId(uri, id).toString()
          result.add(
            FileItem(
              uriString = itemUri,
              name = name,
              extension = FileCategorizer.extractExtension(name),
              mimeType = mime,
              category = FileCategory.VIDEOS,
              sizeBytes = c.getLong(sizeCol).coerceAtLeast(0L),
              dateModifiedMillis = c.getLong(modCol) * 1000L,
              relativePath = relPath,
              bucketName = if (bucketCol >= 0) c.getString(bucketCol).orEmpty() else "",
              isHidden = hidden,
              durationMs = if (durCol >= 0) c.getLong(durCol).coerceAtLeast(0L) else 0L,
              width = if (widthCol >= 0) c.getInt(widthCol) else 0,
              height = if (heightCol >= 0) c.getInt(heightCol) else 0,
              isMediaStoreItem = true,
            ),
          )
        }
      }
    }
    return result
  }

  private fun queryAudio(resolver: ContentResolver, includeHidden: Boolean): List<FileItem> {
    val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
      add(MediaStore.Audio.Media._ID)
      add(MediaStore.Audio.Media.DISPLAY_NAME)
      add(MediaStore.Audio.Media.TITLE)
      add(MediaStore.Audio.Media.ARTIST)
      add(MediaStore.Audio.Media.ALBUM)
      add(MediaStore.Audio.Media.ALBUM_ID)
      add(MediaStore.Audio.Media.MIME_TYPE)
      add(MediaStore.Audio.Media.SIZE)
      add(MediaStore.Audio.Media.DATE_MODIFIED)
      add(MediaStore.Audio.Media.DURATION)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.Audio.Media.RELATIVE_PATH)
      }
    }.toTypedArray()

    val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      "${MediaStore.MediaColumns.IS_TRASHED} = 0"
    } else null

    val result = mutableListOf<FileItem>()
    runCatching {
      resolver.query(uri, projection, selection, null, "${MediaStore.Audio.Media.DATE_MODIFIED} DESC")?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
        val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
        val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
        val modCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
        val durCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1

        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val displayName = c.getString(nameCol) ?: c.getString(titleCol.coerceAtLeast(0)) ?: "audio_$id"
          val hidden = displayName.startsWith(".")
          if (!includeHidden && hidden) continue
          val relPath = if (relCol >= 0) c.getString(relCol).orEmpty() else ""
          val mime = c.getString(mimeCol) ?: "audio/*"
          val itemUri = ContentUris.withAppendedId(uri, id).toString()
          result.add(
            FileItem(
              uriString = itemUri,
              name = displayName,
              extension = FileCategorizer.extractExtension(displayName),
              mimeType = mime,
              category = FileCategory.AUDIO,
              sizeBytes = c.getLong(sizeCol).coerceAtLeast(0L),
              dateModifiedMillis = c.getLong(modCol) * 1000L,
              relativePath = relPath,
              isHidden = hidden,
              durationMs = if (durCol >= 0) c.getLong(durCol).coerceAtLeast(0L) else 0L,
              artist = if (artistCol >= 0) c.getString(artistCol) else null,
              album = if (albumCol >= 0) c.getString(albumCol) else null,
              albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else 0L,
              isMediaStoreItem = true,
            ),
          )
        }
      }
    }
    return result
  }

  private fun queryDownloadsAndDocuments(resolver: ContentResolver, includeHidden: Boolean): List<FileItem> {
    val result = mutableListOf<FileItem>()
    val filesUri = MediaStore.Files.getContentUri("external")
    val projection = buildList {
      add(MediaStore.Files.FileColumns._ID)
      add(MediaStore.Files.FileColumns.DISPLAY_NAME)
      add(MediaStore.Files.FileColumns.MIME_TYPE)
      add(MediaStore.Files.FileColumns.SIZE)
      add(MediaStore.Files.FileColumns.DATE_MODIFIED)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.Files.FileColumns.RELATIVE_PATH)
      }
    }.toTypedArray()

    val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      "${MediaStore.MediaColumns.IS_TRASHED} = 0 AND ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ${MediaStore.Files.FileColumns.MEDIA_TYPE_NONE}"
    } else {
      "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ${MediaStore.Files.FileColumns.MEDIA_TYPE_NONE}"
    }

    runCatching {
      resolver.query(filesUri, projection, selection, null, "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC")?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
        val nameCol = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
        val mimeCol = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
        val sizeCol = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
        val modCol = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
        val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH) else -1

        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val name = if (nameCol >= 0) c.getString(nameCol) else null
          if (name.isNullOrBlank()) continue
          val hidden = name.startsWith(".")
          if (!includeHidden && hidden) continue
          val relPath = if (relCol >= 0) c.getString(relCol).orEmpty() else ""
          val mime = if (mimeCol >= 0) c.getString(mimeCol) ?: "application/octet-stream" else "application/octet-stream"
          val size = if (sizeCol >= 0) c.getLong(sizeCol).coerceAtLeast(0L) else 0L
          if (size == 0L && mime == "application/octet-stream") continue
          val cat = FileCategorizer.categorize(name = name, mimeType = mime, relativePath = relPath)
          val resolvedCat = if (FileCategorizer.isDownloadPath(relPath) && cat == FileCategory.OTHER) {
            FileCategory.DOWNLOADS
          } else {
            cat
          }
          val itemUri = ContentUris.withAppendedId(filesUri, id).toString()
          result.add(
            FileItem(
              uriString = itemUri,
              name = name,
              extension = FileCategorizer.extractExtension(name),
              mimeType = mime,
              category = resolvedCat,
              sizeBytes = size,
              dateModifiedMillis = if (modCol >= 0) c.getLong(modCol) * 1000L else 0L,
              relativePath = relPath,
              isHidden = hidden,
              isMediaStoreItem = true,
            ),
          )
        }
      }
    }
    return result
  }

  suspend fun queryInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(launcherIntent, 0)
    }

    val seenPackages = HashSet<String>()
    val apps = mutableListOf<InstalledAppInfo>()
    for (ri in resolveInfos) {
      val pkg = ri.activityInfo?.packageName ?: continue
      if (!seenPackages.add(pkg)) continue
      val appInfo = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getApplicationInfo(pkg, 0)
        }
      }.getOrNull() ?: continue

      val pkgInfo = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getPackageInfo(pkg, 0)
        }
      }.getOrNull()

      val label = pm.getApplicationLabel(appInfo).toString()
      val apkSize = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L)
      val catLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        when (appInfo.category) {
          ApplicationInfo.CATEGORY_AUDIO -> "Audio"
          ApplicationInfo.CATEGORY_VIDEO -> "Video"
          ApplicationInfo.CATEGORY_IMAGE -> "Photography"
          ApplicationInfo.CATEGORY_GAME -> "Games"
          ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
          ApplicationInfo.CATEGORY_SOCIAL -> "Social"
          ApplicationInfo.CATEGORY_NEWS -> "News"
          ApplicationInfo.CATEGORY_MAPS -> "Maps"
          else -> "Application"
        }
      } else {
        "Application"
      }

      val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pkgInfo?.longVersionCode ?: 0L
      } else {
        @Suppress("DEPRECATION")
        pkgInfo?.versionCode?.toLong() ?: 0L
      }

      apps.add(
        InstalledAppInfo(
          packageName = pkg,
          appName = label,
          versionName = pkgInfo?.versionName ?: "—",
          versionCode = versionCode,
          categoryLabel = catLabel,
          apkSizeBytes = apkSize,
          isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
          lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L,
        ),
      )
    }
    apps.sortedBy { it.appName.lowercase() }
  }

  suspend fun queryStorageVolumes(): List<StorageVolumeInfo> = withContext(Dispatchers.IO) {
    val result = mutableListOf<StorageVolumeInfo>()
    val persistedTrees = context.contentResolver.persistedUriPermissions.filter { it.isReadPermission }

    // Primary internal shared storage
    val internalStat = runCatching { StatFs(Environment.getExternalStorageDirectory().path) }.getOrNull()
    val internalTotal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && internalStat != null) {
      runCatching {
        val statsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        statsManager.getTotalBytes(StorageManager.UUID_DEFAULT)
      }.getOrElse { internalStat.totalBytes }
    } else {
      internalStat?.totalBytes ?: 0L
    }
    val internalFree = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && internalStat != null) {
      runCatching {
        val statsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        statsManager.getFreeBytes(StorageManager.UUID_DEFAULT)
      }.getOrElse { internalStat.availableBytes }
    } else {
      internalStat?.availableBytes ?: 0L
    }

    result.add(
      StorageVolumeInfo(
        id = "primary",
        label = "Internal Storage",
        rootUriString = "file://${Environment.getExternalStorageDirectory().absolutePath}",
        totalBytes = internalTotal,
        freeBytes = internalFree,
        usedBytes = (internalTotal - internalFree).coerceAtLeast(0L),
        isRemovable = false,
        isUsb = false,
        requiresSafAuthorization = false,
        hasPersistedPermission = true,
      ),
    )

    // Removable / SD / USB volumes reported by StorageManager
    val allFiles = permissionManager.hasAllFilesAccess()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
      sm?.storageVolumes?.forEach { vol ->
        if (!vol.isPrimary) {
          val volUuid = vol.uuid ?: vol.getDescription(context)
          val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) vol.directory else null
          val stat = dir?.let { runCatching { StatFs(it.path) }.getOrNull() }
          val total = stat?.totalBytes ?: 0L
          val free = stat?.availableBytes ?: 0L
          val matchingTree = persistedTrees.firstOrNull { perm ->
            vol.uuid != null && perm.uri.toString().contains(vol.uuid!!)
          }
          val fileUriIfAllFiles = if (allFiles && dir != null && dir.canRead()) {
            Uri.fromFile(dir).toString()
          } else null
          val resolvedRoot = matchingTree?.uri?.toString() ?: fileUriIfAllFiles ?: ""
          val needsSaf = resolvedRoot.isBlank()
          val label = vol.getDescription(context) ?: "External Volume"
          result.add(
            StorageVolumeInfo(
              id = "vol_${volUuid ?: UUID.randomUUID()}",
              label = label,
              rootUriString = resolvedRoot,
              totalBytes = total,
              freeBytes = free,
              usedBytes = (total - free).coerceAtLeast(0L),
              isRemovable = vol.isRemovable,
              isUsb = label.contains("USB", ignoreCase = true),
              requiresSafAuthorization = needsSaf,
              hasPersistedPermission = !needsSaf,
            ),
          )
        }
      }
    }

    // Any additional user-authorized SAF directory trees
    persistedTrees.forEachIndexed { index, perm ->
      if (result.none { it.rootUriString == perm.uri.toString() }) {
        val label = perm.uri.lastPathSegment?.substringAfter(':') ?: "Authorized Folder ${index + 1}"
        result.add(
          StorageVolumeInfo(
            id = "saf_${perm.uri}",
            label = label.ifBlank { "Authorized Folder" },
            rootUriString = perm.uri.toString(),
            totalBytes = 0L,
            freeBytes = 0L,
            usedBytes = 0L,
            isRemovable = false,
            isUsb = false,
            requiresSafAuthorization = false,
            hasPersistedPermission = true,
          ),
        )
      }
    }

    result
  }
}
