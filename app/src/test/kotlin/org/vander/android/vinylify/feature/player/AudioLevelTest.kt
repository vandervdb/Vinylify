package org.vander.android.vinylify.feature.player

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AudioLevelTest {
    @Test
    fun `les niveaux entendus balaient tout le cadran, quel que soit le volume`() {
        listOf(-3_500, -1_500).forEach { base ->
            val normalizer = LevelNormalizer()
            // Comme sur le téléphone : une dizaine de décibels d'écart entre creux et crêtes.
            val levels = List(200) { normalizer.normalize(base + if (it % 10 < 5) -500 else 500, 33) }.drop(100)

            assertTrue(levels.min() < 0.25f)
            assertTrue(levels.max() > 0.75f)
        }
    }

    @Test
    fun `un son constant reste vers le milieu, sans coller a droite`() {
        val normalizer = LevelNormalizer()
        val level = List(100) { normalizer.normalize(-2_000, 33) }.last()

        assertEquals(0.5f, level, 0.01f)
    }

    @Test
    fun `le niveau reste sur le cadran`() {
        val normalizer = LevelNormalizer()
        listOf(-9_600, 0, -9_600, -2_000).forEach { assertTrue(normalizer.normalize(it, 50) in 0f..1f) }
    }

    @Test
    fun `les deux aiguilles s'ecartent l'une de l'autre, sans sortir de l'amplitude`() {
        val left = ChannelJitter(Random(1))
        val right = ChannelJitter(Random(2))
        val pairs = List(300) { left.next() to right.next() }

        assertTrue(pairs.count { (a, b) -> kotlin.math.abs(a - b) > 0.05f } > 100)
        val bounds = (1f - ChannelJitter.AMPLITUDE)..(1f + ChannelJitter.AMPLITUDE)
        assertTrue(pairs.all { (a, b) -> a in bounds && b in bounds })
    }

    @Test
    fun `les releves sortent avec le retard demande`() {
        val line = DelayLine()
        val out = (0L..9L).map { line.push(it * 50, it / 10f, delayMs = 100) }

        assertEquals(listOf(0f, 0f, 0f, 0.1f), out.take(4))
        assertEquals(0.7f, out.last()!!, 0f)
    }

    @Test
    fun `sans retard un releve sort aussitot`() {
        assertEquals(0.4f, DelayLine().push(0, 0.4f, delayMs = 0)!!, 0f)
    }

    @Test
    fun `seule une sortie Bluetooth retarde les aiguilles`() {
        assertEquals(0L, outputDelayMs(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)))
        assertTrue(outputDelayMs(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)) > 0L)
    }

    @Test
    fun `un silence ramene les aiguilles a zero malgre l'aleatoire`() {
        assertEquals(0f, meteredTarget(0f, 1.18f), 0f)
    }

    @Test
    fun `un silence qui dure rend la main aux aiguilles simulees`() {
        // Les images de Compose sont datées sur l'horloge monotone : après une nuit de veille, elle
        // a des heures de retard sur elapsedRealtime. Seules comptent les heures reçues en relevé.
        val clock = SignalClock()
        val start = 5_000_000L

        clock.tick(start)
        assertFalse(clock.signalLost(start + 2_000))
        clock.tick(start + 3_100)
        assertTrue(clock.signalLost(start + 3_100))
    }

    @Test
    fun `un son entendu repousse le repli`() {
        val clock = SignalClock()
        clock.tick(0)
        clock.heard(2_000)

        assertFalse(clock.signalLost(4_000))
        assertTrue(clock.signalLost(5_100))
    }

    @Test
    fun `le premier releve ne compte aucun temps ecoule, et le temps ne recule jamais`() {
        val clock = SignalClock()

        assertEquals(0L, clock.tick(123_456_789))
        assertEquals(33L, clock.tick(123_456_822))
        assertEquals(0L, clock.tick(123_456_800))
    }
}
