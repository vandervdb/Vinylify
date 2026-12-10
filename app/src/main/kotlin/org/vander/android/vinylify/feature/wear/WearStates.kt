package org.vander.android.vinylify.feature.wear

import kotlinx.coroutines.withTimeoutOrNull
import org.vander.android.vinylify.feature.player.interpolatePosition
import org.vander.android.vinylify.feature.widget.WidgetState
import org.vander.android.vinylify.wearprotocol.WearState
import org.vander.android.vinylify.wearprotocol.WearStatus
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.NowPlaying
import javax.inject.Inject

private const val SAVED_TIMEOUT_MS = 2_000L

/** Traduit ce que sait le téléphone en ce que la montre affiche. */
class WearStates
    @Inject
    constructor(
        private val spotify: SpotifyClient,
    ) {
        suspend fun from(state: WidgetState): WearState =
            when (state) {
                is WidgetState.Playing -> from(state.nowPlaying)
                WidgetState.Idle -> WearState(WearStatus.Idle)
                WidgetState.Disconnected -> WearState(WearStatus.Disconnected)
            }

        private suspend fun from(playing: NowPlaying): WearState {
            // Sans réseau (application en arrière-plan), le cœur reste inconnu mais le reste part.
            val saved = playing.track?.let { withTimeoutOrNull(SAVED_TIMEOUT_MS) { spotify.isSaved(it).getOrNull() } }
            return WearState(
                status = WearStatus.Playing,
                title = playing.title,
                artist = playing.artist,
                isPaused = playing.isPaused,
                saved = saved,
                positionMs = interpolatePosition(playing),
                durationMs = playing.durationMs,
            )
        }
    }
