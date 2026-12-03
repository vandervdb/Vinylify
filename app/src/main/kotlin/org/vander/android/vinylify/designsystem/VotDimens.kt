package org.vander.android.vinylify.designsystem

import androidx.compose.ui.unit.dp

/**
 * Toutes les mesures des maquettes, côté Compose — pas de dimensionResource(),
 * pas de .dp magique dans les écrans, et une seule source de mesures.
 */
object VotDimens {
    // Échelle d'espacement
    val space2 = 2.dp
    val space4 = 4.dp
    val space6 = 6.dp
    val space7 = 7.dp // écart titre/pochette des vignettes de collection, écran 02
    val space8 = 8.dp
    val space10 = 10.dp
    val space12 = 12.dp
    val space14 = 14.dp
    val space20 = 20.dp
    val space26 = 26.dp
    val space30 = 30.dp
    val space32 = 32.dp
    val space44 = 44.dp

    // Marges d'écran
    val screenPadding = 26.dp // écrans de contenu plein : connexion, paroles, profil
    val screenBottom = 44.dp // bas d'écran, au-dessus des barres système
    val listPaddingStart = 20.dp
    val listPaddingEnd = 30.dp // plus large : le vinyle déborde de la pochette

    // Grille de collection
    val gridGutterH = 26.dp // minimum pour que le disque ne touche pas la vignette voisine
    val gridGutterV = 14.dp
    const val DISC_OVERHANG_RATIO = 0.18f

    /**
     * Platine du Lecteur, en unités de la maquette : un bloc [WIDTH] x [HEIGHT] mis à l'échelle de
     * l'écran. La pochette est calée à gauche, le disque dépasse à droite et le pivot du bras
     * prend place au-dessus de lui.
     */
    object Deck {
        const val WIDTH = 322f
        const val HEIGHT = 274f
        const val DISC = 232f
        const val DISC_RIGHT = 312f
        const val DISC_BOTTOM = 264f
        const val COVER = 196f
        const val COVER_BOTTOM = 246f

        /** Hauteur dont le contrepoids du bras dépasse au-dessus du bloc, au repos. */
        const val ARM_OVERHANG = 34f

        /** Jante du plateau autour du vinyle ; [DISC] est le diamètre du plateau. */
        const val PLATTER_RIM = 9f
        const val VINYL = DISC - 2 * PLATTER_RIM

        /** Part du vinyle qui dépasse à droite de la pochette, en diamètres. */
        const val DISC_OVERHANG_RATIO = (DISC_RIGHT - PLATTER_RIM - COVER) / VINYL

        /**
         * Sous-pochette : son décalage depuis la gauche, rentrée puis sortie, et sa marge haute et basse
         * une fois rentrée. Sortie, elle grandit jusqu'à [SLEEVE_WIDTH] x [SLEEVE_HEIGHT] pour que la liste respire.
         */
        const val SLEEVE_IN = 18f
        const val SLEEVE_OUT = 82f
        const val SLEEVE_INSET = 4f
        const val SLEEVE_WIDTH = 222f
        const val SLEEVE_HEIGHT = 214f
        const val SLEEVE_TOP = 41f

        /** Écart de la pochette vers la gauche quand la sous-pochette sort. */
        const val COVER_ASIDE = 124f

        /** Zone touchée pour sortir la sous-pochette : le bord droit de la pochette et ce qui dépasse. */
        const val SLEEVE_TOUCH_FROM = 170f
        const val SLEEVE_TOUCH_TO = 222f
    }

    /** Marge latérale de la platine : elle va plus près des bords que le reste de l'écran. */
    val deckMargin = 11.dp

    // Composants
    val markSize = 68.dp // diamètre du cercle de la marque, écrans 01 / 02
    val markSizeSmall = 30.dp
    val heroHeight = 335.dp
    val dockHeight = 654.dp
    val dockMargin = 14.dp
    val dockIcon = 13.dp // maquette : pastilles 13x13 dans la dock
    val dockElevation = 12.dp // maquette : 0 12px 40px rgba(0,0,0,0.5)
    val miniDisc = 44.dp

    // Maquette : 40 dp sur les écrans 02 · 03 · 04 · 05 · 08 · 10. Agrandi à 48 dp dans
    // l'app : c'est la hauteur des IconButton des contrôles, qui fixent déjà celle de la
    // carte — le disque gagne donc en présence sans la faire grandir d'un pixel.
    val miniPlayerDisc = 48.dp
    val touchMin = 48.dp
    val buttonPadding = 16.dp

    // Rayons
    val radiusSleeve = 2.dp
    val radiusChip = 8.dp
    val radiusCard = 12.dp
    val radiusSheet = 18.dp

    // Ombres — maquette : 0 10px 34px rgba(124,92,255,0.4)
    val buttonElevation = 10.dp
    val sheetElevation = 18.dp

    // Snackbar haute — ancrée sous la status bar, jamais en bas de l'écran
    val snackMarginTop = 12.dp
    val snackMarginH = 14.dp
    val snackRadius = 18.dp
    val snackActionRadius = 10.dp
    val snackGlyph = 28.dp
    val snackTimer = 2.dp
    val snackElevation = 20.dp
}
