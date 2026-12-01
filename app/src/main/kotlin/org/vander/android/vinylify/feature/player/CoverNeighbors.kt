package org.vander.android.vinylify.feature.player

import org.vander.spotify.android.NowPlaying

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

/** Durée du défilement des pochettes, quel que soit le nombre de titres sautés. */
internal const val RIFFLE_MS = 1_200

/** Attente avant de défiler : le temps que la sous-pochette rentre. */
internal const val RIFFLE_DELAY_MS = 700

/** Marge avant de rendre la platine à la lecture : les images de l'animation démarrent après le saut. */
internal const val RIFFLE_SETTLE_MS = 200

private const val RIFFLE_MAX_COVERS = 5

/**
 * Saut vers un titre plus loin dans la file. Tant qu'il dure, la platine reste sur [from] et fait
 * défiler [covers], dont la dernière est celle du titre choisi. [fromSaved] garde le cœur de
 * [from], l'état « liké » suivant entre-temps les titres traversés.
 */
data class QueueJump(
    val from: NowPlaying,
    val covers: List<Sleeve>,
    val fromSaved: Boolean?,
)

/** Au plus [RIFFLE_MAX_COVERS] pochettes réparties sur le trajet, la dernière toujours comprise. */
internal fun riffleCovers(passed: List<Sleeve>): List<Sleeve> {
    if (passed.size <= RIFFLE_MAX_COVERS) return passed
    return (1..RIFFLE_MAX_COVERS).map { passed[it * passed.size / RIFFLE_MAX_COVERS - 1] }
}

/** Durée de chaque rotation d'un défilement de [count] pochettes : la dernière, qui se pose, prend le double. */
internal fun riffleDurations(count: Int): List<Int> {
    if (count <= 0) return emptyList()
    val step = RIFFLE_MS / (count + 1)
    return List(count - 1) { step } + (RIFFLE_MS - step * (count - 1))
}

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
