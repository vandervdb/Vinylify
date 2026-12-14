package org.vander.android.vinylify.data.playlist

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.vander.android.vinylify.testing.testLogger
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient
import org.vander.spotify.testing.SpotifyCall

class InMemoryIndexStore(
    var saved: PlaylistIndexData? = null,
) : PlaylistIndexStore {
    override suspend fun load() = saved

    override suspend fun save(data: PlaylistIndexData) {
        saved = data
    }
}

class PlaylistIndexTest {
    private val client = FakeSpotifyClient()
    private val store = InMemoryIndexStore()
    private val index = PlaylistIndex(client, store, testLogger())

    private fun playlist(
        id: String,
        snapshot: String,
        owner: String = "fake-user",
        collaborative: Boolean = false,
    ) = Playlist(PlaylistId(id), id, ownerId = owner, collaborative = collaborative, snapshotId = snapshot)

    private fun reads() = client.calls.filterIsInstance<SpotifyCall.GetPlaylistTrackIds>().map { it.playlist.value }

    @Test
    fun `l'index reunit les titres des playlists modifiables`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "1"), playlist("b", "1", owner = "autre"), playlist("c", "1", owner = "autre", collaborative = true))
            client.playlistTracks[PlaylistId("a")] = setOf(TrackId("t1"))
            client.playlistTracks[PlaylistId("b")] = setOf(TrackId("t2"))
            client.playlistTracks[PlaylistId("c")] = setOf(TrackId("t3"))

            index.sync()

            assertEquals(setOf(TrackId("t1"), TrackId("t3")), index.tracks.value)
        }

    @Test
    fun `une playlist inchangee n'est pas relue`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "1"), playlist("b", "1"))
            index.sync()

            client.userPlaylists = listOf(playlist("a", "1"), playlist("b", "2"))
            index.sync()

            assertEquals(listOf("a", "b", "b"), reads())
        }

    @Test
    fun `l'index est relu depuis le disque sans rappeler les playlists`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "1"))
            client.playlistTracks[PlaylistId("a")] = setOf(TrackId("t1"))
            index.sync()

            val reopened = PlaylistIndex(client, store, testLogger())
            reopened.sync()

            assertEquals(setOf(TrackId("t1")), reopened.tracks.value)
            assertEquals(listOf("a"), reads())
        }

    @Test
    fun `changer de compte repart de zero`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "1"))
            client.playlistTracks[PlaylistId("a")] = setOf(TrackId("t1"))
            store.saved = PlaylistIndexData("ancien", mapOf("a" to IndexedPlaylist("1", setOf("vieux"))))

            index.sync()

            assertEquals(setOf(TrackId("t1")), index.tracks.value)
        }

    @Test
    fun `un ajout est visible tout de suite`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "1"))
            index.sync()
            assertFalse(TrackId("t9") in index.tracks.value)

            index.recordAdded(PlaylistId("a"), TrackId("t9"))

            assertTrue(TrackId("t9") in index.tracks.value)
        }
}
