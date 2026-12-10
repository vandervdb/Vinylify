package org.vander.android.vinylify.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.compose.material.MaterialTheme
import kotlinx.coroutines.delay
import org.vander.android.vinylify.wearprotocol.WearCommand
import org.vander.android.vinylify.wearprotocol.WearStatus

private const val TRACK_END_MARGIN_MS = 1_500L

class WearActivity : ComponentActivity() {
    private val viewModel: PlayerViewModel by viewModels()

    private var ambient by mutableStateOf(false)
    private var ambientMinute by mutableIntStateOf(0)

    private val ambientCallback =
        object : AmbientLifecycleObserver.AmbientLifecycleCallback {
            override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
                ambient = true
                ambientMinute++
            }

            override fun onUpdateAmbient() {
                ambientMinute++
            }

            override fun onExitAmbient() {
                ambient = false
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(AmbientLifecycleObserver(this, ambientCallback))
        setContent {
            MaterialTheme {
                val ui by viewModel.ui.collectAsStateWithLifecycle()
                // Assoupie, la montre n'est plus au premier plan mais reste visible : elle écoute encore.
                LifecycleStartEffect(Unit) {
                    viewModel.startListening()
                    onStopOrDispose { viewModel.stopListening() }
                }
                // Au réveil de la montre, ce qui est affiché peut dater : on redemande.
                LifecycleResumeEffect(Unit) {
                    viewModel.send(WearCommand.Refresh)
                    onPauseOrDispose {}
                }
                var lyricsOpen by rememberSaveable { mutableStateOf(false) }
                // Application du téléphone fermée, rien n'annonce le titre suivant : on le demande à la fin.
                LaunchedEffect(ui.state, ui.receivedAtMs) {
                    val state = ui.state ?: return@LaunchedEffect
                    if (state.isPaused || state.durationMs <= 0) return@LaunchedEffect
                    delay(state.durationMs - state.positionMs + TRACK_END_MARGIN_MS)
                    viewModel.send(WearCommand.Refresh)
                }
                if (ambient) {
                    AmbientScreen(ui.state, ambientMinute)
                } else if (lyricsOpen && ui.state?.status == WearStatus.Playing) {
                    BackHandler { lyricsOpen = false }
                    LyricsScreen(ui, load = viewModel::loadLyrics, close = { lyricsOpen = false })
                } else {
                    PlayerScreen(ui, viewModel::send, openLyrics = { lyricsOpen = true })
                }
            }
        }
    }
}
