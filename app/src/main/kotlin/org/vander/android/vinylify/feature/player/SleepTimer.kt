package org.vander.android.vinylify.feature.player

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.vander.android.vinylify.util.logFailure
import org.vander.spotify.android.SpotifyPlayer
import javax.inject.Inject
import javax.inject.Singleton

/** Minuterie réglée : [minutes] choisies, arrêt prévu à [endsAtMs] (horloge murale), ou rien. */
data class SleepTimerState(
    val minutes: Int = 0,
    val endsAtMs: Long? = null,
)

/**
 * Minuterie de veille de l'écran nuit : à l'échéance, la lecture se met en pause.
 *
 * Elle vit hors de l'écran, dans sa propre portée : quitter le Lecteur ne l'arrête pas. Elle
 * s'arrête si Android tue le processus, ce qui n'arrive pas tant que l'écran nuit reste allumé.
 */
@Singleton
class SleepTimer
    @Inject
    constructor(
        private val player: SpotifyPlayer,
        logger: Logger,
    ) {
        private val log = logger.withTag("SleepTimer")
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private var job: Job? = null

        private val _state = MutableStateFlow(SleepTimerState())
        val state: StateFlow<SleepTimerState> = _state.asStateFlow()

        private val _finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** Émis quand la minuterie arrive à zéro et met la lecture en pause. */
        val finished: SharedFlow<Unit> = _finished.asSharedFlow()

        /** Relance la minuterie pour [minutes] à partir de maintenant ; 0 l'arrête. */
        fun set(minutes: Int) {
            job?.cancel()
            if (minutes <= 0) {
                _state.value = SleepTimerState()
                return
            }
            val durationMs = minutes * MINUTE_MS
            _state.value = SleepTimerState(minutes, System.currentTimeMillis() + durationMs)
            job =
                scope.launch {
                    delay(durationMs)
                    player.pause().logFailure(log) { "Sleep timer pause failed" }
                    _state.value = SleepTimerState()
                    _finished.tryEmit(Unit)
                }
        }

        companion object {
            const val MAX_MINUTES = 60
            const val STEP_MINUTES = 5
            private const val MINUTE_MS = 60_000L
        }
    }
