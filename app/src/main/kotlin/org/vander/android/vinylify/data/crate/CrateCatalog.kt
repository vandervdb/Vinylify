package org.vander.android.vinylify.data.crate

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.SpotifyClient
import javax.inject.Inject

/** En deçà, la copie locale est assez fraîche pour ne pas relire toute la collection. */
private const val FRESH_MS = 15L * 60 * 1_000

/** Pages demandées en même temps : davantage ferait risquer la limite de débit de Spotify. */
private const val PARALLEL_PAGES = 4
private const val PAGE_SIZE = 50
private const val PAGE_ATTEMPTS = 3
private const val RETRY_DELAY_MS = 1_000L

/** Avancement d'un chargement : [loaded] éléments lus sur [total]. */
data class CrateProgress(
    val loaded: Int,
    val total: Int,
)

private data class Page<T>(
    val items: List<T>,
    val total: Int,
    val nextOffset: Int?,
)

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
        onProgress: (CrateProgress) -> Unit = {},
    ): Boolean {
        if (source == CrateSource.Forgotten) return true
        val loadedAt = store.loadedAt(source).first()
        if (!force && loadedAt != null && nowMs() - loadedAt < FRESH_MS) return true
        val records = (if (source == CrateSource.Liked) likedTracks(onProgress) else playlists(onProgress)) ?: return false
        store.replace(source, records.distinctBy { it.key }, nowMs())
        return true
    }

    private suspend fun likedTracks(onProgress: (CrateProgress) -> Unit): List<CrateRecord>? =
        readAll(onProgress) { offset ->
            spotify.savedTracks(limit = PAGE_SIZE, offset = offset).map { Page(it.tracks, it.total, it.nextOffset) }
        }?.mapIndexed { index, track ->
            CrateRecord(
                kind = RecordKind.Track,
                id = track.id.value,
                title = track.name,
                subtitle = track.artists.joinToString { it.name },
                coverUrl = spotifyImageUrl(track.album?.cover?.url),
                position = index,
            )
        }

    private suspend fun playlists(onProgress: (CrateProgress) -> Unit): List<CrateRecord>? =
        readAll(onProgress) { offset ->
            spotify.savedPlaylists(limit = PAGE_SIZE, offset = offset).map { Page(it.playlists, it.total, it.nextOffset) }
        }?.mapIndexed { index, playlist ->
            CrateRecord(
                kind = RecordKind.Playlist,
                id = playlist.id.value,
                title = playlist.name,
                coverUrl = spotifyImageUrl(playlist.cover?.url),
                trackCount = playlist.trackCount,
                position = index,
            )
        }

    /**
     * La première page donne le total, les suivantes sont lues par groupes et rendues dans l'ordre.
     *
     * @return `null` dès qu'une page reste introuvable : une collection incomplète fausserait le tri.
     */
    private suspend fun <T> readAll(
        onProgress: (CrateProgress) -> Unit,
        fetch: suspend (offset: Int) -> Result<Page<T>>,
    ): List<T>? {
        val first = withRetries { fetch(0) } ?: return null
        val items = first.items.toMutableList()
        val start = first.nextOffset ?: return items
        onProgress(CrateProgress(start, first.total))
        (start until first.total step PAGE_SIZE).chunked(PARALLEL_PAGES).forEach { offsets ->
            val pages = coroutineScope { offsets.map { async { withRetries { fetch(it) } } }.awaitAll() }
            pages.forEach { items += it?.items ?: return null }
            onProgress(CrateProgress(minOf(offsets.last() + PAGE_SIZE, first.total), first.total))
        }
        return items
    }

    /** Une coupure passagère ne doit pas faire perdre les pages déjà lues. */
    private suspend fun <T> withRetries(fetch: suspend () -> Result<T>): T? {
        repeat(PAGE_ATTEMPTS) { attempt ->
            fetch().onSuccess { return it }
            if (attempt < PAGE_ATTEMPTS - 1) delay(RETRY_DELAY_MS * (attempt + 1))
        }
        return null
    }
}
