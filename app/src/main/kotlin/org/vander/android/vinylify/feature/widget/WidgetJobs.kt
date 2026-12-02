package org.vander.android.vinylify.feature.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.vander.spotify.model.TrackId
import javax.inject.Inject
import javax.inject.Singleton

private const val ACTION_KEY = "action"

/** Dit s'il faut encore demander un complément pour ce titre : une seule fois chacun. */
internal class OncePerTrack {
    private var last: TrackId? = null

    @Synchronized
    fun first(track: TrackId): Boolean = (track != last).also { last = track }
}

/**
 * Le travail du widget qui a besoin du réseau. Android le refuse à une application en
 * arrière-plan, un récepteur compris, mais l'accorde à une tâche planifiée.
 */
@Singleton
class WidgetJobs
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val completed = OncePerTrack()

        /**
         * Redessine avec la pochette et le cœur. Une fois par titre : la tâche rouvre la liaison,
         * ce qui redessine le widget, et un échec durable la redemanderait sans fin.
         */
        fun complete(state: WidgetState) {
            val track = (state as? WidgetState.Playing)?.nowPlaying?.track ?: return
            if (completed.first(track)) schedule(WidgetAction.Refresh)
        }

        /** Exécute [action] avec le réseau. */
        fun schedule(action: WidgetAction) {
            val job =
                JobInfo
                    .Builder(JOB_ID_BASE + action.ordinal, ComponentName(context, WidgetJobService::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setExtras(android.os.PersistableBundle().apply { putString(ACTION_KEY, action.name) })
            // Sans cela, Android peut différer la tâche de plusieurs minutes.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) job.setExpedited(true)
            context.getSystemService(JobScheduler::class.java).schedule(job.build())
        }

        private companion object {
            const val JOB_ID_BASE = 1_000
        }
    }

@AndroidEntryPoint
class WidgetJobService : JobService() {
    @Inject
    lateinit var controller: WidgetController

    @Inject
    lateinit var renderer: WidgetRenderer

    private var running: Job? = null

    private companion object {
        const val ATTEMPTS = 4
        const val RETRY_MS = 2_500L
    }

    override fun onStartJob(params: JobParameters): Boolean {
        val action = WidgetAction.entries.firstOrNull { it.name == params.extras.getString(ACTION_KEY) } ?: return false
        running =
            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val state = controller.run(action)
                    // Le réseau accordé à la tâche arrive avec un léger retard, et un échec de résolution
                    // reste en mémoire environ deux secondes : on réessaie avant d'abandonner.
                    var attempts = 1
                    while (!renderer.renderSafely(state, live = controller.followed) && attempts++ < ATTEMPTS) delay(RETRY_MS)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Abandon : la tâche doit se terminer, sinon elle reste comptée comme en cours.
                }
                jobFinished(params, false)
            }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return false
    }
}
