package org.vander.android.vinylify.wearprotocol

import org.junit.Assert.assertEquals
import org.junit.Test

class WearLyricsTest {
    private val lyrics =
        WearLyrics(WearLyricsStatus.Synced, "Marée basse", listOf(WearLine(1_000, "une"), WearLine(3_000, "deux")))

    @Test
    fun `des paroles survivent a l'aller-retour`() {
        assertEquals(lyrics, WearLyrics.decode(lyrics.encode()))
    }

    @Test
    fun `la ligne chantee est la derniere atteinte`() {
        assertEquals(-1, lyrics.lineIndexAt(0))
        assertEquals(0, lyrics.lineIndexAt(1_000))
        assertEquals(0, lyrics.lineIndexAt(2_999))
        assertEquals(1, lyrics.lineIndexAt(60_000))
    }
}
