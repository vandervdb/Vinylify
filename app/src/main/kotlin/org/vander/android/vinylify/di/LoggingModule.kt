package org.vander.android.vinylify.di

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.platformLogWriter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import org.vander.android.vinylify.BuildConfig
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
    fun provideLogger(): Logger =
        Logger(
            config =
                StaticConfig(
                    // En release, seuls les avertissements et erreurs passent : les lambdas en dessous
                    // ne sont même pas évaluées.
                    minSeverity = if (BuildConfig.DEBUG) Severity.Verbose else Severity.Warn,
                    logWriterList = listOf(platformLogWriter()),
                ),
            tag = "Vinylify",
        )
}
