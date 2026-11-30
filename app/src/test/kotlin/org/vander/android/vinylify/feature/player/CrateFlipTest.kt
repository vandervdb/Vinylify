package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrateFlipTest {
    private fun sleeve(key: String) = Sleeve(key, "https://i.scdn.co/image/$key", key, "artiste", "album")

    @Test
    fun `le seuil est a 35 pour cent de la pochette, dans les deux sens`() {
        assertFalse(commitsFlip(-340f, 1000f))
        assertTrue(commitsFlip(-350f, 1000f))
        assertTrue(commitsFlip(350f, 1000f))
        assertFalse(commitsFlip(500f, 0f))
    }

    @Test
    fun `la pochette posee est de face, la pochette sortie montre son dos et s'efface`() {
        assertEquals(FlipPose(angle = 0f, alpha = 1f, shade = 0f), flipPose(0f).copy(angle = 0f))
        assertFalse(flipPose(0.5f).showsBack)
        assertTrue(flipPose(0.8f).showsBack)
        assertEquals(0f, flipPose(1f).alpha, 0.001f)
    }

    @Test
    fun `l'historique rend la pochette precedente, et revenir en arriere depile`() {
        val history = CoverHistory()

        assertNull(history.onTrack(sleeve("a")))
        assertEquals(sleeve("a"), history.onTrack(sleeve("b")))
        assertEquals(sleeve("b"), history.onTrack(sleeve("c")))
        assertEquals(sleeve("a"), history.onTrack(sleeve("b")))
        assertNull(history.onTrack(sleeve("a")))
    }
}
