package org.vander.android.vinylify.feature.home

import org.vander.android.vinylify.feature.ContentKind
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.compose.composable
import org.vander.android.vinylify.navigation.LocalDestinationScope
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

fun NavGraphBuilder.homeNavGraph(
    onOpen: (ContentKind, String, cover: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    composable<HomeRoute> {
        CompositionLocalProvider(LocalDestinationScope provides this) {
            HomeScreen(onOpen = onOpen, onOpenSettings = onOpenSettings, onOpenSearch = onOpenSearch)
        }
    }
}

@Composable
fun HomeScreen(
    onOpen: (ContentKind, String, cover: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        modifier = Modifier.fillMaxSize(),
        onSettingsClick = onOpenSettings,
        onSearchClick = onOpenSearch,
        onResumeListen = viewModel::onResumeListen,
        onRetry = viewModel::onRetry,
        onEntryClick = { entry -> onOpen(entry.kind, entry.targetId, entry.coverUrl) },
        onTrackClick = viewModel::onTrackClick,
    )
}
