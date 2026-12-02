package org.vander.android.vinylify.navigation

import org.junit.Assert.assertFalse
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
}
