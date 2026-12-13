package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LandscapeLayoutTest {
    @Test
    fun `les six ecrans nuit defilent en boucle`() {
        val screens = generateSequence(NightScreen.Deck) { it.cycle(1) }.take(7).toList()

        assertEquals(NightScreen.entries + NightScreen.Deck, screens)
    }
}
