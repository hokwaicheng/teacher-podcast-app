package com.hokwaicheng.teacherpodcast.data

import androidx.room.Dao
import androidx.room.Embedded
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
    /** Per-show playback speed; 0 = follow global. */
    val speed: Float = 0f,
    val skipIntroSec: Int = 0,
    val skipOutroSec: Int = 0,
    /** Last time the episode list was opened; newer episodes badge as new. */
    val lastSeenAt: Long = 0,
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
    /** Local play count, incremented each time playback starts. */
    val playCount: Int = 0,
    /** YouTube view count for hot sorting; -1 = no data. */
    val hotViews: Long = -1,
    /** podcast:transcript URL when the feed provides one. */
    val transcriptUrl: String = "",
)

/** Timestamp note pinned to a moment in an episode. */
@Entity(tableName = "notes", indices = [Index(value = ["episodeId", "positionMs"])])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: String,
    val positionMs: Long,
    val text: String,
    val createdAt: Long,
)

data class ShowCount(val showUrl: String, val count: Long)

/** Up-next queue entry; sortOrder defines play order (gaps allow inserts). */
@Entity(tableName = "play_queue")
data class QueueEntity(
    @PrimaryKey val episodeId: String,
    val sortOrder: Long,
    val addedAt: Long,
)

data class QueueRow(
    @Embedded val episode: EpisodeEntity,
    val queueShowTitle: String?,
    val queueOrder: Long,
)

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

    @Query(
        "SELECT e.*, s.title AS queueShowTitle, q.sortOrder AS queueOrder " +
            "FROM play_queue q JOIN episodes e ON e.id = q.episodeId " +
            "LEFT JOIN shows s ON s.rssUrl = e.showUrl ORDER BY q.sortOrder ASC",
    )
    fun queue(): Flow<List<QueueRow>>

    @Query("SELECT * FROM play_queue ORDER BY sortOrder ASC")
    suspend fun queueOnce(): List<QueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueue(entry: QueueEntity)

    @Query("DELETE FROM play_queue WHERE episodeId = :episodeId")
    suspend fun removeFromQueue(episodeId: String)

    @Query("DELETE FROM play_queue")
    suspend fun clearQueue()

    @Query("UPDATE play_queue SET sortOrder = :sortOrder WHERE episodeId = :episodeId")
    suspend fun setQueueOrder(episodeId: String, sortOrder: Long)

    @Query("UPDATE episodes SET playCount = playCount + 1 WHERE id = :id")
    suspend fun incrementPlayCount(id: String)

    /** Most recent play time per show, for show-list sorting. */
    @Query(
        "SELECT showUrl, MAX(lastPlayedAt) AS count FROM episodes " +
            "WHERE lastPlayedAt > 0 GROUP BY showUrl",
    )
    fun showLastPlayed(): Flow<List<ShowCount>>

    @Query("SELECT * FROM shows WHERE rssUrl = :rssUrl")
    suspend fun showOnce(rssUrl: String): ShowEntity?

    @Query("SELECT * FROM shows")
    suspend fun showsOnce(): List<ShowEntity>

    @Query("SELECT * FROM episodes")
    suspend fun allEpisodesOnce(): List<EpisodeEntity>

    @Query(
        "SELECT * FROM episodes WHERE title LIKE '%' || :q || '%' " +
            "ORDER BY pubDate DESC LIMIT 100",
    )
    fun searchEpisodes(q: String): Flow<List<EpisodeEntity>>

    /** New (unseen, unplayed) episode count per show, for badges. */
    @Query(
        "SELECT e.showUrl AS showUrl, COUNT(*) AS count FROM episodes e " +
            "JOIN shows s ON s.rssUrl = e.showUrl " +
            "WHERE e.played = 0 AND e.positionMs = 0 AND e.pubDate > s.lastSeenAt " +
            "AND s.lastSeenAt > 0 GROUP BY e.showUrl",
    )
    fun newCounts(): Flow<List<ShowCount>>

    @Query(
        "UPDATE shows SET speed = :speed, skipIntroSec = :intro, " +
            "skipOutroSec = :outro WHERE rssUrl = :rssUrl",
    )
    suspend fun updateShowSettings(rssUrl: String, speed: Float, intro: Int, outro: Int)

    @Query("UPDATE shows SET lastSeenAt = :at WHERE rssUrl = :rssUrl")
    suspend fun markShowSeen(rssUrl: String, at: Long)

    @Query("DELETE FROM episodes WHERE id = :id")
    suspend fun deleteEpisode(id: String)

    @Query("DELETE FROM shows WHERE rssUrl = :rssUrl")
    suspend fun deleteShow(rssUrl: String)

    @Query("DELETE FROM episodes WHERE showUrl = :rssUrl")
    suspend fun deleteEpisodesOfShow(rssUrl: String)

    @Query("UPDATE episodes SET hotViews = :views WHERE id = :id")
    suspend fun setHotViews(id: String, views: Long)

    @Query("SELECT * FROM notes WHERE episodeId = :episodeId ORDER BY positionMs ASC")
    fun notes(episodeId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    fun allNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt ASC")
    suspend fun notesOnce(): List<NoteEntity>

    @Insert
    suspend fun insertNote(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Long)
}

@Database(
    entities = [ShowEntity::class, EpisodeEntity::class, QueueEntity::class, NoteEntity::class],
    version = 5,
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

        /** v3 adds the up-next queue table; progress/history survive. */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS play_queue (" +
                        "episodeId TEXT NOT NULL PRIMARY KEY, " +
                        "sortOrder INTEGER NOT NULL, addedAt INTEGER NOT NULL)",
                )
            }
        }

        /** v5: hot views, per-show settings, notes table. */
        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE episodes ADD COLUMN hotViews INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE episodes ADD COLUMN transcriptUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE shows ADD COLUMN speed REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shows ADD COLUMN skipIntroSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shows ADD COLUMN skipOutroSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shows ADD COLUMN lastSeenAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS notes (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "episodeId TEXT NOT NULL, positionMs INTEGER NOT NULL, " +
                        "text TEXT NOT NULL, createdAt INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_notes_episodeId_positionMs " +
                        "ON notes (episodeId, positionMs)",
                )
            }
        }

        /** v4 adds the local play-count column. */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE episodes ADD COLUMN playCount INTEGER NOT NULL DEFAULT 0",
                )
            }
        }
    }
}
