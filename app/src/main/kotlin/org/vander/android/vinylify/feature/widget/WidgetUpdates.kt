package org.vander.android.vinylify.feature.widget

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.launch
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.PlayerConnection
import org.vander.spotify.android.SpotifyPlayer
import javax.inject.Inject
import kotlin.math.abs

/** Écart de position au-delà duquel le compteur du widget doit être recalé. */
private const val POSITION_DRIFT_MS = 2_000L

/** Dernier titre connu ; [live] tant que la liaison apporte la suite. */
data class WidgetSnapshot(
    val nowPlaying: NowPlaying,
    val live: Boolean,
)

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

/**
 * Ce que le widget doit montrer au fil de la liaison. Rendue ou coupée, elle ne dit plus rien :
 * le dernier titre est gardé, marqué comme n'étant plus suivi.
 */
internal fun widgetSnapshots(player: SpotifyPlayer): Flow<WidgetSnapshot> =
    combine(player.nowPlaying, player.connection) { playing, connection -> playing to (connection == PlayerConnection.Connected) }
        .scan(null as WidgetSnapshot?) { previous, (playing, connected) ->
            val known = playing ?: previous?.nowPlaying
            known?.let { WidgetSnapshot(it, live = connected && playing != null) }
        }.filterNotNull()
        .distinctUntilChanged { a, b -> a.live == b.live && sameForWidget(a.nowPlaying, b.nowPlaying) }

/** Tant que l'application vit, le widget suit la lecture sans qu'on le touche. */
class WidgetUpdates
    @Inject
    constructor(
        private val player: SpotifyPlayer,
        private val renderer: WidgetRenderer,
        private val jobs: WidgetJobs,
    ) {
        fun start(scope: CoroutineScope) {
            scope.launch {
                widgetSnapshots(player).collectLatest {
                    val state = WidgetState.Playing(it.nowPlaying)
                    if (!renderer.renderSafely(state, live = it.live)) jobs.complete(state)
                }
            }
        }
    }
