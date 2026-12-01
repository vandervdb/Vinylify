package org.vander.android.vinylify.data.history

import org.vander.spotify.model.PlayContextType
import org.vander.spotify.model.PlayHistory

/**
 * Ce dont on retient la dernière écoute.
 *
 * - [Track] : un titre, quelle que soit la façon dont il a été écouté.
 * - [Single] : un titre écouté hors d'un album, seul, depuis une playlist ou un artiste.
 * - [Album] : un album écouté comme album.
 * - [Playlist] : une playlist.
 */
enum class PlayKind { Track, Single, Album, Playlist }

/**
 * Dernière écoute connue de [id]. Elle survit à la purge du détail de l'historique.
 *
 * @property title `null` pour une playlist : l'historique n'en donne que l'identifiant.
 */
data class LastPlay(
    val kind: PlayKind,
    val id: String,
    val lastPlayedAtMs: Long,
    val title: String? = null,
    val subtitle: String? = null,
    val coverUrl: String? = null,
)

/** La dernière écoute de chaque titre, album et playlist présent dans [plays]. */
internal fun lastPlays(plays: List<PlayHistory>): List<LastPlay> =
    plays
        .flatMap { it.marks() }
        .groupBy { it.kind to it.id }
        .map { (_, marks) -> marks.maxBy { it.lastPlayedAtMs } }

private fun PlayHistory.marks(): List<LastPlay> {
    val track = track
    val album = track.album
    val artists = track.artists.joinToString { it.name }
    val asTrack = LastPlay(PlayKind.Track, track.id.value, playedAtMs, track.name, artists, album?.cover?.url)
    val context = context
    // Un album écouté comme album compte pour l'album ; tout le reste compte pour le titre.
    val unit =
        if (context?.type == PlayContextType.Album && album != null) {
            LastPlay(
                PlayKind.Album,
                context.id,
                playedAtMs,
                album.name,
                album.artists.joinToString { it.name }.ifEmpty { artists },
                album.cover?.url,
            )
        } else {
            asTrack.copy(kind = PlayKind.Single)
        }
    val playlist = context?.takeIf { it.type == PlayContextType.Playlist }?.let { LastPlay(PlayKind.Playlist, it.id, playedAtMs) }
    return listOfNotNull(asTrack, unit, playlist)
}
