package org.vander.android.vinylify.feature.crate

import org.junit.Assert.assertEquals
import org.junit.Test

private const val DAY = 24L * 60 * 60 * 1_000
private const val NOW = 1_000 * DAY

class CrateAgeTest {
    private fun age(days: Long) = ageOf(NOW - days * DAY, NOW)

    @Test
    fun `sans date, aucune ecoute notee`() {
        assertEquals(Age.Never, ageOf(null, NOW))
    }

    @Test
    fun `l'unite grandit avec l'anciennete`() {
        assertEquals(Age.Today, age(0))
        assertEquals(Age.Days(6), age(6))
        assertEquals(Age.Weeks(1), age(7))
        assertEquals(Age.Weeks(8), age(59))
        assertEquals(Age.Months(2), age(60))
        assertEquals(Age.Months(12), age(364))
        assertEquals(Age.Years(1), age(365))
    }
}
