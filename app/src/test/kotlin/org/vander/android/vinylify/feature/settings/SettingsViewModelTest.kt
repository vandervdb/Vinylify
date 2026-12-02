package org.vander.android.vinylify.feature.settings

import co.touchlab.kermit.ExperimentalKermitApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.data.crate.CrateSource
import org.vander.android.vinylify.data.crate.RecordKind
import org.vander.android.vinylify.testing.InMemoryCrateStore
import org.vander.android.vinylify.testing.InMemoryPlayHistoryStore
import org.vander.android.vinylify.testing.MainDispatcherRule
import org.vander.android.vinylify.testing.testLogger
import org.vander.spotify.android.testing.FakeSpotifyPlayer
import org.vander.spotify.android.testing.PlayerCommand
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.AlbumCollection
import org.vander.spotify.model.ArtistCollection
import org.vander.spotify.model.User
import org.vander.spotify.model.UserId
import org.vander.spotify.testing.FakeSpotifyClient
import org.vander.spotify.testing.SpotifyCall

class SettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val client = FakeSpotifyClient().apply { user = User(UserId("u1"), displayName = "Théo") }
    private val player = FakeSpotifyPlayer()
    private val crate = InMemoryCrateStore()
    private val history = InMemoryPlayHistoryStore()

    @Test
    fun `le nom n'est charge qu'une fois la session autorisee`() {
        val subject = SettingsViewModel(client, player, crate, history, testLogger())
        assertNull(subject.state.value.userName)

        client.emitSession(SessionState.Authorized)

        assertEquals("Théo", subject.state.value.userName)
    }

    @Test
    fun `sans nom affiche, l'identifiant sert de repli`() {
        client.user = User(UserId("raoul"), displayName = null)
        val subject = SettingsViewModel(client, player, crate, history, testLogger())

        client.emitSession(SessionState.Authorized)

        assertEquals("raoul", subject.state.value.userName)
    }

    @OptIn(ExperimentalKermitApi::class)
    @Test
    fun `le profil et ses compteurs se remplissent une fois la session autorisee`() {
        client.user = User(UserId("u1"), displayName = "Théo", product = "premium")
        client.savedTracksCount = 1284
        client.emitSavedAlbums(AlbumCollection(total = 243))
        client.emitFollowedArtists(ArtistCollection(total = 61))
        val subject = SettingsViewModel(client, player, crate, history, testLogger())
        assertTrue(client.calls.isEmpty())

        client.emitSession(SessionState.Authorized)

        val state = subject.state.value
        assertEquals(true, state.isPremium)
        assertEquals(243, state.albumCount)
        assertEquals(1284, state.likedCount)
        assertEquals(61, state.followingCount)
        assertTrue(client.calls.containsAll(listOf(SpotifyCall.RefreshSavedAlbums, SpotifyCall.RefreshFollowedArtists)))
    }

    @Test
    fun `signOut deconnecte le client`() {
        client.emitSession(SessionState.Authorized)
        val subject = SettingsViewModel(client, player, crate, history, testLogger())

        subject.signOut()

        assertEquals(SessionState.SignedOut, client.session.value)
        assertEquals(SpotifyCall.SignOut, client.calls.last())
    }

    @Test
    fun `signOut oublie les collections du compte`() =
        runBlocking {
            crate.replace(CrateSource.Playlists, listOf(CrateRecord(RecordKind.Playlist, "p1", "Matin")), atMs = 1)
            client.emitSession(SessionState.Authorized)
            val subject = SettingsViewModel(client, player, crate, history, testLogger())

            subject.signOut()

            assertNull(crate.loadedAt(CrateSource.Playlists).first())
        }

    @Test
    fun `signOut oublie aussi l'historique d'ecoute du compte`() =
        runBlocking {
            client.emitSession(SessionState.Authorized)
            val subject = SettingsViewModel(client, player, crate, history, testLogger())

            subject.signOut()

            assertTrue(history.cleared)
        }

    @Test
    fun `signOut met la lecture en pause`() {
        runBlocking { player.connect() }
        client.emitSession(SessionState.Authorized)
        val subject = SettingsViewModel(client, player, crate, history, testLogger())

        subject.signOut()

        assertTrue(PlayerCommand.Pause in player.commands)
        assertEquals(SessionState.SignedOut, client.session.value)
    }

    @Test
    fun `signOut deconnecte meme quand la liaison est fermee`() {
        // Sans liaison, la pause échoue : elle ne doit pas empêcher la déconnexion.
        client.emitSession(SessionState.Authorized)
        val subject = SettingsViewModel(client, player, crate, history, testLogger())

        subject.signOut()

        assertTrue(player.commands.isEmpty())
        assertEquals(SessionState.SignedOut, client.session.value)
    }
}
