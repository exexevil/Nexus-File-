package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface IndexedFileDao {
  @Query("SELECT * FROM indexed_files ORDER BY dateModifiedMillis DESC")
  fun observeAll(): Flow<List<IndexedFileEntity>>

  @Query("SELECT * FROM indexed_files WHERE category = :category ORDER BY dateModifiedMillis DESC")
  fun observeByCategory(category: String): Flow<List<IndexedFileEntity>>

  @Query("SELECT * FROM indexed_files")
  suspend fun getAllSnapshot(): List<IndexedFileEntity>

  @Query(
    """
    SELECT * FROM indexed_files
    WHERE name LIKE '%' || :query || '%'
       OR relativePath LIKE '%' || :query || '%'
       OR extension LIKE '%' || :query || '%'
       OR mimeType LIKE '%' || :query || '%'
       OR category LIKE '%' || :query || '%'
    ORDER BY dateModifiedMillis DESC
    LIMIT :limit
    """,
  )
  suspend fun searchIndexedFiles(query: String, limit: Int = 200): List<IndexedFileEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(items: List<IndexedFileEntity>)

  @Query("UPDATE indexed_files SET contentHash = :hash WHERE uriString = :uriString")
  suspend fun updateHash(uriString: String, hash: String)

  @Query("DELETE FROM indexed_files WHERE uriString IN (:uris)")
  suspend fun deleteByUris(uris: List<String>)

  @Query("DELETE FROM indexed_files WHERE isMediaStoreItem = 1 AND uriString NOT IN (:activeUris)")
  suspend fun deleteMissingMediaStoreEntries(activeUris: List<String>)

  @Query("DELETE FROM indexed_files WHERE isMediaStoreItem = 1")
  suspend fun clearMediaStoreEntries()

  @Transaction
  suspend fun replaceMediaStoreSnapshot(items: List<IndexedFileEntity>) {
    if (items.isEmpty()) {
      clearMediaStoreEntries()
    } else {
      val existingHashes = getAllSnapshot().associate { it.uriString to it.contentHash }
      val merged = items.map { entity ->
        val cachedHash = existingHashes[entity.uriString]
        if (cachedHash != null && entity.contentHash == null) {
          entity.copy(contentHash = cachedHash)
        } else {
          entity
        }
      }
      upsertAll(merged)
      // Prune stale MediaStore entries in chunks to stay below SQLite bind limits
      val activeSet = items.map { it.uriString }.toHashSet()
      val stale = getAllSnapshot()
        .filter { it.isMediaStoreItem && it.uriString !in activeSet }
        .map { it.uriString }
      stale.chunked(500).forEach { chunk -> deleteByUris(chunk) }
    }
  }
}

@Dao
interface RecentFileDao {
  @Query("SELECT * FROM recent_files ORDER BY accessedAt DESC LIMIT 50")
  fun observeRecent(): Flow<List<RecentFileEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: RecentFileEntity)

  @Query("DELETE FROM recent_files WHERE uriString = :uriString")
  suspend fun remove(uriString: String)

  @Query("DELETE FROM recent_files")
  suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
  @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 15")
  fun observeHistory(): Flow<List<SearchHistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: SearchHistoryEntity)

  @Query("DELETE FROM search_history WHERE query = :query")
  suspend fun deleteQuery(query: String)

  @Query("DELETE FROM search_history")
  suspend fun clearAll()
}

@Dao
interface CollectionsDao {
  @Query("SELECT * FROM starred_files ORDER BY starredAt DESC")
  fun observeStarred(): Flow<List<StarredFileEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun star(item: StarredFileEntity)

  @Query("DELETE FROM starred_files WHERE uriString = :uriString")
  suspend fun unstar(uriString: String)

  @Query("SELECT EXISTS(SELECT 1 FROM starred_files WHERE uriString = :uriString)")
  fun observeIsStarred(uriString: String): Flow<Boolean>

  @Query("SELECT * FROM custom_collections ORDER BY createdAt DESC")
  fun observeCustomCollections(): Flow<List<CustomCollectionEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun createCollection(collection: CustomCollectionEntity): Long

  @Query("DELETE FROM custom_collections WHERE id = :id")
  suspend fun deleteCollection(id: Long)

  @Query("SELECT * FROM collection_items WHERE collectionId = :collectionId ORDER BY addedAt DESC")
  fun observeCollectionItems(collectionId: Long): Flow<List<CollectionItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addItemToCollection(item: CollectionItemEntity)

  @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND uriString = :uriString")
  suspend fun removeItemFromCollection(collectionId: Long, uriString: String)

  @Query("DELETE FROM starred_files WHERE uriString = :uriString")
  suspend fun deleteStarredByUri(uriString: String)

  @Query("DELETE FROM collection_items WHERE uriString = :uriString")
  suspend fun deleteCollectionItemsByUri(uriString: String)
}

@Dao
interface TrashDao {
  @Query("SELECT * FROM trash_entries ORDER BY deletedAt DESC")
  fun observeTrash(): Flow<List<TrashEntryEntity>>

  @Query("SELECT * FROM trash_entries ORDER BY deletedAt DESC")
  suspend fun getTrashSnapshot(): List<TrashEntryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entry: TrashEntryEntity)

  @Query("DELETE FROM trash_entries WHERE trashId = :trashId")
  suspend fun deleteById(trashId: String)

  @Query("DELETE FROM trash_entries")
  suspend fun clearAll()
}

@Dao
interface SafeFolderDao {
  @Query("SELECT * FROM safe_folder_entries ORDER BY importedAt DESC")
  fun observeEntries(): Flow<List<SafeFolderEntryEntity>>

  @Query("SELECT * FROM safe_folder_entries WHERE entryId = :entryId")
  suspend fun getById(entryId: String): SafeFolderEntryEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(entry: SafeFolderEntryEntity)

  @Query("DELETE FROM safe_folder_entries WHERE entryId = :entryId")
  suspend fun deleteById(entryId: String)
}

@Dao
interface VideoPlaybackDao {
  @Query("SELECT * FROM video_playback WHERE isCompleted = 0 AND positionMs > 1000 ORDER BY lastWatchedAt DESC")
  fun observeContinueWatching(): Flow<List<VideoPlaybackEntity>>

  @Query("SELECT * FROM video_playback WHERE isFavorite = 1 ORDER BY lastWatchedAt DESC")
  fun observeFavorites(): Flow<List<VideoPlaybackEntity>>

  @Query("SELECT * FROM video_playback ORDER BY lastWatchedAt DESC LIMIT 100")
  fun observeHistory(): Flow<List<VideoPlaybackEntity>>

  @Query("SELECT * FROM video_playback WHERE uriString = :uriString")
  suspend fun getByUri(uriString: String): VideoPlaybackEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: VideoPlaybackEntity)

  @Query("DELETE FROM video_playback")
  suspend fun clearHistory()

  @Query("SELECT * FROM video_playlists ORDER BY createdAt DESC")
  fun observePlaylists(): Flow<List<VideoPlaylistEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun createPlaylist(playlist: VideoPlaylistEntity): Long

  @Query("DELETE FROM video_playlists WHERE id = :id")
  suspend fun deletePlaylist(id: Long)

  @Query("SELECT * FROM video_playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
  fun observePlaylistItems(playlistId: Long): Flow<List<VideoPlaylistItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addPlaylistItem(item: VideoPlaylistItemEntity)
}

@Dao
interface AudioLibraryDao {
  @Query("SELECT * FROM audio_favorites ORDER BY addedAt DESC")
  fun observeFavorites(): Flow<List<AudioFavoriteEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addFavorite(item: AudioFavoriteEntity)

  @Query("DELETE FROM audio_favorites WHERE uriString = :uriString")
  suspend fun removeFavorite(uriString: String)

  @Query("SELECT EXISTS(SELECT 1 FROM audio_favorites WHERE uriString = :uriString)")
  fun observeIsFavorite(uriString: String): Flow<Boolean>

  @Query("SELECT * FROM audio_recent ORDER BY playedAt DESC LIMIT 40")
  fun observeRecent(): Flow<List<AudioRecentEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun recordRecent(item: AudioRecentEntity)

  @Query("SELECT * FROM audio_playlists ORDER BY createdAt DESC")
  fun observePlaylists(): Flow<List<AudioPlaylistEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun createPlaylist(playlist: AudioPlaylistEntity): Long

  @Query("DELETE FROM audio_playlists WHERE id = :id")
  suspend fun deletePlaylist(id: Long)

  @Query("SELECT * FROM audio_playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
  fun observePlaylistItems(playlistId: Long): Flow<List<AudioPlaylistItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addPlaylistItem(item: AudioPlaylistItemEntity)

  @Query("SELECT * FROM audio_queue ORDER BY positionIndex ASC")
  suspend fun getQueueSnapshot(): List<AudioQueueEntity>

  @Query("DELETE FROM audio_queue")
  suspend fun clearQueue()

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertQueue(items: List<AudioQueueEntity>)

  @Transaction
  suspend fun replaceQueue(items: List<AudioQueueEntity>) {
    clearQueue()
    if (items.isNotEmpty()) insertQueue(items)
  }
}
