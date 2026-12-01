package org.vander.android.vinylify.feature

import org.vander.spotify.android.NowPlaying
import org.vander.spotify.model.Track
import kotlin.random.Random

/**
 * Place du titre par lequel « Écouter » commence un album, une playlist ou les titres likés : le
 * premier, ou un autre que le titre en cours si l'aléa est actif. Sans état du lecteur, l'aléa est
 * ignoré.
 *
 * @param total nombre de titres, quand [tracks] n'en est que le début.
 */
internal fun startIndex(
    tracks: List<Track>,
    nowPlaying: NowPlaying?,
    random: Random = Random.Default,
    total: Int = tracks.size,
): Int {
    if (nowPlaying?.shuffle != true) return 0
    return (0 until total).filter { it >= tracks.size || tracks[it].id != nowPlaying.track }.randomOrNull(random) ?: 0
}
