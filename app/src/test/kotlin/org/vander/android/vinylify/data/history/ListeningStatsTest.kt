package org.vander.android.vinylify.data.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.vander.spotify.model.Artist
import org.vander.spotify.model.PlayHistory
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId

class ListeningStatsTest {
    private fun play(
        id: String,
        atMs: Long,
        durationMs: Long = 180_000,
        vararg artists: String,
    ) = PlayHistory(
        track =
            Track(
                id = TrackId(id),
                name = "Titre $id",
                artists = artists.map { Artist(id = it, name = it) },
                album = null,
                durationMs = durationMs,
            ),
        playedAtMs = atMs,
        context = null,
    )

    @Test
    fun `sans ecoute, les statistiques sont vides`() {
        val stats = listeningStats(emptyList(), sinceMs = 0)

        assertEquals(0, stats.playCount)
        assertEquals(0L, stats.listeningMs)
        assertNull(stats.topArtist)
        assertNull(stats.topTrack)
    }

    @Test
    fun `seules les ecoutes de la fenetre comptent, la borne comprise`() {
        val plays = listOf(play("a", 1_000, 100_000), play("b", 500, 200_000), play("c", 100, 400_000))

        val stats = listeningStats(plays, sinceMs = 500)

        assertEquals(2, stats.playCount)
        assertEquals(300_000L, stats.listeningMs)
    }

    @Test
    fun `l'artiste et le titre les plus ecoutes sont ceux qui reviennent le plus`() {
        val plays =
            listOf(
                play("a", 5_000, artists = arrayOf("Daft Punk")),
                play("b", 4_000, artists = arrayOf("Air")),
                play("b", 3_000, artists = arrayOf("Air")),
                play("c", 2_000, artists = arrayOf("Daft Punk", "Air")),
            )

        val stats = listeningStats(plays, sinceMs = 0)

        assertEquals("Air", stats.topArtist)
        assertEquals("Titre b", stats.topTrack)
    }

    @Test
    fun `a egalite, l'ecoute la plus recente l'emporte`() {
        val plays = listOf(play("recent", 2_000, artists = arrayOf("B")), play("ancien", 1_000, artists = arrayOf("A")))

        val stats = listeningStats(plays, sinceMs = 0)

        assertEquals("B", stats.topArtist)
        assertEquals("Titre recent", stats.topTrack)
    }
}
