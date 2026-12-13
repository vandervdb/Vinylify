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
    fun `les styles changent en deux colonnes`() {
        val layout = LandscapeLayout(format = LandscapeFormat.TwoColumns)

        val changed = layout.withStyles { it.copy(deck = DeckStyle.Plinth) }

        assertEquals(DeckStyle.Plinth, changed.twoColumns.deck)
    }

    @Test
    fun `trois colonnes et mode nuit n'ont pas de styles a changer`() {
        listOf(LandscapeFormat.ThreeColumns, LandscapeFormat.Night).forEach { format ->
            val layout = LandscapeLayout(format = format)

            assertEquals(layout, layout.withStyles { it.copy(panel = PanelStyle.Outlined) })
        }
    }

    @Test
    fun `les six ecrans nuit defilent en boucle`() {
        val screens = generateSequence(NightScreen.Deck) { it.cycle(1) }.take(7).toList()

        assertEquals(NightScreen.entries + NightScreen.Deck, screens)
    }
}
