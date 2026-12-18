package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    IndexedFileEntity::class,
    RecentFileEntity::class,
    SearchHistoryEntity::class,
    StarredFileEntity::class,
    CustomCollectionEntity::class,
    CollectionItemEntity::class,
    TrashEntryEntity::class,
    SafeFolderEntryEntity::class,
    VideoPlaybackEntity::class,
    VideoPlaylistEntity::class,
    VideoPlaylistItemEntity::class,
    AudioFavoriteEntity::class,
    AudioRecentEntity::class,
    AudioPlaylistEntity::class,
    AudioPlaylistItemEntity::class,
    AudioQueueEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class AetherDatabase : RoomDatabase() {
  abstract fun indexedFileDao(): IndexedFileDao
  abstract fun recentFileDao(): RecentFileDao
  abstract fun searchHistoryDao(): SearchHistoryDao
  abstract fun collectionsDao(): CollectionsDao
  abstract fun trashDao(): TrashDao
  abstract fun safeFolderDao(): SafeFolderDao
  abstract fun videoPlaybackDao(): VideoPlaybackDao
  abstract fun audioLibraryDao(): AudioLibraryDao

  companion object {
    const val DB_NAME = "aether_files.db"

    /**
     * Explicit migration scaffold preserved so future schema upgrades preserve user metadata
     * instead of dropping tables destructively.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        // Reserved for future non-destructive column/index additions.
      }
    }

    fun build(context: Context): AetherDatabase =
      Room.databaseBuilder(context.applicationContext, AetherDatabase::class.java, DB_NAME)
        .addMigrations(MIGRATION_1_2)
        .build()
  }
}
