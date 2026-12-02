package org.vander.android.vinylify.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.compositionLocalOf

/**
 * Portée des éléments partagés entre écrans, fournie par `AppNavHost`. `null` hors du `NavHost`
 * (prévisualisations, tests) : un écran qui l'utilise doit alors se dessiner sans animation.
 *
 * La portée d'animation de la destination, elle, vient de `LocalNavAnimatedContentScope`.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
