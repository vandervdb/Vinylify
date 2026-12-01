package org.vander.android.vinylify.feature.crate

import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
object CrateRoute

fun NavGraphBuilder.crateNavGraph() {
    composable<CrateRoute> {
        val viewModel = hiltViewModel<CrateViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        CrateScreen(
            state = state,
            onSelect = viewModel::select,
            onPlace = viewModel::place,
            onStep = viewModel::step,
            onDraw = viewModel::draw,
            onDrawn = viewModel::finishDraw,
            onListen = viewModel::listen,
            onRetry = viewModel::retry,
        )
    }
}
