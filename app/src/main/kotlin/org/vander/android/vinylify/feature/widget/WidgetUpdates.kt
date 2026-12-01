package org.vander.android.vinylify.feature.widget

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.SpotifyPlayer
import javax.inject.Inject
import kotlin.math.abs

/** Écart de position au-delà duquel le compteur du widget doit être recalé. */
private const val POSITION_DRIFT_MS = 2_000L

/**
 * Rien ne change à l'écran du widget entre [previous] et [next] : même titre, même état, et une
 * position qui a simplement avancé avec le temps, ce que le compteur fait déjà seul.
 */
internal fun sameForWidget(
    previous: NowPlaying,
    next: NowPlaying,
): Boolean {
    if (previous.track != next.track || previous.isPaused != next.isPaused) return false
    if (previous.coverImageUri != next.coverImageUri) return false
    val elapsed = if (previous.isPaused) 0 else next.emittedAtElapsedMs - previous.emittedAtElapsedMs
    return abs(next.positionMs - (previous.positionMs + elapsed)) < POSITION_DRIFT_MS
}

/** Tant que l'application vit, le widget suit la lecture sans qu'on le touche. */
class WidgetUpdates
    @Inject
    constructor(
        private val player: SpotifyPlayer,
        private val renderer: WidgetRenderer,
    ) {
        fun start(scope: CoroutineScope) {
            scope.launch {
                // `null` suit une liaison rendue : le widget garde alors ce qu'il montrait.
                player.nowPlaying
                    .filterNotNull()
                    .distinctUntilChanged(::sameForWidget)
                    .collectLatest { renderer.render(WidgetState.Playing(it)) }
            }
        }
    }
