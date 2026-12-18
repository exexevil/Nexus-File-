package com.example.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.FileCategory
import com.example.domain.FileItem

@Entity(
  tableName = "indexed_files",
  indices = [
    Index("category"),
    Index("dateModifiedMillis"),
    Index("sizeBytes"),
    Index("name"),
  ],
)
data class IndexedFileEntity(
  @PrimaryKey val uriString: String,
  val name: String,
  val extension: String,
  val mimeType: String,
  val category: String,
  val sizeBytes: Long,
  val dateModifiedMillis: Long,
  val relativePath: String,
  val bucketName: String,
  val isDirectory: Boolean,
  val isHidden: Boolean,
  val durationMs: Long,
  val width: Int,
  val height: Int,
  val artist: String?,
  val album: String?,
  val albumId: Long,
  val isMediaStoreItem: Boolean,
  val providerAuthority: String?,
  val contentHash: String?,
  val lastIndexedAt: Long,
) {
  fun toDomain(): FileItem = FileItem(
    uriString = uriString,
    name = name,
    extension = extension,
    mimeType = mimeType,
    category = runCatching { FileCategory.valueOf(category) }.getOrDefault(FileCategory.OTHER),
    sizeBytes = sizeBytes,
    dateModifiedMillis = dateModifiedMillis,
    relativePath = relativePath,
    bucketName = bucketName,
    isDirectory = isDirectory,
    isHidden = isHidden,
    durationMs = durationMs,
    width = width,
    height = height,
    artist = artist,
    album = album,
    albumId = albumId,
    isMediaStoreItem = isMediaStoreItem,
    providerAuthority = providerAuthority,
    contentHash = contentHash,
  )

  companion object {
    fun fromDomain(item: FileItem, indexedAt: Long = System.currentTimeMillis()): IndexedFileEntity =
      IndexedFileEntity(
        uriString = item.uriString,
        name = item.name,
        extension = item.extension,
        mimeType = item.mimeType,
        category = item.category.name,
        sizeBytes = item.sizeBytes,
        dateModifiedMillis = item.dateModifiedMillis,
        relativePath = item.relativePath,
        bucketName = item.bucketName,
        isDirectory = item.isDirectory,
        isHidden = item.isHidden,
        durationMs = item.durationMs,
        width = item.width,
        height = item.height,
        artist = item.artist,
        album = item.album,
        albumId = item.albumId,
        isMediaStoreItem = item.isMediaStoreItem,
        providerAuthority = item.providerAuthority,
        contentHash = item.contentHash,
        lastIndexedAt = indexedAt,
      )
  }
}

@Entity(
  tableName = "recent_files",
  indices = [Index("accessedAt")],
)
data class RecentFileEntity(
  @PrimaryKey val uriString: String,
  val name: String,
  val category: String,
  val mimeType: String,
  val locationLabel: String,
  val sizeBytes: Long,
  val accessedAt: Long,
)

@Entity(
  tableName = "search_history",
  indices = [Index("searchedAt")],
)
data class SearchHistoryEntity(
  @PrimaryKey val query: String,
  val searchedAt: Long,
)

@Entity(
  tableName = "starred_files",
  indices = [Index("starredAt")],
)
data class StarredFileEntity(
  @PrimaryKey val uriString: String,
  val name: String,
  val category: String,
  val mimeType: String,
  val sizeBytes: Long,
  val relativePath: String,
  val starredAt: Long,
)

@Entity(tableName = "custom_collections")
data class CustomCollectionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long,
)

@Entity(
  tableName = "collection_items",
  primaryKeys = ["collectionId", "uriString"],
  foreignKeys = [
    ForeignKey(
      entity = CustomCollectionEntity::class,
      parentColumns = ["id"],
      childColumns = ["collectionId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index("collectionId"), Index("uriString")],
)
data class CollectionItemEntity(
  val collectionId: Long,
  val uriString: String,
  val name: String,
  val mimeType: String,
  val sizeBytes: Long,
  val addedAt: Long,
)

@Entity(
  tableName = "trash_entries",
  indices = [Index("deletedAt")],
)
data class TrashEntryEntity(
  @PrimaryKey val trashId: String,
  val originalUri: String,
  val trashFilePath: String?,
  val isMediaStoreTrashed: Boolean,
  val originalDisplayName: String,
  val originalRelativePath: String,
  val mimeType: String,
  val sizeBytes: Long,
  val deletedAt: Long,
  val expiresAt: Long,
)

@Entity(
  tableName = "safe_folder_entries",
  indices = [Index("importedAt")],
)
data class SafeFolderEntryEntity(
  @PrimaryKey val entryId: String,
  val encryptedFileName: String,
  val encryptedThumbName: String?,
  val originalName: String,
  val originalMimeType: String,
  val originalSizeBytes: Long,
  val originalRelativePath: String,
  val nonceBase64: String,
  val thumbNonceBase64: String?,
  val originalSha256: String,
  val importedAt: Long,
)

@Entity(
  tableName = "video_playback",
  indices = [Index("lastWatchedAt"), Index("isFavorite")],
)
data class VideoPlaybackEntity(
  @PrimaryKey val uriString: String,
  val title: String,
  val positionMs: Long,
  val durationMs: Long,
  val lastWatchedAt: Long,
  val isCompleted: Boolean,
  val isFavorite: Boolean,
)

@Entity(tableName = "video_playlists")
data class VideoPlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long,
)

@Entity(
  tableName = "video_playlist_items",
  primaryKeys = ["playlistId", "uriString"],
  foreignKeys = [
    ForeignKey(
      entity = VideoPlaylistEntity::class,
      parentColumns = ["id"],
      childColumns = ["playlistId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index("playlistId")],
)
data class VideoPlaylistItemEntity(
  val playlistId: Long,
  val uriString: String,
  val title: String,
  val durationMs: Long,
  val sortOrder: Int,
)

@Entity(tableName = "audio_favorites")
data class AudioFavoriteEntity(
  @PrimaryKey val uriString: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val albumId: Long,
  val addedAt: Long,
)

@Entity(tableName = "audio_recent")
data class AudioRecentEntity(
  @PrimaryKey val uriString: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val albumId: Long,
  val playedAt: Long,
)

@Entity(tableName = "audio_playlists")
data class AudioPlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long,
)

@Entity(
  tableName = "audio_playlist_items",
  primaryKeys = ["playlistId", "uriString"],
  foreignKeys = [
    ForeignKey(
      entity = AudioPlaylistEntity::class,
      parentColumns = ["id"],
      childColumns = ["playlistId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index("playlistId")],
)
data class AudioPlaylistItemEntity(
  val playlistId: Long,
  val uriString: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val albumId: Long,
  val sortOrder: Int,
)

@Entity(tableName = "audio_queue")
data class AudioQueueEntity(
  @PrimaryKey val positionIndex: Int,
  val uriString: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationMs: Long,
  val albumId: Long,
)
