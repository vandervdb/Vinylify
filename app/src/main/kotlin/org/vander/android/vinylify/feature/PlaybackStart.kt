package org.vander.android.vinylify.feature

import org.vander.spotify.android.NowPlaying
import org.vander.spotify.model.Track
import kotlin.random.Random

/**
 * Place du titre par lequel « Écouter » commence un album ou une playlist : le premier, ou un
 * autre que le titre en cours si l'aléa est actif. Sans état du lecteur, l'aléa est ignoré.
 */
internal fun startIndex(
    tracks: List<Track>,
    nowPlaying: NowPlaying?,
    random: Random = Random.Default,
): Int {
    if (nowPlaying?.shuffle != true) return 0
    return tracks.indices.filter { tracks[it].id != nowPlaying.track }.randomOrNull(random) ?: 0
}
