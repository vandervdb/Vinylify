package org.vander.android.vinylify.data.crate

import kotlinx.coroutines.flow.first
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.SpotifyClient
import javax.inject.Inject

/** En deçà, la copie locale est assez fraîche pour ne pas relire toute la collection. */
private const val FRESH_MS = 15L * 60 * 1_000

/** Lit en entier les titres likés et les playlists, page par page, et les range dans [CrateStore]. */
class CrateCatalog(
    private val spotify: SpotifyClient,
    private val store: CrateStore,
    private val nowMs: () -> Long,
) {
    @Inject
    constructor(spotify: SpotifyClient, store: CrateStore) : this(spotify, store, System::currentTimeMillis)

    /**
     * Recharge [source] si sa copie est ancienne, ou dans tous les cas avec [force]. Les oubliés
     * viennent de l'historique : rien à charger.
     *
     * @return `false` si Spotify n'a pas répondu ; la copie précédente est alors conservée.
     */
    suspend fun refresh(
        source: CrateSource,
        force: Boolean = false,
    ): Boolean {
        if (source == CrateSource.Forgotten) return true
        val loadedAt = store.loadedAt(source).first()
        if (!force && loadedAt != null && nowMs() - loadedAt < FRESH_MS) return true
        val records = (if (source == CrateSource.Liked) likedTracks() else playlists()) ?: return false
        store.replace(source, records.distinctBy { it.key }, nowMs())
        return true
    }

    private suspend fun likedTracks(): List<CrateRecord>? {
        val records = mutableListOf<CrateRecord>()
        var offset: Int? = 0
        while (offset != null) {
            val page = spotify.savedTracks(offset = offset).getOrElse { return null }
            page.tracks.forEach { track ->
                records +=
                    CrateRecord(
                        kind = RecordKind.Track,
                        id = track.id.value,
                        title = track.name,
                        subtitle = track.artists.joinToString { it.name },
                        coverUrl = spotifyImageUrl(track.album?.cover?.url),
                        position = records.size,
                    )
            }
            offset = page.nextOffset
        }
        return records
    }

    private suspend fun playlists(): List<CrateRecord>? {
        val records = mutableListOf<CrateRecord>()
        var offset: Int? = 0
        while (offset != null) {
            val page = spotify.savedPlaylists(offset = offset).getOrElse { return null }
            page.playlists.forEach { playlist ->
                records +=
                    CrateRecord(
                        kind = RecordKind.Playlist,
                        id = playlist.id.value,
                        title = playlist.name,
                        coverUrl = spotifyImageUrl(playlist.cover?.url),
                        trackCount = playlist.trackCount,
                        position = records.size,
                    )
            }
            offset = page.nextOffset
        }
        return records
    }
}
