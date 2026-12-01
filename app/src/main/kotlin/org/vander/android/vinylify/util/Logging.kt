package org.vander.android.vinylify.util

import co.touchlab.kermit.Logger
import kotlin.coroutines.cancellation.CancellationException

/**
 * Trace l'échec d'un appel en `Warn`, puis rend le [Result] intact pour la suite (`fold`, `getOrNull`…).
 *
 * Une annulation n'est pas un échec : un écran quitté ou une requête remplacée ne doit rien écrire.
 */
inline fun <T> Result<T>.logFailure(
    log: Logger,
    crossinline message: () -> String,
): Result<T> =
    onFailure { failure ->
        if (failure !is CancellationException) log.w(failure) { message() }
    }
