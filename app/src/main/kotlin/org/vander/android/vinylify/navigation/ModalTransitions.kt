package org.vander.android.vinylify.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically

private const val MODAL_SLIDE_MS = 300

/** Une modale (Lecteur, Paroles) monte depuis le bas de l'écran. */
fun modalEnter(): EnterTransition = slideInVertically(tween(MODAL_SLIDE_MS)) { it }

/** ... et redescend par le bas, que ce soit par `⌄`, le retour système ou un swipe vers le bas. */
fun modalExit(): ExitTransition = slideOutVertically(tween(MODAL_SLIDE_MS)) { it }

/** Le Lecteur s'ouvre depuis le MiniPlayer : sa pochette vole, la page se contente d'apparaître. */
fun playerEnter(): EnterTransition = fadeIn(tween(PLAYER_COVER_MS, easing = EaseOut))

/** Du Bac : le Lecteur monte à la place du Bac, pendant que le disque et la pochette le rejoignent. */
fun crateToPlayerEnter(): EnterTransition = slideInVertically(tween(CRATE_TO_PLAYER_MS, easing = EaseInOut)) { it }

/** ... et le Bac s'abaisse hors de l'écran. */
fun crateToPlayerExit(): ExitTransition = slideOutVertically(tween(CRATE_TO_PLAYER_MS, easing = EaseInOut)) { it }

/** Le retour : toute la page, pochette comprise, redescend doucement vers le MiniPlayer. */
fun playerExit(): ExitTransition = slideOutVertically(tween(PLAYER_CLOSE_MS, easing = FastOutSlowInEasing)) { it }
