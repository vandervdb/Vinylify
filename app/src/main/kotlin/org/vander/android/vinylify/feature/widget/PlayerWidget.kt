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

/** Widget « Platine 1978 », format 4 × 2. */
@AndroidEntryPoint
class PlayerWidget : AppWidgetProvider() {
    @Inject
    lateinit var controller: WidgetController

    @Inject
    lateinit var renderer: WidgetRenderer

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
        val pending = goAsync()
        // App Remote rappelle sur le fil principal.
        CoroutineScope(Dispatchers.Main).launch {
            try {
                renderer.render(controller.run(action))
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
