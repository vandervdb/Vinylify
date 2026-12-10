package org.vander.android.vinylify.feature.wear

import kotlinx.coroutines.withTimeoutOrNull
import org.vander.android.vinylify.feature.lyrics.LyricsState
import org.vander.android.vinylify.feature.lyrics.toState
import org.vander.android.vinylify.feature.widget.WidgetState
import org.vander.android.vinylify.wearprotocol.WearLine
import org.vander.android.vinylify.wearprotocol.WearLyrics
import org.vander.android.vinylify.wearprotocol.WearLyricsStatus
import org.vander.spotify.LyricsRepository
import javax.inject.Inject

private const val LOOKUP_TIMEOUT_MS = 5_000L

/** Les paroles du titre en cours, au format de la montre. */
class WearLyricsSource
    @Inject
    constructor(
        private val repository: LyricsRepository,
    ) {
        suspend fun of(state: WidgetState): WearLyrics {
            val playing = (state as? WidgetState.Playing)?.nowPlaying ?: return WearLyrics(WearLyricsStatus.Failed)
            val result =
                withTimeoutOrNull(LOOKUP_TIMEOUT_MS) {
                    repository.lyrics(playing.title, playing.artist, playing.album.ifBlank { null }, playing.durationMs)
                } ?: return WearLyrics(WearLyricsStatus.Failed, playing.title)
            val found = result.getOrElse { return WearLyrics(WearLyricsStatus.Failed, playing.title) }.toState()
            return found.toWear(playing.title)
        }
    }

internal fun LyricsState.toWear(title: String): WearLyrics =
    when (this) {
        is LyricsState.Synced -> WearLyrics(WearLyricsStatus.Synced, title, lines.map { WearLine(it.startMs, it.text) })
        is LyricsState.Plain -> WearLyrics(WearLyricsStatus.NotSynced, title)
        LyricsState.Instrumental -> WearLyrics(WearLyricsStatus.Instrumental, title)
        LyricsState.NotFound -> WearLyrics(WearLyricsStatus.NotFound, title)
        LyricsState.Loading, LyricsState.Failed -> WearLyrics(WearLyricsStatus.Failed, title)
    }
