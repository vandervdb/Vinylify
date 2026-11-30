package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class RiffleTest {
    private fun sleeves(count: Int) = (1..count).map { Sleeve("t$it", null, "t$it", "", "") }

    @Test
    fun `un trajet court montre toutes ses pochettes`() {
        assertEquals(sleeves(3), riffleCovers(sleeves(3)))
    }

    @Test
    fun `un long trajet en montre cinq, reparties, et finit sur le titre choisi`() {
        assertEquals(listOf("t2", "t4", "t7", "t9", "t12"), riffleCovers(sleeves(12)).map { it.trackKey })
    }

    @Test
    fun `la duree totale est fixe et la derniere rotation est la plus longue`() {
        (1..5).forEach { count ->
            val durations = riffleDurations(count)
            assertEquals(count, durations.size)
            assertEquals(RIFFLE_MS, durations.sum())
            assertEquals(durations.max(), durations.last())
        }
    }
}
