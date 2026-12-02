package org.vander.android.vinylify.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.vander.android.vinylify.data.history.LastPlay
import org.vander.android.vinylify.data.history.PlayHistoryStore
import org.vander.spotify.model.PlayHistory

/** Un historique dont les dernières écoutes sont posées directement par le test. */
class InMemoryPlayHistoryStore : PlayHistoryStore {
    override val history: Flow<List<PlayHistory>> = MutableStateFlow(emptyList())
    override val lastPlays = MutableStateFlow<List<LastPlay>>(emptyList())

    override suspend fun merge(
        plays: List<PlayHistory>,
        keepAfterMs: Long,
    ) = Unit

    var cleared = false
        private set

    override suspend fun clear() {
        cleared = true
    }
}
