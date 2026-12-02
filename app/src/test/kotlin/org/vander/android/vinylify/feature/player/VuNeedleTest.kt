package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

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
    fun `l'aiguille a la balistique d'un VU-metre`() {
        val needle = VuNeedle()
        val stepMs = 1000f / 60f
        var peak = 0f
        var reached99Ms: Float? = null
        repeat(120) { i ->
            needle.step(1f)
            peak = max(peak, needle.value)
            if (reached99Ms == null && needle.value >= 0.99f) reached99Ms = (i + 1) * stepMs
        }

        assertTrue("dépassement $peak", peak < 1.03f)
        assertEquals(300f, reached99Ms ?: Float.NaN, 20f)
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
