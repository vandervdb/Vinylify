package org.vander.android.vinylify.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.data.crate.CrateSource
import org.vander.android.vinylify.data.crate.CrateStore

class InMemoryCrateStore : CrateStore {
    private val shelves = MutableStateFlow<Map<CrateSource, Pair<List<CrateRecord>, Long>>>(emptyMap())

    override fun records(source: CrateSource): Flow<List<CrateRecord>> = shelves.map { it[source]?.first.orEmpty() }

    override fun loadedAt(source: CrateSource): Flow<Long?> = shelves.map { it[source]?.second }

    override suspend fun replace(
        source: CrateSource,
        records: List<CrateRecord>,
        atMs: Long,
    ) = shelves.update { it + (source to (records to atMs)) }

    override suspend fun clear() = shelves.update { emptyMap() }
}
