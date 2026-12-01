package org.vander.android.vinylify.data.history

import org.vander.spotify.SpotifyClient
import javax.inject.Inject

private const val HISTORY_LIMIT = 50

/**
 * Relève les dernières écoutes sans écran ouvert. Spotify n'en rend qu'une cinquantaine : sans ce
 * relevé régulier, celles d'une longue période application fermée seraient perdues.
 */
class HistorySync(
    private val spotify: SpotifyClient,
    private val store: PlayHistoryStore,
    private val nowMs: () -> Long,
) {
    @Inject
    constructor(spotify: SpotifyClient, store: PlayHistoryStore) : this(spotify, store, System::currentTimeMillis)

    /** @return `false` si Spotify n'a pas répondu : le relevé est à refaire. */
    suspend fun sync(): Boolean {
        val recent = spotify.recentlyPlayed(HISTORY_LIMIT).getOrElse { return false }
        store.merge(recent, keepAfterMs = nowMs() - HISTORY_RETENTION_MS)
        return true
    }
}
