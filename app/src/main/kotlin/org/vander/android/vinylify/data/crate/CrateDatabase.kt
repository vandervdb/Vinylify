package org.vander.android.vinylify.data.crate

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "crate_record", primaryKeys = ["source", "kind", "id"])
data class CrateRecordEntity(
    val source: String,
    val kind: String,
    val id: String,
    val title: String,
    val subtitle: String?,
    val coverUrl: String?,
    val trackCount: Int,
    val position: Int,
)

/** Date du dernier chargement complet : elle distingue une collection vide d'une collection jamais lue. */
@Entity(tableName = "crate_shelf", primaryKeys = ["source"])
data class CrateShelfEntity(
    val source: String,
    val loadedAtMs: Long,
)

@Dao
interface CrateDao {
    @Query("SELECT * FROM crate_record WHERE source = :source ORDER BY position")
    fun observeRecords(source: String): Flow<List<CrateRecordEntity>>

    @Query("SELECT loadedAtMs FROM crate_shelf WHERE source = :source")
    fun observeLoadedAt(source: String): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(records: List<CrateRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun mark(shelf: CrateShelfEntity)

    @Query("DELETE FROM crate_record WHERE source = :source")
    suspend fun deleteRecords(source: String)

    @Query("DELETE FROM crate_record")
    suspend fun deleteAllRecords()

    @Query("DELETE FROM crate_shelf")
    suspend fun deleteAllShelves()
}

/** Copie locale des collections Spotify : tout peut être rechargé. */
@Database(entities = [CrateRecordEntity::class, CrateShelfEntity::class], version = 1, exportSchema = false)
abstract class CrateDatabase : RoomDatabase() {
    abstract fun crate(): CrateDao
}
