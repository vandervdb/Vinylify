package org.vander.android.vinylify.feature.crate

import androidx.navigation.toRoute
import androidx.navigation.NavBackStackEntry
import org.vander.android.vinylify.navigation.crateToPlayerExit
import org.vander.android.vinylify.navigation.LocalDestinationScope
import org.vander.android.vinylify.feature.player.PlayerRoute
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
object CrateRoute

fun NavGraphBuilder.crateNavGraph(onOpenPlayer: () -> Unit) {
    composable<CrateRoute>(
        exitTransition = { if (targetState.opensPlayerFromCrate()) crateToPlayerExit() else null },
        // Le Lecteur redescend par-dessus : le Bac est déjà en place dessous.
        popEnterTransition = { if (initialState.opensPlayerFromCrate()) EnterTransition.None else null },
    ) {
        val viewModel = hiltViewModel<CrateViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        CompositionLocalProvider(LocalDestinationScope provides this) {
            CrateScreen(
                state = state,
                onSelect = viewModel::select,
                onPlace = viewModel::place,
                onStep = viewModel::step,
                onDraw = viewModel::draw,
                onDrawn = viewModel::finishDraw,
                onListen = viewModel::listen,
                onRetry = viewModel::retry,
                openPlayer = viewModel.openPlayer,
                onOpenPlayer = onOpenPlayer,
            )
        }
    }
}

private fun NavBackStackEntry.opensPlayerFromCrate() = destination.hasRoute(PlayerRoute::class) && toRoute<PlayerRoute>().fromCrate
