package org.vander.android.vinylify.data.history

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Une écoute telle que l'historique Spotify la rend, à plat : Spotify n'en garde qu'une
 * cinquantaine, l'app les accumule pour remonter plus loin.
 *
 * La clé (instant, titre) rend l'insertion idempotente : chaque chargement renvoie en grande partie
 * les mêmes écoutes.
 *
 * @property artists et [albumArtists] : `id` et nom alternés, séparés par [FIELD_SEPARATOR].
 */
@Entity(tableName = "play_history", primaryKeys = ["playedAtMs", "trackId"])
data class PlayHistoryEntity(
    val playedAtMs: Long,
    val trackId: String,
    val trackName: String,
    val durationMs: Long,
    val artists: String,
    val albumId: String?,
    val albumName: String?,
    val albumArtists: String?,
    val albumCoverUrl: String?,
    val albumTrackCount: Int,
    val contextType: String?,
    val contextId: String?,
)

@Dao
interface PlayHistoryDao {
    @Query("SELECT * FROM play_history ORDER BY playedAtMs DESC")
    fun observeAll(): Flow<List<PlayHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(plays: List<PlayHistoryEntity>)

    @Query("DELETE FROM play_history WHERE playedAtMs < :beforeMs")
    suspend fun deleteOlderThan(beforeMs: Long)

    @Query("SELECT * FROM play_history")
    suspend fun all(): List<PlayHistoryEntity>

    @Query("DELETE FROM play_history")
    suspend fun deleteAllPlays()

    @Query("DELETE FROM last_play")
    suspend fun deleteAllLastPlays()

    @Query("SELECT * FROM last_play")
    fun observeLastPlays(): Flow<List<LastPlayEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLastPlays(marks: List<LastPlayEntity>)

    /** N'écrit que si l'écoute est plus récente que celle retenue. */
    @Query(
        "UPDATE last_play SET lastPlayedAtMs = :atMs, title = :title, subtitle = :subtitle, coverUrl = :coverUrl " +
            "WHERE kind = :kind AND id = :id AND lastPlayedAtMs < :atMs",
    )
    suspend fun advanceLastPlay(
        kind: String,
        id: String,
        atMs: Long,
        title: String?,
        subtitle: String?,
        coverUrl: String?,
    )
}

/** Dernière écoute d'un titre, d'un album ou d'une playlist : voir [LastPlay]. Jamais purgée. */
@Entity(tableName = "last_play", primaryKeys = ["kind", "id"])
data class LastPlayEntity(
    val kind: String,
    val id: String,
    val lastPlayedAtMs: Long,
    val title: String?,
    val subtitle: String?,
    val coverUrl: String?,
)

@Database(entities = [PlayHistoryEntity::class, LastPlayEntity::class], version = 2, exportSchema = false)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun playHistory(): PlayHistoryDao
}

/**
 * Ajoute la table des dernières écoutes, vide : le premier [RoomPlayHistoryStore.merge] la
 * remplit depuis l'historique encore présent, avant toute purge.
 */
val HISTORY_MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `last_play` (`kind` TEXT NOT NULL, `id` TEXT NOT NULL, " +
                    "`lastPlayedAtMs` INTEGER NOT NULL, `title` TEXT, `subtitle` TEXT, `coverUrl` TEXT, " +
                    "PRIMARY KEY(`kind`, `id`))",
            )
        }
    }

internal const val FIELD_SEPARATOR = '\u001F'
