package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylOutline
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import org.vander.android.vinylify.feature.lyrics.LyricsBody
import org.vander.android.vinylify.feature.lyrics.LyricsState
import org.vander.spotify.android.NowPlaying

/** La platine, dimensionnée par [modifier]. */
internal typealias TurntableSlot = @Composable (modifier: Modifier) -> Unit

internal typealias PartSlot = @Composable (modifier: Modifier) -> Unit

/**
 * Lecteur en paysage, plein écran. Trois formats, parcourus d'un balayage horizontal hors de la
 * platine : deux colonnes (maquette A), trois colonnes (B) et épuré nuit.
 *
 * En mode nuit, un balayage vertical change d'écran nuit : haut = suivant, bas = précédent.
 */
@Composable
internal fun LandscapePlayer(
    layout: LandscapeLayout,
    onLayoutChange: ((LandscapeLayout) -> LandscapeLayout) -> Unit,
    nowPlaying: NowPlaying,
    lyricsState: LyricsState,
    trackInfo: TrackInfo,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    scrubMs: Long?,
    sounding: Boolean,
    sleep: SleepTimerState,
    onSleepMinutes: (Int) -> Unit,
    turntable: TurntableSlot,
    titleRow: PartSlot,
    title: PartSlot,
    saveButton: PartSlot,
    keys: PartSlot,
    modifier: Modifier = Modifier,
) {
    val formatSwipe =
        Modifier.horizontalSwipe(
            onSwipeLeft = { onLayoutChange { it.copy(format = it.format.cycle(1)) } },
            onSwipeRight = { onLayoutChange { it.copy(format = it.format.cycle(-1)) } },
        )
    val nightSwipe =
        Modifier
            .verticalSwipe(
                onSwipeUp = { onLayoutChange { it.copy(nightScreen = it.nightScreen.cycle(1)) } },
                onSwipeDown = { onLayoutChange { it.copy(nightScreen = it.nightScreen.cycle(-1)) } },
            ).then(formatSwipe)
    // Le fond reste en place ; seul le contenu tourne d'un format à l'autre.
    val format = rememberDrumRoll(layout.format) { from, to -> cycleStep(from, to) }
    Box(modifier) {
        val face = Modifier.fillMaxSize().drumRoll(format, RollAxis.Vertical)
        when (format.shown) {
            LandscapeFormat.TwoColumns ->
                TwoColumns(
                    nowPlaying, lyricsState, showLyrics, onToggleLyrics, scrubMs, sounding,
                    turntable, titleRow, keys, formatSwipe, face,
                )
            LandscapeFormat.ThreeColumns ->
                ThreeColumns(
                    nowPlaying, lyricsState, trackInfo, onOpenArtist, onOpenAlbum, scrubMs, sounding,
                    turntable, title, saveButton, keys, formatSwipe, face,
                )
            LandscapeFormat.Night ->
                NightPlayer(
                    dim = layout.nightDim,
                    onDimChange = { dim -> onLayoutChange { it.copy(nightDim = dim) } },
                    screen = layout.nightScreen,
                    nowPlaying = nowPlaying,
                    sounding = sounding,
                    sleep = sleep,
                    onSleepMinutes = onSleepMinutes,
                    turntable = turntable,
                    titleRow = titleRow,
                    keys = keys,
                    swipe = nightSwipe,
                    modifier = face,
                )
        }
    }
}

/** Maquette A : la platine à gauche ; à droite le titre, les VU et les touches. */
@Composable
private fun TwoColumns(
    nowPlaying: NowPlaying,
    lyricsState: LyricsState,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    scrubMs: Long?,
    sounding: Boolean,
    turntable: TurntableSlot,
    titleRow: PartSlot,
    keys: PartSlot,
    formatSwipe: Modifier,
    modifier: Modifier,
) {
    Row(
        modifier.padding(PaddingFlat),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space32),
    ) {
        Box(Modifier.fillMaxHeight()) {
            val aspect = Modifier.fillMaxHeight().aspectRatio(Deck.WIDTH / (Deck.HEIGHT + Deck.ARM_OVERHANG), matchHeightConstraintsFirst = true)
            if (showLyrics) {
                LyricsPanel(lyricsState, nowPlaying, onBack = onToggleLyrics, modifier = Modifier.padding(top = LyricsToggleHeight, bottom = VotDimens.space8).then(aspect))
            } else {
                // Même taille que sous PAROLES, mais centrée sur toute la hauteur, contrepoids compris :
                // PAROLES est à gauche, le contrepoids à droite, ils ne se gênent pas. Remontée ensuite
                // pour que le centre du disque tombe au niveau du milieu des VU, à droite.
                ClearedDeck(
                    turntable,
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = -DeckRaise)
                        .padding(vertical = (LyricsToggleHeight + VotDimens.space8) / 2)
                        .then(aspect),
                )
            }
            LyricsToggle(showLyrics, onToggleLyrics, Modifier.align(Alignment.TopStart))
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(formatSwipe)
                .padding(bottom = VotDimens.space8),
        ) {
            titleRow(Modifier)
            // Façade et touches remontées : le vide se partage, une part sous les touches.
            Spacer(Modifier.weight(1f))
            PlayerFace(nowPlaying, scrubMs, sounding)
            Spacer(Modifier.height(VotDimens.space14))
            keys(Modifier)
            Spacer(Modifier.weight(0.6f))
        }
    }
}

/**
 * Maquette B : un VU de chaque côté de la platine ; à gauche le titre (sur deux lignes) et les
 * paroles, à droite l'artiste et les infos du titre. Le cœur est au coin gauche de la platine.
 */
@Composable
private fun ThreeColumns(
    nowPlaying: NowPlaying,
    lyricsState: LyricsState,
    trackInfo: TrackInfo,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    scrubMs: Long?,
    sounding: Boolean,
    turntable: TurntableSlot,
    title: PartSlot,
    saveButton: PartSlot,
    keys: PartSlot,
    formatSwipe: Modifier,
    modifier: Modifier,
) {
    val vu = rememberVuMeterState(playing = !nowPlaying.isPaused, sounding = sounding, track = nowPlaying.track)
    val side = Modifier.fillMaxHeight().then(formatSwipe)
    Row(
        modifier.padding(PaddingDressed),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        Column(Modifier.weight(1f).then(side), verticalArrangement = Arrangement.spacedBy(VotDimens.space14)) {
            VuDials(vu, listOf(0))
            title(Modifier)
            LyricsPanel(lyricsState, nowPlaying, onBack = null, modifier = Modifier.weight(1f).fillMaxWidth(), compact = true)
        }
        Column(Modifier.weight(1.5f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                ClearedDeck(turntable, Modifier.fillMaxHeight())
                saveButton(Modifier.align(Alignment.TopStart))
            }
            Spacer(Modifier.height(VotDimens.space12))
            Column(formatSwipe, verticalArrangement = Arrangement.spacedBy(VotDimens.space8)) {
                CounterFace(nowPlaying, scrubMs)
                keys(Modifier)
            }
        }
        Column(Modifier.weight(1f).then(side), verticalArrangement = Arrangement.spacedBy(VotDimens.space14)) {
            VuDials(vu, listOf(1))
            ArtistCard(nowPlaying, trackInfo, onOpenArtist)
            TrackFacts(nowPlaying, trackInfo, onOpenAlbum)
        }
    }
}

/**
 * La platine dans la hauteur de [modifier], descendue de ce dont le contrepoids du bras dépasse
 * au-dessus d'elle : sans cela, le bord de l'écran ou le socle le couperait.
 */
@Composable
internal fun ClearedDeck(
    turntable: TurntableSlot,
    modifier: Modifier = Modifier,
) {
    val total = Deck.HEIGHT + Deck.ARM_OVERHANG
    BoxWithConstraints(modifier.aspectRatio(Deck.WIDTH / total, matchHeightConstraintsFirst = true)) {
        turntable(
            Modifier
                .padding(top = maxHeight * (Deck.ARM_OVERHANG / total))
                .fillMaxWidth()
                .aspectRatio(Deck.WIDTH / Deck.HEIGHT),
        )
    }
}

private val PaddingFlat = PaddingValues(horizontal = 20.dp)
private val PaddingDressed = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
private val LyricsToggleHeight = 48.dp

/** Mesuré sur le téléphone : de quoi aligner le centre du disque sur le milieu des VU à deux colonnes. */
private val DeckRaise = 14.dp

/** Le compteur seul, sans les VU qui passent de part et d'autre de la platine. */
@Composable
private fun CounterFace(
    nowPlaying: NowPlaying,
    scrubMs: Long?,
) {
    val position = rememberLivePosition(nowPlaying)
    val shape = RoundedCornerShape(6.dp)
    Box(Modifier.background(VinylSurfaceHigh, shape).border(1.dp, VinylOutline, shape).padding(VotDimens.space6)) {
        TapeCounterRow(positionMs = scrubMs ?: position, duration = formatTime(nowPlaying.durationMs), playing = !nowPlaying.isPaused)
    }
}

/** Libellé PAROLES : allumé tant que les paroles sont affichées. */
@Composable
internal fun LyricsToggle(
    shown: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = onToggle, modifier = modifier.semantics { selected = shown }) {
        Text(
            stringResource(R.string.player_open_lyrics).uppercase(),
            style = DeckLabelTextStyle,
            color = if (shown) VinylCopperSoft else VinylTextMuted,
        )
    }
}

/** Les paroles dans un cadre ; un toucher les range, sauf sans [onBack] (elles restent affichées). */
@Composable
private fun LyricsPanel(
    lyricsState: LyricsState,
    nowPlaying: NowPlaying,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .clip(shape)
            .background(VinylSurfaceHigh)
            .border(1.dp, VinylOutline, shape)
            .then(if (onBack != null) Modifier.clickable(onClickLabel = stringResource(R.string.player_lyrics_back), onClick = onBack) else Modifier),
    ) {
        LyricsBody(lyricsState, nowPlaying, onDismiss = onBack ?: {}, compact = compact)
    }
}
