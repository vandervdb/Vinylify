package org.vander.android.vinylify.di

import android.content.Context
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.platformLogWriter
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import org.vander.android.vinylify.BuildConfig
import org.vander.android.vinylify.util.CrashReportLogWriter
import javax.inject.Singleton

/**
 * Logger de base de l'application, injecté plutôt que le `Logger` global de Kermit :
 * `StaticConfig` est immuable et sans synchronisation.
 *
 * Usage : `private val log = logger.withTag("PlayerViewModel")`, puis `log.d { "…" }`
 * ou `log.e(throwable) { "…" }`. Jamais de jeton ni de code d'autorisation Spotify dans un message.
 */
@Module
@InstallIn(SingletonComponent::class)
object LoggingModule {
    @Provides
    @Singleton
    fun provideLogger(
        @ApplicationContext context: Context,
    ): Logger =
        Logger(
            config =
                StaticConfig(
                    // En release, seuls les avertissements et erreurs passent : les lambdas en dessous
                    // ne sont même pas évaluées.
                    minSeverity = if (BuildConfig.DEBUG) Severity.Verbose else Severity.Warn,
                    logWriterList = listOfNotNull(platformLogWriter(), crashReportWriter(context)),
                ),
            tag = "Vinylify",
        )

    // Sans google-services.json, Firebase n'est pas initialisé. En debug, la collecte est coupée.
    private fun crashReportWriter(context: Context): LogWriter? {
        if (FirebaseApp.getApps(context).isEmpty()) return null
        val crashlytics = FirebaseCrashlytics.getInstance()
        return CrashReportLogWriter(crashlytics::log, crashlytics::recordException)
    }
}
