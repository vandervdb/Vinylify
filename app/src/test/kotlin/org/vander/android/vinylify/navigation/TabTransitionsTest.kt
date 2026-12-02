package org.vander.android.vinylify.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabTransitionsTest {
    @Test
    fun `passer d'un onglet a un autre est un changement d'onglet`() {
        assertTrue(isTabSwitch(NavItem.Home, NavItem.Search))
        assertTrue(isTabSwitch(NavItem.Crate, NavItem.Library))
    }

    @Test
    fun `rester sur le meme onglet n'en est pas un`() {
        assertFalse(isTabSwitch(NavItem.Home, NavItem.Home))
    }

    @Test
    fun `un ecran qui n'est pas un onglet n'en est pas un`() {
        assertFalse(isTabSwitch(NavItem.Library, null))
        assertFalse(isTabSwitch(null, NavItem.Home))
        assertFalse(isTabSwitch(null, null))
    }

    @Test
    fun `un album impose sa duree, meme depuis un onglet`() {
        assertEquals(ALBUM_COVER_MS, transitionMs(NavItem.Search, null, albumInvolved = true))
        assertEquals(ALBUM_COVER_MS, transitionMs(null, NavItem.Search, albumInvolved = true))
    }

    @Test
    fun `changer d'onglet dure 220 ms et un ecran empile 250 ms`() {
        assertEquals(TAB_FADE_MS, transitionMs(NavItem.Home, NavItem.Crate, albumInvolved = false))
        assertEquals(STACKED_FADE_MS, transitionMs(NavItem.Library, null, albumInvolved = false))
    }

    @Test
    fun `la cle de la pochette partagee depend du genre et de l'identifiant`() {
        assertEquals("cover:album:abc", sharedCoverKey("album", "abc"))
        assertNotEquals(sharedCoverKey("album", "abc"), sharedCoverKey("playlist", "abc"))
    }
}
