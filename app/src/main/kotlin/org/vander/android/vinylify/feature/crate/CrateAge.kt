package org.vander.android.vinylify.feature.crate

private const val DAY_MS = 24L * 60 * 60 * 1_000

/** Ancienneté d'une écoute, dans l'unité qui se lit le mieux. */
internal sealed interface Age {
    data object Never : Age

    data object Today : Age

    data class Days(
        val count: Int,
    ) : Age

    data class Weeks(
        val count: Int,
    ) : Age

    data class Months(
        val count: Int,
    ) : Age

    data class Years(
        val count: Int,
    ) : Age
}

/** Jours pleins jusqu'à une semaine, semaines jusqu'à deux mois, mois de trente jours jusqu'à un an. */
internal fun ageOf(
    lastPlayedAtMs: Long?,
    nowMs: Long,
): Age {
    if (lastPlayedAtMs == null) return Age.Never
    val days = ((nowMs - lastPlayedAtMs) / DAY_MS).toInt()
    return when {
        days < 1 -> Age.Today
        days < 7 -> Age.Days(days)
        days < 60 -> Age.Weeks(days / 7)
        days < 365 -> Age.Months(days / 30)
        else -> Age.Years(days / 365)
    }
}
