package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class StrobeTest {
    /** Dix minutes, à 60 images par seconde. */
    private val offsets = (0..36_000).map { strobeWobble(it / 60f) }

    @Test
    fun `les reperes glissent dans les deux sens`() {
        val steps = offsets.zipWithNext { a, b -> b - a }

        assertTrue(steps.any { it > 0f } && steps.any { it < 0f })
    }

    @Test
    fun `le va-et-vient parcourt plusieurs reperes, sans depasser deux intervalles de chaque cote`() {
        val spacing = (2 * PI / 68).toFloat()

        assertTrue(offsets.max() - offsets.min() > 3 * spacing)
        assertTrue(offsets.all { abs(it) <= 2 * spacing + 0.001f })
    }
}
