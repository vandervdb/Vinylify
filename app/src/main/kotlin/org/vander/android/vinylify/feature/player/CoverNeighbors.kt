package org.vander.android.vinylify.feature.player

/** Une pochette du bac : sa face, et de quoi écrire son dos. */
data class Sleeve(
    val trackKey: Any?,
    val coverUrl: String?,
    val title: String,
    val artist: String,
    val album: String,
)

/** Les pochettes de part et d'autre du titre joué ; `null` quand on ne les connaît pas. */
data class CoverNeighbors(
    val previous: Sleeve? = null,
    val next: Sleeve? = null,
)

/**
 * Titres vus passer, pour retrouver la pochette précédente : la Web API ne la donne pas.
 *
 * Revenir au titre d'avant dépile au lieu d'empiler, pour que deux retours de suite remontent
 * bien de deux titres.
 */
internal class CoverHistory {
    private val seen = ArrayDeque<Sleeve>()

    /** Enregistre le titre joué et rend la pochette qui le précède. */
    fun onTrack(sleeve: Sleeve): Sleeve? {
        when (sleeve.trackKey) {
            seen.lastOrNull()?.trackKey -> seen[seen.lastIndex] = sleeve
            seen.getOrNull(seen.lastIndex - 1)?.trackKey -> seen.removeLast()
            else -> seen.addLast(sleeve)
        }
        if (seen.size > MAX_SIZE) seen.removeFirst()
        return seen.getOrNull(seen.lastIndex - 1)
    }

    private companion object {
        const val MAX_SIZE = 30
    }
}
