package org.vander.android.vinylify.feature.wear

import co.touchlab.kermit.Logger
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import org.vander.android.vinylify.feature.widget.WidgetAction
import org.vander.android.vinylify.feature.widget.WidgetController
import org.vander.android.vinylify.feature.widget.WidgetState
import javax.inject.Inject

private const val TOGGLE_PATH = "/vinylify/toggle"

/** Essai de faisabilité : la montre demande lecture/pause et reçoit en réponse ce qui s'est passé. */
@AndroidEntryPoint
class WearCommandService : WearableListenerService() {
    @Inject lateinit var controller: WidgetController

    override fun onRequest(
        nodeId: String,
        path: String,
        data: ByteArray,
    ): Task<ByteArray>? {
        if (path != TOGGLE_PATH) return null
        // Appelé hors du fil principal : bloquer garde le service en vie jusqu'à la réponse.
        val state = runBlocking { controller.run(WidgetAction.TogglePlayPause) }
        val reply =
            when (state) {
                is WidgetState.Playing -> if (state.nowPlaying.isPaused) "En pause" else "Lecture"
                WidgetState.Idle -> "Aucun titre"
                WidgetState.Disconnected -> "Spotify ne répond pas"
            }
        Logger.withTag("Wear").i { "$path -> $reply" }
        return Tasks.forResult(reply.toByteArray())
    }
}
