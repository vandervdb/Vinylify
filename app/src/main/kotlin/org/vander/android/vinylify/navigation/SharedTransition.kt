package org.vander.android.vinylify.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Portée des éléments partagés entre écrans, fournie par `AppNavHost`. `null` hors du `NavHost`
 * (prévisualisations, tests) : un écran qui l'utilise doit alors se dessiner sans animation.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Portée d'animation de la destination courante. `LocalNavAnimatedContentScope` n'est pas public
 * dans navigation 2.8 : chaque destination qui partage un élément fournit le `this` de son lambda
 * `composable`, avec `CompositionLocalProvider(LocalDestinationScope provides this)`.
 */
val LocalDestinationScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Clé de la pochette que partagent une liste et la page de [kind] ([id]) : `cover:album:4aawyAB9vmqN3uQ7FjRGTy`. */
fun sharedCoverKey(
    kind: String,
    id: String,
): String = "cover:$kind:$id"

/**
 * Fait de cette pochette un élément partagé entre deux destinations : le même élément reste visible
 * du début à la fin et passe de l'une à l'autre. À placer **avant** les modificateurs de taille.
 * Sans [LocalSharedTransitionScope] ni [LocalDestinationScope] (prévisualisation, test), ne change rien.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalDestinationScope.current ?: return this
    return with(shared) {
        this@sharedCover.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> tween(ALBUM_COVER_MS, easing = EaseOut) },
        )
    }
}
