package org.vander.android.vinylify.data.history

import org.vander.spotify.model.PlayHistory

/** Fenêtre glissante de la statistique « semaine » : les 7 derniers jours. */
const val STATS_WEEK_MS = 7L * 24 * 60 * 60 * 1_000

/** Fenêtre glissante de la statistique « mois » : les 30 derniers jours, couverts par [HISTORY_RETENTION_MS]. */
const val STATS_MONTH_MS = 30L * 24 * 60 * 60 * 1_000

/**
 * Ce qui a été écouté sur une période.
 *
 * @property listeningMs durée **estimée** : Spotify ne dit pas combien de temps un titre a été écouté, on compte
 * donc sa durée entière à chaque écoute, même s'il a été passé avant la fin.
 * @property topArtist artiste le plus présent dans les écoutes, `null` s'il n'y en a aucune.
 * @property topTrack titre le plus écouté, `null` s'il n'y en a aucune.
 */
data class ListeningStats(
    val playCount: Int,
    val listeningMs: Long,
    val topArtist: String?,
    val topTrack: String?,
)

/**
 * Statistiques des écoutes de [plays] survenues à partir de [sinceMs] (inclus).
 *
 * À égalité, le plus récent l'emporte : [plays] est rangé du plus récent au plus ancien.
 */
fun listeningStats(
    plays: List<PlayHistory>,
    sinceMs: Long,
): ListeningStats {
    val window = plays.filter { it.playedAtMs >= sinceMs }
    val topArtist =
        window
            .flatMap { play -> play.track.artists.map { it.name } }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
    val topTrack =
        window
            .groupBy { it.track.id }
            .maxByOrNull { it.value.size }
            ?.value
            ?.first()
            ?.track
            ?.name
    return ListeningStats(
        playCount = window.size,
        listeningMs = window.sumOf { it.track.durationMs },
        topArtist = topArtist,
        topTrack = topTrack,
    )
}
