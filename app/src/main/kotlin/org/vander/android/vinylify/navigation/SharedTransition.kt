package org.vander.android.vinylify.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import org.vander.android.vinylify.feature.ContentKind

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

/** Clé de la pochette que partagent le MiniPlayer et le Lecteur. */
const val PLAYER_COVER_KEY = "cover:player"

/** Pochette de la première pochette du Bac : le Lecteur la prend pour clé quand on y arrive depuis le Bac. */
const val CRATE_COVER_KEY = "cover:crate"

/** Le disque que partagent le Bac et la platine du Lecteur. */
const val PLAYER_DISC_KEY = "disc:player"

/** Clé de la pochette du Lecteur : [PLAYER_COVER_KEY] depuis le MiniPlayer, [CRATE_COVER_KEY] depuis le Bac. */
val LocalPlayerCoverKey = compositionLocalOf { PLAYER_COVER_KEY }

/** Clé de la pochette que partagent une liste et la page de [kind] ([id]) : `cover:album:4aawyAB9vmqN3uQ7FjRGTy`. */
fun sharedCoverKey(
    kind: String,
    id: String,
): String = "cover:$kind:$id"

fun sharedCoverKey(
    kind: ContentKind,
    id: String,
): String = sharedCoverKey(kind.name.lowercase(), id)

/**
 * Fait de cette pochette un élément partagé entre deux destinations : le même élément reste visible
 * du début à la fin et passe de l'une à l'autre. À placer **avant** les modificateurs de taille.
 * Avec `flyOnLeave = false`, la pochette ne vole plus quand sa destination se ferme : elle part avec la page.
 * Sans [LocalSharedTransitionScope] ni [LocalDestinationScope] (prévisualisation, test), ne change rien.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(
    key: String,
    durationMs: Int = ALBUM_COVER_MS,
    flyOnLeave: Boolean = true,
): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalDestinationScope.current ?: return this
    if (!flyOnLeave && visibility.transition.targetState == EnterExitState.PostExit) return this
    return with(shared) {
        this@sharedCover.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> tween(durationMs, easing = EaseOut) },
        )
    }
}
