package org.vander.android.vinylify.testing

import org.vander.spotify.SpotifyClient
import org.vander.spotify.SpotifyError
import org.vander.spotify.model.SavedPlaylistsPage
import org.vander.spotify.model.SavedTracksPage
import org.vander.spotify.testing.FakeSpotifyClient

/** [client], dont les lectures de collections échouent tant que [failures] n'est pas épuisé. */
class OfflineSpotifyClient(
    private val client: FakeSpotifyClient,
) : SpotifyClient by client {
    /** Nombre de lectures encore à faire échouer. */
    var failures = 0

    private fun <T> failure(): Result<T>? {
        if (failures <= 0) return null
        failures--
        return Result.failure(SpotifyError.Network(IllegalStateException("hors ligne")))
    }

    override suspend fun savedPlaylists(
        limit: Int,
        offset: Int,
    ): Result<SavedPlaylistsPage> = failure() ?: client.savedPlaylists(limit, offset)

    override suspend fun savedTracks(
        limit: Int,
        offset: Int,
    ): Result<SavedTracksPage> = failure() ?: client.savedTracks(limit, offset)
}
