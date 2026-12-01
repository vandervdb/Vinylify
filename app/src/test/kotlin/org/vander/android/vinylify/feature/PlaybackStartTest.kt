package org.vander.android.vinylify.feature

import org.junit.Assert.assertEquals
import org.junit.Test
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.RepeatMode
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import kotlin.random.Random

class PlaybackStartTest {
    private val tracks = listOf("t1", "t2", "t3", "t4").map { Track(TrackId(it), it) }

    private fun playing(
        track: String,
        shuffle: Boolean,
    ) = NowPlaying(TrackId(track), track, "", "", null, 1_000, 0, false, shuffle, RepeatMode.Off, 0)

    @Test
    fun `sans alea la lecture commence au premier titre`() {
        assertEquals(0, startIndex(tracks, playing("t3", shuffle = false)))
    }

    @Test
    fun `sans etat du lecteur la lecture commence au premier titre`() {
        assertEquals(0, startIndex(tracks, nowPlaying = null))
    }

    @Test
    fun `avec alea tout titre peut sortir sauf celui en cours`() {
        val random = Random(1)

        val drawn = List(200) { startIndex(tracks, playing("t3", shuffle = true), random) }.toSet()

        assertEquals(setOf(0, 1, 3), drawn)
    }

    @Test
    fun `avec alea le tirage couvre aussi les titres pas encore charges`() {
        val random = Random(1)

        val drawn = List(300) { startIndex(tracks.take(2), playing("t1", shuffle = true), random, total = 5) }.toSet()

        assertEquals(setOf(1, 2, 3, 4), drawn)
    }

    @Test
    fun `avec alea un titre unique ou une liste vide donnent la premiere place`() {
        assertEquals(0, startIndex(tracks.take(1), playing("t1", shuffle = true)))
        assertEquals(0, startIndex(emptyList(), playing("t1", shuffle = true)))
    }
}
