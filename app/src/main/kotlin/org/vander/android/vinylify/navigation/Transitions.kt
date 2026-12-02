package org.vander.android.vinylify.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import org.vander.android.vinylify.feature.album.AlbumRoute
import org.vander.android.vinylify.feature.player.PlayerRoute

/** Changer d'onglet : fondu croisé court, sans glissement, les onglets étant au même niveau. */
internal const val TAB_FADE_MS = 220

/** Ouvrir un album : la pochette grandit sur place, pendant que le reste s'estompe. */
internal const val ALBUM_COVER_MS = 380

/** Ouvrir le Lecteur : la pochette du MiniPlayer grandit jusqu'à la platine. */
internal const val PLAYER_COVER_MS = 450

/** Écouter depuis le Bac : le disque rejoint la platine, le Bac descend et le Lecteur monte. */
internal const val CRATE_TO_PLAYER_MS = 800

/** Fermer le Lecteur : la page redescend vers le MiniPlayer, plus lentement que l'ouverture. */
internal const val PLAYER_CLOSE_MS = 800

/** Fondu des écrans empilés (Réglages, Artiste, Playlist, Titres likés) : proche de celui des onglets. */
internal const val STACKED_FADE_MS = 250

/** Ce que la page quittée glisse vers le bas pendant que la pochette grandit, en fraction de sa hauteur. */
private const val SETTLE_FRACTION = 16

/** Vrai quand on passe d'un onglet à un autre : un écran empilé depuis un onglet n'en est pas un. */
internal fun isTabSwitch(
    from: NavItem?,
    to: NavItem?,
): Boolean = from != null && to != null && from != to

/** Durée de la transition : celle d'un album dès qu'il est d'un côté, sinon celle des onglets, sinon la défaut. */
internal fun transitionMs(
    from: NavItem?,
    to: NavItem?,
    albumInvolved: Boolean,
    playerInvolved: Boolean = false,
): Int =
    when {
        albumInvolved -> ALBUM_COVER_MS
        playerInvolved -> PLAYER_COVER_MS
        isTabSwitch(from, to) -> TAB_FADE_MS
        else -> STACKED_FADE_MS
    }

private fun NavDestination.tab(): NavItem? = NavItem.all.firstOrNull { hasRoute(it.route::class) }

private fun NavDestination.isAlbum(): Boolean = hasRoute(AlbumRoute::class)

private fun NavDestination.isPlayer(): Boolean = hasRoute(PlayerRoute::class)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.ms(): Int =
    if (initialState.destination.isPlayer()) PLAYER_CLOSE_MS else transitionMs(
        from = initialState.destination.tab(),
        to = targetState.destination.tab(),
        albumInvolved = initialState.destination.isAlbum() || targetState.destination.isAlbum(),
        playerInvolved = initialState.destination.isPlayer() || targetState.destination.isPlayer(),
    )

private fun AnimatedContentTransitionScope<NavBackStackEntry>.easing() =
    if (initialState.destination.run { isAlbum() || isPlayer() } || targetState.destination.run { isAlbum() || isPlayer() }) EaseOut else FastOutSlowInEasing

/** Entrée par défaut du `NavHost` ; le Lecteur et les Paroles ont la leur (`ModalTransitions`). */
fun AnimatedContentTransitionScope<NavBackStackEntry>.appEnter(): EnterTransition = fadeIn(tween(ms(), easing = easing()))

/** Sortie par défaut ; la page qui cède la place à un album s'estompe en glissant un peu vers le bas. */
fun AnimatedContentTransitionScope<NavBackStackEntry>.appExit(): ExitTransition {
    val fade = fadeOut(tween(ms(), easing = easing()))
    if (!targetState.destination.isAlbum()) return fade
    return fade + slideOutVertically(tween(ALBUM_COVER_MS, easing = EaseOut)) { it / SETTLE_FRACTION }
}
