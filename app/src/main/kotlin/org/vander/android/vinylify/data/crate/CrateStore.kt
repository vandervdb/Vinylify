package org.vander.android.vinylify.data.crate

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Les collections gardées sur le téléphone, pour afficher le bac sans attendre ni réseau. */
interface CrateStore {
    /** Dans l'ordre de la collection d'origine. */
    fun records(source: CrateSource): Flow<List<CrateRecord>>

    /** `null` tant que la collection n'a jamais été chargée en entier. */
    fun loadedAt(source: CrateSource): Flow<Long?>

    suspend fun replace(
        source: CrateSource,
        records: List<CrateRecord>,
        atMs: Long,
    )

    suspend fun clear()
}

class RoomCrateStore
    @Inject
    constructor(
        private val database: CrateDatabase,
    ) : CrateStore {
        private val dao = database.crate()

        override fun records(source: CrateSource): Flow<List<CrateRecord>> =
            dao.observeRecords(source.name).map { rows -> rows.map { it.toDomain() } }

        override fun loadedAt(source: CrateSource): Flow<Long?> = dao.observeLoadedAt(source.name)

        override suspend fun replace(
            source: CrateSource,
            records: List<CrateRecord>,
            atMs: Long,
        ) = database.withTransaction {
            dao.deleteRecords(source.name)
            dao.insert(records.map { it.toEntity(source) })
            dao.mark(CrateShelfEntity(source.name, atMs))
        }

        override suspend fun clear() =
            database.withTransaction {
                dao.deleteAllRecords()
                dao.deleteAllShelves()
            }
    }

private fun CrateRecord.toEntity(source: CrateSource) =
    CrateRecordEntity(source.name, kind.name, id, title, subtitle, coverUrl, trackCount, position)

private fun CrateRecordEntity.toDomain() =
    CrateRecord(RecordKind.valueOf(kind), id, title, subtitle, coverUrl, trackCount, position)
