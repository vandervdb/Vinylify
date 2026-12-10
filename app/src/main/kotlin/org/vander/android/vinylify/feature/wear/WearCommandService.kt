package org.vander.android.vinylify.feature.wear

import co.touchlab.kermit.Logger
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.vander.android.vinylify.feature.widget.WidgetAction
import org.vander.android.vinylify.feature.widget.WidgetController
import org.vander.android.vinylify.wearprotocol.LYRICS_PATH
import org.vander.android.vinylify.wearprotocol.WearCommand
import javax.inject.Inject

/** Les commandes de la montre, application ouverte ou non. La réponse est l'état qui en résulte. */
@AndroidEntryPoint
class WearCommandService : WearableListenerService() {
    @Inject lateinit var controller: WidgetController

    @Inject lateinit var states: WearStates

    @Inject lateinit var lyrics: WearLyricsSource

    override fun onRequest(
        nodeId: String,
        path: String,
        data: ByteArray,
    ): Task<ByteArray>? {
        if (path == LYRICS_PATH) {
            val found = runBlocking(Dispatchers.Main) { lyrics.of(controller.run(WidgetAction.Refresh)) }
            Logger.withTag("Wear").i { "Paroles -> ${found.status}, ${found.lines.size} lignes" }
            return Tasks.forResult(found.encode())
        }
        val command = WearCommand.fromPath(path) ?: return null
        // Appelé hors du fil principal : bloquer garde le service en vie jusqu'à la réponse. Le travail,
        // lui, va sur le fil principal : App Remote répond sur le fil qui ouvre la liaison, et ne
        // pourrait pas le faire sur un fil bloqué.
        val state = runBlocking(Dispatchers.Main) { states.from(controller.run(command.toAction())) }
        Logger.withTag("Wear").i { "$command -> ${state.status}, liké=${state.saved}" }
        return Tasks.forResult(state.encode())
    }

    private fun WearCommand.toAction(): WidgetAction =
        when (this) {
            WearCommand.Refresh -> WidgetAction.Refresh
            WearCommand.TogglePlayPause -> WidgetAction.TogglePlayPause
            WearCommand.Next -> WidgetAction.Next
            WearCommand.Previous -> WidgetAction.Previous
            WearCommand.ToggleSave -> WidgetAction.ToggleSave
        }
}
