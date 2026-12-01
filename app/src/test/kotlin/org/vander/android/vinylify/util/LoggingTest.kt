package org.vander.android.vinylify.util

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.vander.android.vinylify.testing.testLogger

@OptIn(ExperimentalKermitApi::class)
class LoggingTest {
    private val logs = TestLogWriter(loggable = Severity.Verbose)
    private val log = testLogger(logs)

    @Test
    fun `un echec est journalise en Warn avec son exception`() {
        val failure = IllegalStateException("boom")

        Result.failure<Unit>(failure).logFailure(log) { "Action failed" }

        logs.assertCount(1)
        logs.assertLast { severity == Severity.Warn && message == "Action failed" && throwable === failure }
    }

    @Test
    fun `une annulation n'est pas journalisee`() {
        Result.failure<Unit>(CancellationException("écran quitté")).logFailure(log) { "Action failed" }

        logs.assertCount(0)
    }

    @Test
    fun `un succes n'est pas journalise et ne construit pas le message`() {
        Result.success(42).logFailure(log) { error("le message ne doit pas être construit") }

        logs.assertCount(0)
    }

    @Test
    fun `le resultat est rendu intact`() {
        val failure = IllegalStateException("boom")
        val failed = Result.failure<Int>(failure)

        assertEquals(42, Result.success(42).logFailure(log) { "unused" }.getOrNull())
        assertSame(failure, failed.logFailure(log) { "Action failed" }.exceptionOrNull())
    }
}
