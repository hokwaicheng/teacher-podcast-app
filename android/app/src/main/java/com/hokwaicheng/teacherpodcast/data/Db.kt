package com.hokwaicheng.teacherpodcast.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "shows")
data class ShowEntity(
    @PrimaryKey val rssUrl: String,
    val title: String,
    val author: String,
    val imageUrl: String,
    val description: String,
    val addedAt: Long,
    val lastRefresh: Long,
)

@Entity(
    tableName = "episodes",
    indices = [Index(value = ["showUrl", "pubDate"])],
)
data class EpisodeEntity(
    /** showUrl + "|" + guid, stable across refreshes; also the MediaItem id. */
    @PrimaryKey val id: String,
    val showUrl: String,
    val title: String,
    val pubDate: Long,
    val durationSec: Long,
    val audioUrl: String,
    val imageUrl: String,
    val description: String,
    val positionMs: Long = 0,
    val played: Boolean = false,
    val favorite: Boolean = false,
    val lastPlayedAt: Long = 0,
    /** Offline download: local file path, empty when not downloaded. */
    val downloadPath: String = "",
    /** 0 none, 1 downloading, 2 done, 3 failed. */
    val downloadState: Int = 0,
    val downloadBytes: Long = 0,
)

data class ShowCount(val showUrl: String, val count: Int)

@Dao
interface PodcastDao {
    @Query("SELECT * FROM shows ORDER BY addedAt ASC")
    fun shows(): Flow<List<ShowEntity>>

    @Query("SELECT showUrl, COUNT(*) AS count FROM episodes GROUP BY showUrl")
    fun episodeCounts(): Flow<List<ShowCount>>

    @Query("SELECT * FROM episodes WHERE showUrl = :showUrl ORDER BY pubDate DESC")
    fun episodes(showUrl: String): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE id = :id")
    suspend fun episode(id: String): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE showUrl = :showUrl")
    suspend fun episodesOnce(showUrl: String): List<EpisodeEntity>

    @Query(
        "SELECT * FROM episodes WHERE positionMs > 5000 AND played = 0 " +
            "ORDER BY lastPlayedAt DESC LIMIT 1",
    )
    fun continueListening(): Flow<EpisodeEntity?>

    @Query("SELECT * FROM episodes WHERE favorite = 1 ORDER BY pubDate DESC")
    fun favorites(): Flow<List<EpisodeEntity>>

    /** Playback history: everything ever played, most recent first. */
    @Query(
        "SELECT * FROM episodes WHERE lastPlayedAt > 0 " +
            "ORDER BY lastPlayedAt DESC LIMIT 200",
    )
    fun history(): Flow<List<EpisodeEntity>>

    /** Removing a history entry also resets its resume position. */
    @Query("UPDATE episodes SET lastPlayedAt = 0, positionMs = 0 WHERE id = :id")
    suspend fun clearHistoryEntry(id: String)

    @Query("UPDATE episodes SET lastPlayedAt = 0, positionMs = 0 WHERE lastPlayedAt > 0")
    suspend fun clearHistory()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShow(show: ShowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisodes(episodes: List<EpisodeEntity>)

    @Query(
        "UPDATE episodes SET positionMs = :positionMs, played = :played, " +
            "lastPlayedAt = :lastPlayedAt WHERE id = :id",
    )
    suspend fun updateProgress(id: String, positionMs: Long, played: Boolean, lastPlayedAt: Long)

    @Query("UPDATE episodes SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    /** Downloaded (or downloading/failed) episodes, newest download first. */
    @Query("SELECT * FROM episodes WHERE downloadState != 0 ORDER BY pubDate DESC")
    fun downloads(): Flow<List<EpisodeEntity>>

    @Query(
        "UPDATE episodes SET downloadPath = :path, downloadState = :state, " +
            "downloadBytes = :bytes WHERE id = :id",
    )
    suspend fun setDownload(id: String, path: String, state: Int, bytes: Long)
}

@Database(
    entities = [ShowEntity::class, EpisodeEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class PodcastDb : RoomDatabase() {
    abstract fun dao(): PodcastDao

    companion object {
        /** v2 adds offline-download columns; progress/history survive. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE episodes ADD COLUMN downloadPath TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    "ALTER TABLE episodes ADD COLUMN downloadState INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE episodes ADD COLUMN downloadBytes INTEGER NOT NULL DEFAULT 0",
                )
            }
        }
    }
}
