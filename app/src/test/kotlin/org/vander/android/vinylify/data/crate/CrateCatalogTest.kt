package org.vander.android.vinylify.data.crate

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.vander.android.vinylify.testing.InMemoryCrateStore
import org.vander.android.vinylify.testing.OfflineSpotifyClient
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient

class CrateCatalogTest {
    private val client = FakeSpotifyClient()
    private val network = OfflineSpotifyClient(client)
    private val store = InMemoryCrateStore()
    private var now = 1_000_000L
    private val catalog = CrateCatalog(network, store) { now }

    @Test
    fun `toutes les pages de titres likes sont lues, dans l'ordre`() =
        runTest {
            client.likedTracks = (0 until 120).map { Track(TrackId("t$it"), "Titre $it") }

            assertTrue(catalog.refresh(CrateSource.Liked))

            val records = store.records(CrateSource.Liked).first()
            assertEquals(120, records.size)
            assertEquals("t119", records.last().id)
            assertEquals(119, records.last().position)
        }

    @Test
    fun `toutes les pages de playlists sont lues`() =
        runTest {
            client.userPlaylists = (0 until 70).map { Playlist(PlaylistId("p$it"), "Liste $it", trackCount = it) }

            catalog.refresh(CrateSource.Playlists)

            val records = store.records(CrateSource.Playlists).first()
            assertEquals(70, records.size)
            assertEquals(69, records.last().trackCount)
        }

    @Test
    fun `une copie recente n'est pas relue, sauf sur demande`() =
        runTest {
            catalog.refresh(CrateSource.Playlists)
            client.userPlaylists = listOf(Playlist(PlaylistId("p1"), "Neuve"))
            now += 60_000

            catalog.refresh(CrateSource.Playlists)
            assertTrue(store.records(CrateSource.Playlists).first().isEmpty())

            catalog.refresh(CrateSource.Playlists, force = true)
            assertEquals(1, store.records(CrateSource.Playlists).first().size)
        }

    @Test
    fun `une coupure passagere est rattrapee sans perdre les pages lues`() =
        runTest {
            client.likedTracks = (0 until 120).map { Track(TrackId("t$it"), "Titre $it") }
            network.failures = 2

            assertTrue(catalog.refresh(CrateSource.Liked))

            assertEquals(120, store.records(CrateSource.Liked).first().size)
        }

    @Test
    fun `l'avancement est annonce par groupes de pages, jusqu'au total`() =
        runTest {
            client.likedTracks = (0 until 320).map { Track(TrackId("t$it"), "Titre $it") }
            val steps = mutableListOf<CrateProgress>()

            catalog.refresh(CrateSource.Liked) { steps += it }

            assertEquals(listOf(50, 250, 320), steps.map { it.loaded })
            assertEquals(setOf(320), steps.map { it.total }.toSet())
            assertEquals((0 until 320).map { "t$it" }, store.records(CrateSource.Liked).first().map { it.id })
        }

    @Test
    fun `un echec garde la copie precedente`() =
        runTest {
            client.userPlaylists = listOf(Playlist(PlaylistId("p1"), "Matin"))
            catalog.refresh(CrateSource.Playlists)
            network.failures = Int.MAX_VALUE

            assertFalse(catalog.refresh(CrateSource.Playlists, force = true))

            assertEquals(1, store.records(CrateSource.Playlists).first().size)
        }

    @Test
    fun `un premier chargement en echec ne marque pas la collection comme lue`() =
        runTest {
            network.failures = Int.MAX_VALUE

            catalog.refresh(CrateSource.Liked)

            assertNull(store.loadedAt(CrateSource.Liked).first())
        }
}
