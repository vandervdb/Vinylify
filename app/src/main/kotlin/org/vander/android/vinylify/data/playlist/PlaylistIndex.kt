package org.vander.android.vinylify.data.playlist

import co.touchlab.kermit.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.util.logFailure
import org.vander.spotify.SpotifyClient
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.TrackId
import javax.inject.Inject
import javax.inject.Singleton

/** Contenu d'une playlist tel qu'il était à la version [snapshotId]. */
@Serializable
data class IndexedPlaylist(
    val snapshotId: String?,
    val tracks: Set<String>,
)

/** L'index d'un compte : changer de compte le remet à zéro. */
@Serializable
data class PlaylistIndexData(
    val userId: String,
    val playlists: Map<String, IndexedPlaylist> = emptyMap(),
)

interface PlaylistIndexStore {
    suspend fun load(): PlaylistIndexData?

    suspend fun save(data: PlaylistIndexData)
}

/**
 * Quels titres sont dans une des playlists modifiables de l'utilisateur, pour remplir le cœur.
 *
 * Spotify n'indique nulle part qu'un titre est dans une playlist : il faut lire leur contenu.
 * Pour limiter les appels, chaque playlist est mémorisée avec son `snapshot_id` et n'est relue
 * que s'il a changé. La première synchronisation coûte donc un appel par tranche de 100 titres
 * et par playlist ; les suivantes, la liste des playlists plus les seules playlists modifiées.
 */
@Singleton
class PlaylistIndex
    @Inject
    constructor(
        private val spotify: SpotifyClient,
        private val store: PlaylistIndexStore,
        logger: Logger,
    ) {
        private val log = logger.withTag("PlaylistIndex")
        private val mutex = Mutex()
        private var data: PlaylistIndexData? = null

        private val _tracks = MutableStateFlow<Set<TrackId>>(emptySet())

        /** Les titres présents dans au moins une playlist modifiable. */
        val tracks: StateFlow<Set<TrackId>> = _tracks.asStateFlow()

        /** Met l'index à jour ; sans réseau ou en cas d'échec, ce qui est déjà connu est conservé. */
        suspend fun sync() =
            mutex.withLock {
                val me = spotify.currentUser().logFailure(log) { "Current user failed to load" }.getOrNull()?.id?.value ?: return@withLock
                val known = (data ?: store.load())?.takeIf { it.userId == me } ?: PlaylistIndexData(me)
                publish(known)

                val editable = editablePlaylists(me) ?: return@withLock
                // Part de l'existant : une playlist dont la relecture échoue garde son ancien contenu.
                val next = editable.associate { it.id.value to known.playlists[it.id.value] }.filterValues { it != null }
                    .mapValues { it.value!! }.toMutableMap()
                publish(PlaylistIndexData(me, next))

                for (playlist in editable) {
                    val before = known.playlists[playlist.id.value]
                    if (before != null && playlist.snapshotId != null && before.snapshotId == playlist.snapshotId) continue
                    val ids =
                        spotify
                            .playlistTrackIds(playlist.id)
                            .logFailure(log) { "Tracks of ${playlist.id.value} failed to load" }
                            .getOrNull() ?: continue
                    next[playlist.id.value] = IndexedPlaylist(playlist.snapshotId, ids.mapTo(HashSet()) { it.value })
                    publish(PlaylistIndexData(me, next))
                }
                store.save(PlaylistIndexData(me, next))
            }

        /**
         * Retient un ajout fait depuis l'app, pour que le cœur le montre tout de suite. Le
         * `snapshot_id` reste l'ancien : la playlist sera relue à la prochaine synchronisation.
         */
        suspend fun recordAdded(
            playlist: PlaylistId,
            track: TrackId,
        ) = mutex.withLock {
            val current = data ?: return@withLock
            val entry = current.playlists[playlist.value] ?: IndexedPlaylist(null, emptySet())
            val updated = current.copy(playlists = current.playlists + (playlist.value to entry.copy(tracks = entry.tracks + track.value)))
            publish(updated)
            store.save(updated)
        }

        private fun publish(index: PlaylistIndexData) {
            data = index
            _tracks.value = index.playlists.values.flatMapTo(HashSet()) { playlist -> playlist.tracks.map(::TrackId) }
        }

        /** Toutes les pages, sans doublon ; `null` si une page n'a pas pu être lue. */
        private suspend fun editablePlaylists(userId: String): List<Playlist>? {
            val result = LinkedHashMap<PlaylistId, Playlist>()
            var offset: Int? = 0
            while (offset != null) {
                val page =
                    spotify.savedPlaylists(offset = offset).logFailure(log) { "Playlists page $offset failed" }.getOrNull() ?: return null
                page.playlists.filter { it.collaborative || it.ownerId == userId }.forEach { result.putIfAbsent(it.id, it) }
                offset = page.nextOffset
            }
            return result.values.toList()
        }
    }
