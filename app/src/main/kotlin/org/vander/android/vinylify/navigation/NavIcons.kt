package org.vander.android.vinylify.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Icônes de la dock, à thème platine. Dessinées au trait (grille de 24) : la teinte vient de `Icon`,
 * et aucune n'a de variante « pleine », puisque l'onglet sélectionné n'affiche plus son icône.
 */
internal object NavIcons {
    /** Platine : un disque (sillon + axe) et le bras posé dessus. */
    val Turntable: ImageVector =
        strokeIcon("Turntable") {
            circle(10f, 14f, 7f)
            circle(10f, 14f, 1.4f)
            moveTo(20.5f, 3f)
            lineTo(15f, 10f)
        }

    /** Une loupe dont la lentille est un disque. */
    val RecordSearch: ImageVector =
        strokeIcon("RecordSearch") {
            circle(10f, 10f, 6.5f)
            circle(10f, 10f, 1.6f)
            moveTo(15f, 15f)
            lineTo(21f, 21f)
        }

    /** Pochettes empilées, la première laissant voir son disque. */
    val RecordSleeves: ImageVector =
        strokeIcon("RecordSleeves") {
            moveTo(6f, 4f)
            lineTo(18f, 4f)
            moveTo(4.5f, 7.5f)
            lineTo(19.5f, 7.5f)
            moveTo(3f, 11f)
            lineTo(21f, 11f)
            lineTo(21f, 21f)
            lineTo(3f, 21f)
            close()
            circle(12f, 16f, 3.2f)
        }

    /**
     * Trois disques décalés : deux arcs de plus en plus nets, puis le disque de devant, son
     * étiquette et son axe. L'arrière est estompé par l'opacité, que la teinte de `Icon` conserve.
     */
    val RecordCrate: ImageVector =
        ImageVector
            .Builder(name = "RecordCrate", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .arc(0.45f) {
                moveTo(8.91f, 4.91f)
                arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 19.09f, y1 = 15.09f)
            }.arc(0.7f) {
                moveTo(5.91f, 7.91f)
                arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = 16.09f, y1 = 18.09f)
            }.arc(1f) { circle(9.5f, 14.5f, 7.5f) }
            // Étiquette pleine, percée de l'axe.
            .path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                circle(9.5f, 14.5f, 2.6f)
                circle(9.5f, 14.5f, 0.8f)
            }.build()
}

private fun ImageVector.Builder.arc(
    alpha: Float,
    block: PathBuilder.() -> Unit,
) = path(
    stroke = SolidColor(Color.Black),
    strokeAlpha = alpha,
    strokeLineWidth = 1.6f,
    strokeLineCap = StrokeCap.Round,
    pathBuilder = block,
)

private fun strokeIcon(
    name: String,
    block: PathBuilder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        ).build()

private fun PathBuilder.circle(
    cx: Float,
    cy: Float,
    r: Float,
) {
    moveTo(cx - r, cy)
    arcToRelative(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = 2 * r, dy1 = 0f)
    arcToRelative(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -2 * r, dy1 = 0f)
    close()
}
