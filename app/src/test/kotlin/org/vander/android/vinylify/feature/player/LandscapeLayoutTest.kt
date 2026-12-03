package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class LandscapeLayoutTest {
    @Test
    fun `trois balayages ramenent au style de depart, dans un sens comme dans l'autre`() {
        val up = generateSequence(DeckStyle.Flat) { it.cycle(1) }.take(4).toList()
        val down = generateSequence(PanelStyle.Flat) { it.cycle(-1) }.take(4).toList()

        assertEquals(listOf(DeckStyle.Flat, DeckStyle.PlinthWithRail, DeckStyle.Plinth, DeckStyle.Flat), up)
        assertEquals(listOf(PanelStyle.Flat, PanelStyle.Outlined, PanelStyle.Recessed, PanelStyle.Flat), down)
    }

    @Test
    fun `les styles changent pour le format en cours seulement`() {
        val layout = LandscapeLayout(format = LandscapeFormat.ThreeColumns)

        val changed = layout.withStyles { it.copy(deck = DeckStyle.Plinth) }

        assertEquals(DeckStyle.Plinth, changed.threeColumns.deck)
        assertEquals(DeckStyle.Flat, changed.twoColumns.deck)
    }

    @Test
    fun `le mode nuit n'a pas de styles a changer`() {
        val night = LandscapeLayout(format = LandscapeFormat.Night)

        assertEquals(night, night.withStyles { it.copy(panel = PanelStyle.Outlined) })
    }

    @Test
    fun `les six ecrans nuit defilent en boucle`() {
        val screens = generateSequence(NightScreen.Deck) { it.cycle(1) }.take(7).toList()

        assertEquals(NightScreen.entries + NightScreen.Deck, screens)
    }
}
