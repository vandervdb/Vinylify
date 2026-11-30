package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class TapeCounterTest {
    @Test
    fun `minutes et secondes sur deux chiffres`() {
        assertEquals(listOf(0, 2) to listOf(3, 3), counterDigits(153_000))
    }

    @Test
    fun `une fraction de seconde ne fait pas avancer le compteur`() {
        assertEquals(listOf(0, 0) to listOf(5, 9), counterDigits(59_999))
    }

    @Test
    fun `au-dela de 99 minutes, un rouleau de plus`() {
        assertEquals(listOf(1, 2, 5) to listOf(0, 0), counterDigits(125 * 60_000L))
    }

    @Test
    fun `une position negative reste a zero`() {
        assertEquals(listOf(0, 0) to listOf(0, 0), counterDigits(-500))
    }
}
