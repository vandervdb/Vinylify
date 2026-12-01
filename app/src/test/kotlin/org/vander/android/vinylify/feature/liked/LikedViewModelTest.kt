package org.vander.android.vinylify.feature.liked

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.vander.android.vinylify.testing.MainDispatcherRule
import org.vander.spotify.SpotifyError
import org.vander.spotify.android.testing.FakeSpotifyPlayer
import org.vander.spotify.android.testing.PlayerCommand
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient
import org.vander.spotify.testing.SpotifyCall

class LikedViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val liked = List(60) { Track(TrackId("t$it"), "Titre $it") }
    private val client = FakeSpotifyClient().apply { likedTracks = liked }
    private val player = FakeSpotifyPlayer()

    private fun viewModel() = LikedViewModel(client, player)

    @Test
    fun `la premiere page est chargee au demarrage, la suite a la demande`() {
        val subject = viewModel()
        assertEquals(liked.take(50), subject.state.value.tracks)
        assertEquals(60, subject.state.value.total)

        subject.loadMore()

        assertEquals(liked, subject.state.value.tracks)
        assertNull(subject.state.value.nextOffset)
        subject.loadMore()
        assertEquals(listOf<SpotifyCall>(SpotifyCall.GetSavedTracks(50, 0), SpotifyCall.GetSavedTracks(50, 50)), client.calls)
    }

    @Test
    fun `un echec garde les titres charges et loadMore reessaie`() {
        val subject = viewModel()
        client.nextFailure = SpotifyError.Network(IllegalStateException("hors ligne"))

        subject.loadMore()

        assertTrue(subject.state.value.failed)
        assertEquals(50, subject.state.value.tracks.size)
        subject.loadMore()
        assertEquals(60, subject.state.value.tracks.size)
    }

    @Test
    fun `Ecouter lance la collection, un titre lance ce titre`() {
        val subject = viewModel()
        runBlocking { player.connect() }

        subject.playAll()
        subject.playTrack(liked[3])

        assertEquals(listOf(PlayerCommand.PlayLikedTracks(0), PlayerCommand.Play(TrackId("t3"))), player.commands)
    }
}
