package org.vander.android.vinylify.data.history

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Identifiant de la tâche ; ceux des widgets commencent à 1000. */
private const val HISTORY_JOB_ID = 2_000

/** Cinquante écoutes font environ trois heures de musique : le relevé passe un peu avant. */
private const val PERIOD_MS = 2L * 60 * 60 * 1_000

/**
 * Fin de période dans laquelle Android place le relevé. Sans elle, il choisit dans toute la période :
 * deux relevés pourraient être séparés de près de quatre heures.
 */
private const val FLEX_MS = 30L * 60 * 1_000

/** Planifie le relevé périodique de l'historique, conservé après un redémarrage du téléphone. */
fun scheduleHistorySync(context: Context) {
    val scheduler = context.getSystemService(JobScheduler::class.java)
    // Replanifier relancerait le délai à chaque ouverture de l'application, sauf si les réglages ont changé.
    if (scheduler.getPendingJob(HISTORY_JOB_ID)?.flexMillis == FLEX_MS) return
    scheduler.schedule(
        JobInfo
            .Builder(HISTORY_JOB_ID, ComponentName(context, HistorySyncJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(PERIOD_MS, FLEX_MS)
            .setPersisted(true)
            .build(),
    )
}

@AndroidEntryPoint
class HistorySyncJob : JobService() {
    @Inject
    lateinit var history: HistorySync

    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running =
            CoroutineScope(Dispatchers.Main).launch {
                jobFinished(params, !history.sync())
            }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }
}
