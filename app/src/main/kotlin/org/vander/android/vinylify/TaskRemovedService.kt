package org.vander.android.vinylify

import android.app.Service
import android.content.Intent
import android.os.IBinder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.vander.android.vinylify.feature.widget.WidgetController
import javax.inject.Inject

/**
 * Service sans notification, démarré avec l'application et déclaré `stopWithTask="false"` : c'est le seul
 * moyen d'être prévenu quand l'utilisateur retire l'application des applications récentes. Spotify joue dans
 * son propre processus et continuerait sans elle ; on le met alors en pause avant que le processus ne meure.
 */
@AndroidEntryPoint
class TaskRemovedService : Service() {
    @Inject
    lateinit var controller: WidgetController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    // Pas relancé après la mort du processus : il n'a de sens que tant que l'application a été ouverte.
    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int = START_NOT_STICKY

    override fun onTaskRemoved(rootIntent: Intent?) {
        scope.launch {
            try {
                controller.pauseIfPlaying()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Rien à signaler : l'application est en train de se fermer.
            }
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
    }
}
