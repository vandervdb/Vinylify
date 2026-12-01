package org.vander.android.vinylify.testing

import co.touchlab.kermit.CommonWriter
import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestConfig
import co.touchlab.kermit.TestLogWriter

/**
 * Logger de test : tout ce qui est écrit atterrit dans [writer], à inspecter si le test le veut,
 * et part aussi sur la sortie standard, que le rapport Gradle d'un test en échec affiche.
 */
@OptIn(ExperimentalKermitApi::class)
fun testLogger(writer: TestLogWriter = TestLogWriter(loggable = Severity.Verbose)): Logger =
    Logger(TestConfig(minSeverity = Severity.Verbose, logWriterList = listOf(writer, CommonWriter())))
