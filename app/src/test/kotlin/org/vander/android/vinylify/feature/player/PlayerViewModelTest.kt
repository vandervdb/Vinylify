package org.vander.android.vinylify.feature.player

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.vander.android.vinylify.testing.MainDispatcherRule
import org.vander.spotify.SpotifyError
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.PlayerConnection
import org.vander.spotify.android.RepeatMode
import org.vander.spotify.android.testing.FakeSpotifyPlayer
import org.vander.spotify.android.testing.PlayerCommand
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.Album
import org.vander.spotify.model.Image
import org.vander.spotify.model.Queue
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient

class PlayerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val client = FakeSpotifyClient()
    private val player = FakeSpotifyPlayer()

    private fun nowPlaying(
        paused: Boolean = false,
        shuffle: Boolean = false,
        repeat: RepeatMode = RepeatMode.Off,
    ) = NowPlaying(
        track = TrackId("t1"),
        title = "Sous la neige",
        artist = "Elia Faure",
        album = "Nuits blanches",
        coverImageUri = null,
        durationMs = 268_000,
        positionMs = 0,
        isPaused = paused,
        shuffle = shuffle,
        repeat = repeat,
        emittedAtElapsedMs = 0,
    )

    private fun viewModel() = PlayerViewModel(client, player)

    @Test
    fun `la liaison App Remote s'ouvre quand la session est autorisee, pas avant`() {
        viewModel()
        assertEquals(PlayerConnection.NotConnected, player.connection.value)

        client.emitSession(SessionState.Authorized)

        assertEquals(PlayerConnection.Connected, player.connection.value)
    }

    private val lost = SpotifyError.Network(IllegalStateException("liaison coupee"))

    @Test
    fun `une liaison coupee est rouverte au retour au premier plan`() =
        runTest {
            val subject = viewModel()
            client.emitSession(SessionState.Authorized)
            player.nextConnectFailure = lost
            player.connect()

            subject.reconnectWhenLost()

            assertEquals(PlayerConnection.Connected, player.connection.value)
            assertEquals(3, player.connectCalls)
        }

    @Test
    fun `une coupure signalee apres le retour au premier plan est aussi rattrapee`() =
        runTest {
            val subject = viewModel()
            client.emitSession(SessionState.Authorized)
            val watcher = launch(start = CoroutineStart.UNDISPATCHED) { subject.reconnectWhenLost() }
            assertEquals(1, player.connectCalls)

            player.nextConnectFailure = lost
            player.connect()
            watcher.join()

            assertEquals(PlayerConnection.Connected, player.connection.value)
            assertEquals(3, player.connectCalls)
        }

    @Test
    fun `une liaison ouverte n'est pas rouverte`() =
        runTest {
            val subject = viewModel()
            client.emitSession(SessionState.Authorized)

            val watcher = launch(start = CoroutineStart.UNDISPATCHED) { subject.reconnectWhenLost() }

            assertEquals(1, player.connectCalls)
            watcher.cancel()
        }

    @Test
    fun `la pochette suivante est connue des le changement de titre, avant la relecture de la file`() {
        val queued = listOf("t2", "t3").map { Track(TrackId(it), it, album = Album(it, it, listOf(Image("https://i/$it")))) }
        val subject = viewModel()
        client.emitQueue(Queue(currentlyPlaying = Track(TrackId("t1"), "t1"), upcoming = queued))
        player.emitNowPlaying(nowPlaying())
        assertEquals("https://i/t2", subject.neighbors.value.next?.coverUrl)

        // La file n'a pas encore suivi : elle annonce toujours t1 en cours.
        player.emitNowPlaying(nowPlaying().copy(track = TrackId("t2")))

        assertEquals("https://i/t3", subject.neighbors.value.next?.coverUrl)
    }

    @Test
    fun `togglePlayPause met en pause un titre qui joue`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        player.emitNowPlaying(nowPlaying(paused = false))

        subject.togglePlayPause()

        assertEquals(listOf<PlayerCommand>(PlayerCommand.Pause), player.commands)
    }

    @Test
    fun `togglePlayPause reprend un titre en pause`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        player.emitNowPlaying(nowPlaying(paused = true))

        subject.togglePlayPause()

        assertEquals(listOf<PlayerCommand>(PlayerCommand.Resume), player.commands)
    }

    @Test
    fun `cycleRepeat enchaine Off, Context, Track, Off`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)

        listOf(RepeatMode.Off, RepeatMode.Context, RepeatMode.Track).forEach { current ->
            player.emitNowPlaying(nowPlaying(repeat = current))
            subject.cycleRepeat()
        }

        assertEquals(
            listOf<PlayerCommand>(
                PlayerCommand.SetRepeat(RepeatMode.Context),
                PlayerCommand.SetRepeat(RepeatMode.Track),
                PlayerCommand.SetRepeat(RepeatMode.Off),
            ),
            player.commands,
        )
    }

    @Test
    fun `sans lecture les commandes ne font rien`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)

        subject.togglePlayPause()
        subject.toggleShuffle()

        assertEquals(emptyList<PlayerCommand>(), player.commands)
        assertNull(subject.isSaved.value)
    }

    @Test
    fun `l'etat like du titre est relu puis bascule par toggleSave`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)

        player.emitNowPlaying(nowPlaying())
        assertEquals(false, subject.isSaved.value)

        subject.toggleSave()

        assertEquals(true, subject.isSaved.value)
    }

    @Test
    fun `toggleSave a l'etat inconnu relit l'etat au lieu de deviner`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        // La lecture de l'etat du titre echoue : l'etat reste inconnu.
        client.nextFailure = org.vander.spotify.SpotifyError.Network(IllegalStateException("hors ligne"))
        player.emitNowPlaying(nowPlaying())
        assertNull(subject.isSaved.value)

        subject.toggleSave()

        assertEquals(false, subject.isSaved.value)
    }

    @Test
    fun `previousTrack passe au titre precedent des le debut du titre`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        player.emitNowPlaying(nowPlaying().copy(positionMs = 1_000))

        subject.previousTrack()

        assertEquals(listOf<PlayerCommand>(PlayerCommand.SkipPrevious), player.commands)
    }

    @Test
    fun `previousTrack passe 3 secondes enchaine deux appels, le premier ne faisant que redemarrer`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        player.emitNowPlaying(nowPlaying().copy(positionMs = 45_000))

        subject.previousTrack()

        assertEquals(listOf<PlayerCommand>(PlayerCommand.SkipPrevious, PlayerCommand.SkipPrevious), player.commands)
    }

    @Test
    fun `previousTrack sans lecture ne fait rien`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)

        subject.previousTrack()

        assertEquals(emptyList<PlayerCommand>(), player.commands)
    }
}
