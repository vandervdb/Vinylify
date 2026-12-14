package org.vander.android.vinylify.feature.player

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.vander.android.vinylify.data.playlist.InMemoryIndexStore
import org.vander.android.vinylify.data.playlist.PlaylistIndex
import org.vander.android.vinylify.feature.widget.PlayerLink
import org.vander.android.vinylify.testing.MainDispatcherRule
import org.vander.android.vinylify.testing.testLogger
import org.vander.spotify.SpotifyError
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.PlayerConnection
import org.vander.spotify.android.RepeatMode
import org.vander.spotify.android.testing.FakeSpotifyPlayer
import org.vander.spotify.android.testing.PlayerCommand
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.Album
import org.vander.spotify.model.Image
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.Queue
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient
import org.vander.spotify.testing.SpotifyCall

@OptIn(ExperimentalCoroutinesApi::class)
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

    private fun viewModel() = PlayerViewModel(client, player, testLogger(), PlayerLink(player), PlaylistIndex(client, InMemoryIndexStore(), testLogger()))

    private fun queued(
        current: Track,
        vararg upcoming: String,
    ) = Queue(current, upcoming.map { Track(TrackId(it), it) })

    private fun playingViewModel(): PlayerViewModel {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        return subject
    }

    @Test
    fun `une lecture partie ailleurs efface la suite perimee`() {
        client.emitQueue(queued(Track(TrackId("t1"), "t1"), "t2", "t3"))
        val subject = playingViewModel()
        player.emitNowPlaying(nowPlaying())

        // La file de Spotify n'a pas encore suivi : elle annonce toujours l'ancien titre.
        player.emitNowPlaying(nowPlaying().copy(track = TrackId("ailleurs"), title = "Ailleurs"))

        assertTrue(subject.upcoming.value.isEmpty())
    }

    @Test
    fun `la file est acceptee quand Spotify joue le titre sous un autre identifiant`() {
        client.emitQueue(queued(Track(TrackId("original"), "Sous la neige"), "t2"))
        val subject = playingViewModel()

        player.emitNowPlaying(nowPlaying())

        assertEquals(listOf(TrackId("t2")), subject.upcoming.value.map { it.id })
    }

    @Test
    fun `les titres a suivre likes sont reconnus`() {
        val client = FakeSpotifyClient(savedTracks = setOf(TrackId("t3")))
        client.emitQueue(Queue(Track(TrackId("t1"), "t1"), listOf("t2", "t3").map { Track(TrackId(it), it) }))
        val subject = PlayerViewModel(client, player, testLogger(), PlayerLink(player), PlaylistIndex(client, InMemoryIndexStore(), testLogger()))
        client.emitSession(SessionState.Authorized)
        runBlocking { player.connect() }

        player.emitNowPlaying(nowPlaying())

        assertEquals(false, subject.savedById.value[TrackId("t2")])
        assertEquals(true, subject.savedById.value[TrackId("t3")])
    }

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

    private fun queueOf(vararg ids: String) =
        Queue(currentlyPlaying = Track(TrackId("t1"), "t1"), upcoming = ids.map { Track(TrackId(it), it) })

    @Test
    fun `toucher un titre a suivre saute jusqu'a lui sans remplacer la file`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        client.emitQueue(queueOf("t2", "t3", "t4"))
        player.emitNowPlaying(nowPlaying())

        subject.playUpcoming(2)

        assertEquals(List<PlayerCommand>(3) { PlayerCommand.SkipNext }, player.commands)
    }

    @Test
    fun `la platine reste sur le titre de depart tant que dure le defilement`() =
        runTest {
            val subject = viewModel()
            client.emitSession(SessionState.Authorized)
            client.emitQueue(queueOf("t2", "t3", "t4"))
            player.emitNowPlaying(nowPlaying())

            subject.playUpcoming(2)
            player.emitNowPlaying(nowPlaying().copy(track = TrackId("t4")))
            advanceTimeBy(RIFFLE_DELAY_MS + RIFFLE_MS + RIFFLE_SETTLE_MS - 1L)

            assertEquals(TrackId("t1"), subject.queueJump.value?.from?.track)
            assertEquals(listOf(TrackId("t2"), TrackId("t3"), TrackId("t4")), subject.queueJump.value?.covers?.map { it.trackKey })

            advanceTimeBy(2)
            assertNull(subject.queueJump.value)
        }

    @Test
    fun `le coeur reste celui du titre de depart tant que dure le defilement`() =
        runTest {
            val subject = viewModel()
            client.emitSession(SessionState.Authorized)
            client.emitQueue(queueOf("t2", "t3"))
            player.emitNowPlaying(nowPlaying())
            subject.toggleSave()

            subject.playUpcoming(1)
            player.emitNowPlaying(nowPlaying().copy(track = TrackId("t3")))

            assertEquals(true, subject.queueJump.value?.fromSaved)
            assertEquals(false, subject.isSaved.value)
        }

    @Test
    fun `si le titre choisi n'arrive pas, la platine finit par suivre la lecture`() =
        runTest {
            val subject = viewModel()
            client.emitSession(SessionState.Authorized)
            client.emitQueue(queueOf("t2", "t3"))
            player.emitNowPlaying(nowPlaying())

            subject.playUpcoming(1)
            advanceTimeBy(10_000)

            assertNull(subject.queueJump.value)
        }

    @Test
    fun `le titre juste suivant se passe de defilement`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        client.emitQueue(queueOf("t2", "t3"))
        player.emitNowPlaying(nowPlaying())

        subject.playUpcoming(0)

        assertNull(subject.queueJump.value)
        assertEquals(listOf<PlayerCommand>(PlayerCommand.SkipNext), player.commands)
    }

    @Test
    fun `une place hors de la file ne fait rien`() {
        val subject = viewModel()
        client.emitSession(SessionState.Authorized)
        client.emitQueue(queueOf("t2"))
        player.emitNowPlaying(nowPlaying())

        subject.playUpcoming(5)

        assertEquals(emptyList<PlayerCommand>(), player.commands)
    }

    @Test
    fun `les titres a suivre avancent avec le titre joue`() {
        val subject = viewModel()
        client.emitQueue(queueOf("t2", "t3"))
        player.emitNowPlaying(nowPlaying())

        player.emitNowPlaying(nowPlaying().copy(track = TrackId("t2")))

        assertEquals(listOf(TrackId("t3")), subject.upcoming.value.map { it.id })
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

    @Test
    fun `interpolatePosition avance meme quand la duree est inconnue`() {
        val unknownDuration = nowPlaying().copy(durationMs = 0, positionMs = 5_000)

        assertEquals(5_000L, interpolatePosition(unknownDuration))
    }

    @Test
    fun `interpolatePosition ne depasse pas la duree connue`() {
        val past = nowPlaying().copy(durationMs = 1_000, positionMs = 5_000)

        assertEquals(1_000L, interpolatePosition(past))
    }

    private fun playlist(
        id: String,
        ownerId: String,
    ) = Playlist(PlaylistId(id), id, ownerId = ownerId)

    @Test
    fun `la fenetre des playlists ne propose que celles ou l'on peut ecrire`() {
        client.userPlaylists = listOf(playlist("a", "fake-user"), playlist("b", "autre"))
        val subject = playingViewModel()
        player.emitNowPlaying(nowPlaying())

        subject.openPlaylistPicker()

        val state = subject.picker.value!!
        assertEquals(listOf("a"), state.playlists.map { it.name })
        assertEquals(false, state.loading)
    }

    @Test
    fun `une playlist rendue deux fois n'apparait qu'une fois`() {
        client.userPlaylists = listOf(playlist("a", "fake-user"), playlist("a", "fake-user"))
        val subject = playingViewModel()
        player.emitNowPlaying(nowPlaying())

        subject.openPlaylistPicker()

        assertEquals(listOf("a"), subject.picker.value!!.playlists.map { it.name })
    }

    @Test
    fun `le coeur est plein quand le titre est dans une playlist sans etre like`() {
        client.userPlaylists = listOf(playlist("a", "fake-user").copy(snapshotId = "s1"))
        client.playlistTracks[PlaylistId("a")] = setOf(TrackId("t1"))
        val subject = playingViewModel()

        player.emitNowPlaying(nowPlaying())

        assertEquals(true, subject.heartFilled.value)
        // Le tap, lui, reste celui des titres likes : l'etat « like » n'a pas bouge.
        assertEquals(false, subject.isSaved.value)
    }

    @Test
    fun `sans titre joue la fenetre ne s'ouvre pas`() {
        val subject = playingViewModel()

        subject.openPlaylistPicker()

        assertNull(subject.picker.value)
    }

    @Test
    fun `ajouter a une playlist referme la fenetre et l'annonce`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "fake-user"))
            val subject = playingViewModel()
            player.emitNowPlaying(nowPlaying())
            subject.openPlaylistPicker()
            val results = mutableListOf<PlaylistAddResult>()
            backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { subject.pickerResults.collect { results += it } }

            subject.addToPlaylist(subject.picker.value!!.playlists.single())
            runCurrent()

            assertNull(subject.picker.value)
            assertEquals(listOf<PlaylistAddResult>(PlaylistAddResult.Added("a")), results)
            assertTrue(SpotifyCall.AddToPlaylist(PlaylistId("a"), TrackId("t1")) in client.calls)
        }

    @Test
    fun `un refus 403 garde la fenetre ouverte et demande de se reconnecter`() =
        runTest {
            client.userPlaylists = listOf(playlist("a", "fake-user"))
            val subject = playingViewModel()
            player.emitNowPlaying(nowPlaying())
            subject.openPlaylistPicker()
            val results = mutableListOf<PlaylistAddResult>()
            backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { subject.pickerResults.collect { results += it } }
            client.nextFailure = SpotifyError.Api(403, "Forbidden")

            subject.addToPlaylist(subject.picker.value!!.playlists.single())
            runCurrent()

            assertEquals(listOf<PlaylistAddResult>(PlaylistAddResult.NeedsReconnect), results)
            assertEquals(false, subject.picker.value!!.adding)
        }
}
