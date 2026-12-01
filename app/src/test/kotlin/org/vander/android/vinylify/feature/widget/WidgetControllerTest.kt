package org.vander.android.vinylify.feature.widget

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.vander.spotify.SpotifyError
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.PlayerConnection
import org.vander.spotify.android.RepeatMode
import org.vander.spotify.android.testing.FakeSpotifyPlayer
import org.vander.spotify.android.testing.PlayerCommand
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetControllerTest {
    private val playing =
        NowPlaying(TrackId("t1"), "Sous la neige", "Elia Faure", "Nuits blanches", null, 268_000, 10_000, false, false, RepeatMode.Off, 0)
    private val player = FakeSpotifyPlayer()
    private val link = PlayerLink(player)
    private val spotify = FakeSpotifyClient()
    private val subject = WidgetController(player, link, spotify)

    @Test
    fun `un appui agit, rend le nouvel etat puis ferme la liaison`() =
        runTest {
            player.emitNowPlaying(playing)
            val result = async(start = CoroutineStart.UNDISPATCHED) { subject.run(WidgetAction.TogglePlayPause) }
            runCurrent()

            player.emitNowPlaying(playing.copy(isPaused = true))

            assertEquals(WidgetState.Playing(playing.copy(isPaused = true)), result.await())
            assertEquals(listOf<PlayerCommand>(PlayerCommand.Pause), player.commands)
            assertEquals(PlayerConnection.NotConnected, player.connection.value)
        }

    @Test
    fun `suivant attend le changement de titre`() =
        runTest {
            player.emitNowPlaying(playing)
            val result = async(start = CoroutineStart.UNDISPATCHED) { subject.run(WidgetAction.Next) }
            runCurrent()

            player.emitNowPlaying(playing.copy(isPaused = true))
            runCurrent()
            assertFalse(result.isCompleted)
            player.emitNowPlaying(playing.copy(track = TrackId("t2")))

            assertEquals(WidgetState.Playing(playing.copy(track = TrackId("t2"))), result.await())
        }

    @Test
    fun `la liaison tenue par l'application reste ouverte`() =
        runTest {
            link.retain()
            player.emitNowPlaying(playing)

            subject.run(WidgetAction.Refresh)

            assertEquals(PlayerConnection.Connected, player.connection.value)
            link.release()
            assertEquals(PlayerConnection.NotConnected, player.connection.value)
        }

    @Test
    fun `Spotify injoignable donne l'etat non relie`() =
        runTest {
            player.nextConnectFailure = SpotifyError.Network(IllegalStateException("absent"))

            assertEquals(WidgetState.Disconnected, subject.run(WidgetAction.TogglePlayPause))
            assertTrue(player.commands.isEmpty())
        }

    @Test
    fun `sans titre annonce rien n'est commande`() =
        runTest {
            assertEquals(WidgetState.Idle, subject.run(WidgetAction.Next))
            assertTrue(player.commands.isEmpty())
        }

    @Test
    fun `le coeur bascule l'etat like du titre joue`() =
        runTest {
            player.emitNowPlaying(playing)

            subject.run(WidgetAction.ToggleSave)

            assertEquals(true, spotify.isSaved(TrackId("t1")).getOrThrow())
            assertTrue(player.commands.isEmpty())
        }

    @Test
    fun `un etat like illisible n'ecrit rien`() =
        runTest {
            player.emitNowPlaying(playing)
            spotify.nextFailure = SpotifyError.Network(IllegalStateException("hors ligne"))

            subject.run(WidgetAction.ToggleSave)

            assertEquals(false, spotify.isSaved(TrackId("t1")).getOrThrow())
        }

    @Test
    fun `le widget n'est suivi que si l'application tient la liaison`() =
        runTest {
            player.emitNowPlaying(playing)
            subject.run(WidgetAction.Refresh)
            assertFalse(subject.followed)

            link.retain()
            player.emitNowPlaying(playing)
            subject.run(WidgetAction.Refresh)

            assertTrue(subject.followed)
        }

    @Test
    fun `une liaison perdue garde le titre, marque comme non suivi`() =
        runTest {
            val seen = mutableListOf<WidgetSnapshot>()
            val watching = launch(UnconfinedTestDispatcher(testScheduler)) { widgetSnapshots(player).collect { seen += it } }
            player.connect()
            player.emitNowPlaying(playing)

            player.disconnect()

            assertEquals(WidgetSnapshot(playing, live = false), seen.last())
            assertTrue(WidgetSnapshot(playing, live = true) in seen)
            watching.cancel()
        }

    @Test
    fun `le complement d'image n'est demande qu'une fois par titre`() {
        val gate = OncePerTrack()

        assertTrue(gate.first(TrackId("t1")))
        assertFalse(gate.first(TrackId("t1")))
        assertTrue(gate.first(TrackId("t2")))
    }

    @Test
    fun `le temps qui passe ne redessine pas le widget, un saut dans le titre si`() {
        assertTrue(sameForWidget(playing, playing.copy(positionMs = 15_000, emittedAtElapsedMs = 5_000)))
        assertFalse(sameForWidget(playing, playing.copy(positionMs = 90_000, emittedAtElapsedMs = 5_000)))
        assertFalse(sameForWidget(playing, playing.copy(isPaused = true)))
        assertFalse(sameForWidget(playing, playing.copy(track = TrackId("t2"))))
    }
}
