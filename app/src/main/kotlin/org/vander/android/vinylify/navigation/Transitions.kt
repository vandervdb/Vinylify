package org.vander.android.vinylify.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/** Changer d'onglet : fondu croisé court, sans glissement, les onglets étant au même niveau. */
internal const val TAB_FADE_MS = 220

/** Fondu par défaut de navigation-compose, conservé pour tout ce qui n'est pas un changement d'onglet. */
private const val DEFAULT_FADE_MS = 700

/** Vrai quand on passe d'un onglet à un autre : un écran empilé depuis un onglet n'en est pas un. */
internal fun isTabSwitch(
    from: NavItem?,
    to: NavItem?,
): Boolean = from != null && to != null && from != to

private fun NavDestination.tab(): NavItem? = NavItem.all.firstOrNull { hasRoute(it.route::class) }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.fadeMs(): Int =
    if (isTabSwitch(initialState.destination.tab(), targetState.destination.tab())) TAB_FADE_MS else DEFAULT_FADE_MS

/** Entrée par défaut du `NavHost` ; le Lecteur et les Paroles ont la leur (`ModalTransitions`). */
fun AnimatedContentTransitionScope<NavBackStackEntry>.appEnter(): EnterTransition = fadeIn(tween(fadeMs()))

fun AnimatedContentTransitionScope<NavBackStackEntry>.appExit(): ExitTransition = fadeOut(tween(fadeMs()))
