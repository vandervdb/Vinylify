package org.vander.android.vinylify.util

import co.touchlab.kermit.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class CrashReportLogWriterTest {
    private val breadcrumbs = mutableListOf<String>()
    private val recorded = mutableListOf<Throwable>()
    private val writer = CrashReportLogWriter(breadcrumbs::add, recorded::add)

    @Test
    fun `only warnings and errors are reported`() {
        assertFalse(writer.isLoggable("Player", Severity.Info))
        assertTrue(writer.isLoggable("Player", Severity.Warn))
        assertTrue(writer.isLoggable("Player", Severity.Error))
    }

    @Test
    fun `a failure leaves a breadcrumb and a non fatal`() {
        val failure = IllegalStateException("boom")

        writer.log(Severity.Warn, "Refresh failed", "Crate", failure)

        assertEquals(listOf("Warn Crate: Refresh failed"), breadcrumbs)
        assertEquals(listOf<Throwable>(failure), recorded)
    }

    @Test
    fun `network failures and cancellations stay breadcrumbs`() {
        writer.log(Severity.Warn, "offline", "Crate", IOException())
        writer.log(Severity.Error, "left", "Crate", CancellationException())

        assertEquals(2, breadcrumbs.size)
        assertTrue(recorded.isEmpty())
    }

    @Test
    fun `an error without exception is still recorded`() {
        writer.log(Severity.Warn, "retrying", "Home", null)
        writer.log(Severity.Error, "gave up", "Home", null)

        assertEquals("Home: gave up", recorded.single().message)
    }
}
