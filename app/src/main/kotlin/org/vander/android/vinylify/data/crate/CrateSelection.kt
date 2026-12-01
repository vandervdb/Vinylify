package org.vander.android.vinylify.data.crate

import org.vander.android.vinylify.data.history.LastPlay
import org.vander.android.vinylify.data.history.PlayKind
import kotlin.random.Random

/** Au-delà de ce silence, un disque est oublié. */
const val FORGOTTEN_AFTER_MS = 90L * 24 * 60 * 60 * 1_000

/** Les oubliés ne sont jamais vides : à défaut, les moins récemment écoutés les complètent jusque-là. */
const val MIN_FORGOTTEN = 20

/**
 * [records] datés de leur dernière écoute et rangés de la plus ancienne à la plus récente. Ceux
 * sans écoute notée viennent d'abord, dans leur ordre d'origine.
 */
fun datedAndSorted(
    records: List<CrateRecord>,
    lastPlays: List<LastPlay>,
): List<CrateRecord> {
    val dates = lastPlays.associate { (it.kind to it.id) to it.lastPlayedAtMs }
    return records
        .map { record ->
            val kind =
                when (record.kind) {
                    RecordKind.Track -> PlayKind.Track
                    RecordKind.Album -> PlayKind.Album
                    RecordKind.Playlist -> PlayKind.Playlist
                }
            record.copy(lastPlayedAtMs = dates[kind to record.id])
        }.sortedBy { it.lastPlayedAtMs ?: Long.MIN_VALUE }
}

/**
 * Les titres écoutés hors d'un album et les albums non écoutés depuis [FORGOTTEN_AFTER_MS], du plus
 * ancien au plus récent ; s'il y en a moins de [MIN_FORGOTTEN], les suivants complètent la liste.
 */
fun forgottenRecords(
    lastPlays: List<LastPlay>,
    nowMs: Long,
): List<CrateRecord> {
    val oldestFirst =
        lastPlays
            .mapNotNull { play ->
                val kind =
                    when (play.kind) {
                        PlayKind.Single -> RecordKind.Track
                        PlayKind.Album -> RecordKind.Album
                        PlayKind.Track, PlayKind.Playlist -> return@mapNotNull null
                    }
                val title = play.title ?: return@mapNotNull null
                CrateRecord(kind, play.id, title, play.subtitle, play.coverUrl, lastPlayedAtMs = play.lastPlayedAtMs)
            }.sortedBy { it.lastPlayedAtMs }
    val forgotten = oldestFirst.count { (it.lastPlayedAtMs ?: 0) < nowMs - FORGOTTEN_AFTER_MS }
    return oldestFirst.take(maxOf(forgotten, MIN_FORGOTTEN))
}

/** Le disque à garder sur le bac : [key] s'il est dans la sélection, sinon le premier de celle-ci. */
fun List<CrateRecord>.onCrate(key: String?): CrateRecord? = firstOrNull { it.key == key } ?: firstOrNull()

/** Un disque tiré au hasard, différent de [key] dès que la sélection en compte un autre. */
fun List<CrateRecord>.draw(
    key: String?,
    random: Random = Random.Default,
): CrateRecord? = filter { it.key != key }.randomOrNull(random) ?: firstOrNull()

/** Pochettes feuilletées avant celle que le tirage révèle. */
private const val RIFFLED_BEFORE_DRAW = 4

/**
 * Les pochettes d'un tirage : celles qui suivent [key], puis le disque tiré au hasard, différent
 * de lui. Vide si la sélection n'a pas d'autre disque à proposer.
 */
fun List<CrateRecord>.riffle(
    key: String?,
    random: Random = Random.Default,
): List<CrateRecord> {
    if (size < 2) return emptyList()
    return (1..RIFFLED_BEFORE_DRAW).mapNotNull { step(key, it) } + listOfNotNull(draw(key, random))
}

/** Le disque à [offset] rangs de [key], le bac se feuilletant en boucle. */
fun List<CrateRecord>.step(
    key: String?,
    offset: Int,
): CrateRecord? {
    if (isEmpty()) return null
    val from = indexOfFirst { it.key == key }.coerceAtLeast(0)
    return this[(from + offset).mod(size)]
}
