package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VuNeedleTest {
    @Test
    fun `sans contact avec le disque, le niveau est nul`() {
        assertEquals(0f, vuTarget(12_345, channel = 0, sounding = false), 0f)
    }

    @Test
    fun `le niveau simule reste sur le cadran`() {
        (0L..5_000L step 7).forEach { time ->
            assertTrue(vuTarget(time, channel = 1, sounding = true) in 0f..1f)
        }
    }

    @Test
    fun `l'aiguille rejoint sa cible puis retombe au repos`() {
        val needle = VuNeedle()
        repeat(200) { needle.step(0.6f) }
        assertEquals(0.6f, needle.value, 0.01f)

        repeat(200) { needle.step(0f) }

        assertTrue(needle.isAtRest(0f))
    }
}
