package org.vander.android.vinylify.feature.crate

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.vander.android.vinylify.data.crate.CrateCatalog
import org.vander.android.vinylify.data.crate.CrateSource
import org.vander.android.vinylify.data.history.HistorySync
import org.vander.android.vinylify.data.history.LastPlay
import org.vander.android.vinylify.data.history.PlayKind
import org.vander.android.vinylify.testing.InMemoryCrateStore
import org.vander.android.vinylify.testing.InMemoryPlayHistoryStore
import org.vander.android.vinylify.testing.MainDispatcherRule
import org.vander.android.vinylify.testing.OfflineSpotifyClient
import org.vander.android.vinylify.testing.testLogger
import org.vander.spotify.android.testing.FakeSpotifyPlayer
import org.vander.spotify.android.testing.PlayerCommand
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient
import kotlin.random.Random

private const val NOW = 100_000_000_000L

class CrateViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val client =
        FakeSpotifyClient().apply {
            userPlaylists = (1..3).map { Playlist(PlaylistId("p$it"), "Liste $it", trackCount = 10) }
            likedTracks = (1..3).map { Track(TrackId("t$it"), "Titre $it") }
        }
    private val network = OfflineSpotifyClient(client)
    private val player = FakeSpotifyPlayer()
    private val store = InMemoryCrateStore()
    private val history = InMemoryPlayHistoryStore()
    private val collector = CoroutineScope(Dispatchers.Unconfined)

    @After
    fun tearDown() = collector.cancel()

    private fun viewModel(authorized: Boolean = true): CrateViewModel {
        if (authorized) client.emitSession(SessionState.Authorized)
        return CrateViewModel(
            client,
            player,
            CrateCatalog(network, store) { NOW },
            store,
            history,
            HistorySync(client, history) { NOW },
            testLogger(),
            Random(1),
        ) { NOW }.also { it.state.launchIn(collector) }
    }

    @Test
    fun `au depart les playlists sont choisies, liste fermee, la premiere sur le bac`() {
        val state = viewModel().state.value

        assertEquals(CrateSource.Playlists, state.source)
        assertFalse(state.listOpen)
        assertEquals("p1", state.current?.id)
        assertFalse(state.loading)
    }

    @Test
    fun `un bouton ouvre sa liste, le meme la referme sans changer la selection`() {
        val subject = viewModel()

        subject.select(CrateSource.Liked)
        assertTrue(subject.state.value.listOpen)

        subject.select(CrateSource.Liked)
        assertFalse(subject.state.value.listOpen)
        assertEquals(CrateSource.Liked, subject.state.value.source)
    }

    @Test
    fun `le disque absent de la nouvelle selection est remplace par l'un des siens`() {
        val subject = viewModel()

        subject.select(CrateSource.Liked)

        assertEquals("t1", subject.state.value.current?.id)
    }

    @Test
    fun `la selection va de la plus ancienne ecoute a la plus recente`() {
        history.lastPlays.value =
            listOf(LastPlay(PlayKind.Playlist, "p1", NOW - 10), LastPlay(PlayKind.Playlist, "p3", NOW - 99))

        val state = viewModel().state.value

        assertEquals(listOf("p2", "p3", "p1"), state.records.map { it.id })
    }

    @Test
    fun `piocher pose un autre disque de la selection`() {
        val subject = viewModel()
        val before = subject.state.value.current

        subject.draw()

        val riffle = checkNotNull(subject.state.value.riffle)
        assertEquals(5, riffle.size)
        assertEquals(before, subject.state.value.current)

        subject.finishDraw()

        assertNull(subject.state.value.riffle)
        assertEquals(riffle.last(), subject.state.value.current)
        assertNotEquals(before, subject.state.value.current)
    }

    @Test
    fun `pendant un tirage ni le bac ni la selection ne changent`() {
        val subject = viewModel()
        subject.draw()
        val riffle = subject.state.value.riffle

        subject.draw()
        subject.select(CrateSource.Liked)
        subject.place(subject.state.value.records.last().key)
        subject.step(1)
        subject.listen()

        val state = subject.state.value
        assertEquals(riffle, state.riffle)
        assertEquals(CrateSource.Playlists, state.source)
        assertEquals("p1", state.current?.id)
        assertFalse(state.canDraw)
        assertTrue(player.commands.isEmpty())
    }

    @Test
    fun `avec un seul disque on ne peut pas piocher`() {
        client.userPlaylists = listOf(Playlist(PlaylistId("seule"), "Seule"))

        assertFalse(viewModel().state.value.canDraw)
    }

    @Test
    fun `feuilleter avance et recule dans la selection`() {
        val subject = viewModel()

        subject.step(1)
        assertEquals("p2", subject.state.value.current?.id)

        subject.step(-1)
        subject.step(-1)
        assertEquals("p3", subject.state.value.current?.id)
    }

    @Test
    fun `une ecoute qui reclasse la selection ne change pas le disque pose`() {
        val subject = viewModel()

        history.lastPlays.value = listOf(LastPlay(PlayKind.Playlist, "p1", NOW))

        assertEquals("p1", subject.state.value.current?.id)
    }

    @Test
    fun `les oublies viennent de l'historique`() {
        history.lastPlays.value = listOf(LastPlay(PlayKind.Single, "vieux", 1, title = "Vieux titre"))
        val subject = viewModel()

        subject.select(CrateSource.Forgotten)

        assertEquals("vieux", subject.state.value.current?.id)
    }

    @Test
    fun `une selection vide ne propose aucun disque`() {
        val subject = viewModel()

        subject.select(CrateSource.Forgotten)

        assertNull(subject.state.value.current)
        assertFalse(subject.state.value.loading)
    }

    @Test
    fun `un premier chargement en echec le dit, et reessayer remplit le bac`() {
        val subject = viewModel(authorized = false)
        client.emitSession(SessionState.Authorized)
        network.failures = Int.MAX_VALUE
        subject.select(CrateSource.Liked)
        main.advanceUntilIdle()

        assertEquals(CrateProblem.Refresh, subject.state.value.problem)

        network.failures = 0
        subject.retry()

        assertNull(subject.state.value.problem)
        assertEquals(3, subject.state.value.records.size)
    }

    @Test
    fun `ecouter un titre like lit la collection a partir de son rang`() =
        runBlocking {
            player.connect()
            val subject = viewModel()
            subject.select(CrateSource.Liked)
            subject.step(2)
            // Un nouveau like en tête décale tout d'un rang.
            client.likedTracks = listOf(Track(TrackId("neuf"), "Neuf")) + client.likedTracks

            subject.listen()

            assertEquals(PlayerCommand.PlayLikedTracks(3), player.commands.last())
        }

    @Test
    fun `une lecture impossible est signalee, et effacee au disque suivant`() {
        val subject = viewModel()

        subject.listen()
        assertEquals(CrateProblem.Playback, subject.state.value.problem)

        subject.step(1)
        assertNull(subject.state.value.problem)
    }
}
