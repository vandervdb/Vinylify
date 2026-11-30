package org.vander.android.vinylify.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TonearmGeometryTest {
    // Côté de pochette 300, disque calé à droite : centre (~(249, 200)), pivot en haut à droite.
    private val pivot = Offset(391f, 82f)
    private val center = Offset(249f, 250f)
    private val armLength = 195f

    private fun dist(
        a: Offset,
        b: Offset,
    ) = (a - b).getDistance()

    @Test
    fun `la pointe est a la longueur du bras du pivot et au rayon voulu du centre`() {
        listOf(75f, 120f, 180f).forEach { radius ->
            val needle = solveNeedle(pivot, center, armLength, radius)

            assertEquals(armLength, dist(pivot, needle), 0.5f)
            assertEquals(radius, dist(center, needle), 0.5f)
        }
    }

    @Test
    fun `parmi les deux solutions, la pointe retombe a droite du centre`() {
        val needle = solveNeedle(pivot, center, armLength, 120f)

        assertTrue(needle.x > center.x)
    }

    @Test
    fun `plus la pointe est pres du centre, plus le bras pivote vers l'interieur`() {
        val outer = solveNeedle(pivot, center, armLength, 180f)
        val inner = solveNeedle(pivot, center, armLength, 90f)

        assertTrue(inner.x < outer.x)
    }

    // La platine du Lecteur, à l'échelle 1 des unités de la maquette.
    private val geometry = ArmGeometry(Size(322f, 274f))

    @Test
    fun `viser la pointe d'un avancement redonne cet avancement`() {
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { progress ->
            assertEquals(progress, geometry.progressAt(geometry.needleAt(progress)), 0.005f)
        }
    }

    @Test
    fun `seule la direction depuis le pivot compte`() {
        val farther = geometry.pivot + (geometry.needleAt(0.5f) - geometry.pivot) * 1.8f

        assertEquals(0.5f, geometry.progressAt(farther), 0.005f)
    }

    @Test
    fun `tire hors du disque, le bras revient au debut`() {
        val outside = geometry.pivot + Offset(0f, 200f)

        assertEquals(0f, geometry.progressAt(outside + Offset(80f, 0f)), 0f)
    }

    @Test
    fun `pousse au-dela de l'axe pivot-centre, le bras reste a la fin`() {
        val beyond = geometry.pivot + Offset(-200f, 20f)

        assertEquals(1f, geometry.progressAt(beyond), 0f)
    }

    @Test
    fun `le bras se saisit pres de sa pointe, pas loin de lui ni au pivot`() {
        val tip = geometry.needleAt(0.5f)

        assertTrue(geometry.grabs(tip + Offset(10f, 0f), 0.5f, 24f))
        assertFalse(geometry.grabs(tip + Offset(-120f, 0f), 0.5f, 24f))
        assertFalse(geometry.grabs(geometry.pivot, 0.5f, 24f))
    }

    @Test
    fun `au repos, la pointe est hors du disque, au bord du bloc, et le bras reste saisissable`() {
        val rest = geometry.needleAt(null)

        assertTrue(dist(geometry.center, rest) > geometry.discRadius)
        // Au ras du bord droit : la marge de la platine laisse la place à la cellule.
        assertEquals(322f, rest.x, 0.5f)
        assertTrue(geometry.grabs(rest, null, 24f))
    }

    @Test
    fun `hors de portee, la pointe reste finie`() {
        val needle = solveNeedle(pivot, center, armLength, 5_000f)

        assertTrue(needle.x.isFinite() && needle.y.isFinite())
    }
}
