package org.vander.android.vinylify.feature.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Widget « Platine 1978 », format 4 × 2. Il reçoit aussi les touches des autres formats. */
@AndroidEntryPoint
class PlayerWidget : PlayerWidgetReceiver()

/** Format 4 × 3 : la platine avec son bras, et le cœur. */
@AndroidEntryPoint
class PlayerWidgetLarge : PlayerWidgetReceiver()

/** Format 2 × 2 : le disque, le titre et la seule touche de lecture. */
@AndroidEntryPoint
class PlayerWidgetSmall : PlayerWidgetReceiver()

/** Ce que font les récepteurs, un par format proposé dans la liste des widgets. */
abstract class PlayerWidgetReceiver : AppWidgetProvider() {
    @Inject
    lateinit var controller: WidgetController

    @Inject
    lateinit var renderer: WidgetRenderer

    @Inject
    lateinit var jobs: WidgetJobs

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        super.onReceive(context, intent)
        // La pose du widget et le redémarrage du téléphone demandent une mise à jour.
        val action =
            if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
                WidgetAction.Refresh
            } else {
                WidgetAction.entries.firstOrNull { intent.action == actionName(it) } ?: return
            }
        // Le cœur écrit sur le Web : il passe par une tâche, qui a le réseau.
        if (action == WidgetAction.ToggleSave) {
            jobs.schedule(action)
            return
        }
        val pending = goAsync()
        // App Remote rappelle sur le fil principal.
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val state = controller.run(action)
                if (!renderer.renderSafely(state, live = controller.followed)) jobs.complete(state)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private fun actionName(action: WidgetAction) = "org.vander.android.vinylify.widget.${action.name}"

        fun intent(
            context: Context,
            action: WidgetAction,
        ): Intent = Intent(context, PlayerWidget::class.java).setAction(actionName(action))
    }
}
