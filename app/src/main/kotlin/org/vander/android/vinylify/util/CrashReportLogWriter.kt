package org.vander.android.vinylify.util

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Reporte les avertissements et erreurs dans le rapport de plantage : chaque message en fil d'Ariane,
 * et en erreur non fatale ce qui mérite d'être corrigé.
 *
 * Les pannes réseau et les annulations ne sont pas des défauts de l'application : les remonter
 * noierait le reste.
 */
class CrashReportLogWriter(
    private val breadcrumb: (String) -> Unit,
    private val record: (Throwable) -> Unit,
) : LogWriter() {
    override fun isLoggable(
        tag: String,
        severity: Severity,
    ): Boolean = severity >= Severity.Warn

    override fun log(
        severity: Severity,
        message: String,
        tag: String,
        throwable: Throwable?,
    ) {
        breadcrumb("${severity.name} $tag: $message")
        when (throwable) {
            is IOException, is CancellationException -> return
            null -> if (severity >= Severity.Error) record(LoggedError("$tag: $message"))
            else -> record(throwable)
        }
    }
}

/** Erreur journalisée sans exception : Crashlytics n'enregistre que des `Throwable`. */
class LoggedError(
    message: String,
) : Exception(message)
