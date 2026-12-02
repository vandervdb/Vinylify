package org.vander.android.vinylify.data.history

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.vander.spotify.SpotifyError
import org.vander.spotify.model.Album
import org.vander.spotify.model.Artist
import org.vander.spotify.model.PlayContext
import org.vander.spotify.model.PlayContextType
import org.vander.spotify.model.PlayHistory
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import org.vander.spotify.testing.FakeSpotifyClient

class LastPlayTest {
    private val album = Album(id = "a1", name = "Estran", artists = listOf(Artist("r1", "Cléo Wend")))

    private fun play(
        track: String,
        atMs: Long,
        context: PlayContext? = null,
    ) = PlayHistory(Track(TrackId(track), track, album = album), atMs, context)

    private fun kinds(marks: List<LastPlay>) = marks.map { it.kind to it.id }.toSet()

    @Test
    fun `un album ecoute comme album compte pour l'album, pas comme titre seul`() {
        val marks = lastPlays(listOf(play("t1", 10, PlayContext(PlayContextType.Album, "a1"))))

        assertEquals(setOf(PlayKind.Track to "t1", PlayKind.Album to "a1"), kinds(marks))
        assertEquals("Estran", marks.single { it.kind == PlayKind.Album }.title)
    }

    @Test
    fun `un titre ecoute depuis une playlist compte comme titre, et la playlist aussi`() {
        val marks = lastPlays(listOf(play("t1", 10, PlayContext(PlayContextType.Playlist, "p1"))))

        assertEquals(setOf(PlayKind.Track to "t1", PlayKind.Single to "t1", PlayKind.Playlist to "p1"), kinds(marks))
    }

    @Test
    fun `un titre sans contexte compte comme titre seul`() {
        assertEquals(setOf(PlayKind.Track to "t1", PlayKind.Single to "t1"), kinds(lastPlays(listOf(play("t1", 10)))))
    }

    @Test
    fun `seule l'ecoute la plus recente est retenue`() {
        val marks = lastPlays(listOf(play("t1", 30), play("t1", 90), play("t1", 60)))

        assertEquals(setOf(90L), marks.map { it.lastPlayedAtMs }.toSet())
    }

    @Test
    fun `la derniere ecoute survit a la purge du detail, et n'est jamais reculee`() =
        runTest {
            val dao = FakeDao()
            val store = RoomPlayHistoryStore(dao)
            store.merge(listOf(play("t1", 50)), keepAfterMs = 0)

            store.merge(listOf(play("t2", 200)), keepAfterMs = 100)
            store.merge(listOf(play("t1", 20)), keepAfterMs = 100)

            assertEquals(listOf("t2"), store.history.first().map { it.track.id.value })
            assertEquals(50L, store.lastPlays.first().single { it.kind == PlayKind.Track && it.id == "t1" }.lastPlayedAtMs)
        }

    @Test
    fun `un detail deja trop ancien est retenu avant d'etre efface`() =
        runTest {
            val dao = FakeDao()
            dao.insertAll(listOf(play("t1", 5).toEntity()))
            val store = RoomPlayHistoryStore(dao)

            store.merge(emptyList(), keepAfterMs = 100)

            assertTrue(store.history.first().isEmpty())
            assertEquals(5L, store.lastPlays.first().first { it.id == "t1" }.lastPlayedAtMs)
        }

    @Test
    fun `le releve dit s'il est a refaire`() =
        runTest {
            val client = FakeSpotifyClient()
            val sync = HistorySync(client, RoomPlayHistoryStore(FakeDao())) { 0 }
            assertTrue(sync.sync())

            client.nextFailure = SpotifyError.Network(IllegalStateException("hors ligne"))

            assertFalse(sync.sync())
        }

    /** Les mêmes règles que les requêtes Room : doublons ignorés, date qui n'avance que vers le présent. */
    private class FakeDao : PlayHistoryDao {
        private val plays = MutableStateFlow<List<PlayHistoryEntity>>(emptyList())
        private val marks = MutableStateFlow<List<LastPlayEntity>>(emptyList())

        override fun observeAll(): Flow<List<PlayHistoryEntity>> = plays

        override suspend fun all(): List<PlayHistoryEntity> = plays.value

        override suspend fun insertAll(plays: List<PlayHistoryEntity>) {
            this.plays.value = (this.plays.value + plays).distinctBy { it.playedAtMs to it.trackId }
        }

        override suspend fun deleteOlderThan(beforeMs: Long) {
            plays.value = plays.value.filter { it.playedAtMs >= beforeMs }
        }

        override suspend fun deleteAllPlays() {
            plays.value = emptyList()
        }

        override suspend fun deleteAllLastPlays() {
            marks.value = emptyList()
        }

        override fun observeLastPlays(): Flow<List<LastPlayEntity>> = marks

        override suspend fun insertLastPlays(marks: List<LastPlayEntity>) {
            this.marks.value = (this.marks.value + marks).distinctBy { it.kind to it.id }
        }

        override suspend fun advanceLastPlay(
            kind: String,
            id: String,
            atMs: Long,
            title: String?,
            subtitle: String?,
            coverUrl: String?,
        ) {
            marks.value =
                marks.value.map {
                    if (it.kind == kind && it.id == id && it.lastPlayedAtMs < atMs) {
                        LastPlayEntity(kind, id, atMs, title, subtitle, coverUrl)
                    } else {
                        it
                    }
                }
        }
    }
}
