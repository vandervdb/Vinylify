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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylOutline
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import org.vander.android.vinylify.feature.lyrics.LyricsBody
import org.vander.android.vinylify.feature.lyrics.LyricsState
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.model.Track

/** La platine : [modifier] la dimensionne, [coverModifier] s'ajoute à la pochette. */
internal typealias TurntableSlot = @Composable (modifier: Modifier, coverModifier: Modifier) -> Unit

internal typealias PartSlot = @Composable (modifier: Modifier) -> Unit

/**
 * Lecteur en paysage, plein écran. Trois formats, parcourus d'un balayage horizontal hors de la
 * platine : deux colonnes (maquettes A, C, E, G), trois colonnes (B, D, F, H) et épuré nuit.
 *
 * Un balayage vertical sur la pochette change l'habillage de la platine, ailleurs celui du reste ;
 * en mode nuit, il change d'écran nuit.
 * Haut = suivant, bas = précédent ; le cycle revient au style de départ.
 */
@Composable
internal fun LandscapePlayer(
    layout: LandscapeLayout,
    onLayoutChange: ((LandscapeLayout) -> LandscapeLayout) -> Unit,
    nowPlaying: NowPlaying,
    lyricsState: LyricsState,
    upcoming: List<Track>,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    scrubMs: Long?,
    sounding: Boolean,
    sleep: SleepTimerState,
    onSleepMinutes: (Int) -> Unit,
    turntable: TurntableSlot,
    titleRow: PartSlot,
    keys: PartSlot,
    modifier: Modifier = Modifier,
) {
    val coverSwipe =
        Modifier.verticalSwipe(
            onSwipeUp = { onLayoutChange { it.withStyles { s -> s.copy(deck = s.deck.cycle(1)) } } },
            onSwipeDown = { onLayoutChange { it.withStyles { s -> s.copy(deck = s.deck.cycle(-1)) } } },
        )
    val formatSwipe =
        Modifier.horizontalSwipe(
            onSwipeLeft = { onLayoutChange { it.copy(format = it.format.cycle(1)) } },
            onSwipeRight = { onLayoutChange { it.copy(format = it.format.cycle(-1)) } },
        )
    val panelSwipe =
        Modifier
            .verticalSwipe(
                onSwipeUp = { onLayoutChange { it.withStyles { s -> s.copy(panel = s.panel.cycle(1)) } } },
                onSwipeDown = { onLayoutChange { it.withStyles { s -> s.copy(panel = s.panel.cycle(-1)) } } },
            ).then(formatSwipe)
    // En mode nuit, le balayage vertical change d'écran nuit au lieu d'habillage.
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
                    layout.twoColumns, nowPlaying, lyricsState, showLyrics, onToggleLyrics, scrubMs, sounding,
                    turntable, titleRow, keys, coverSwipe, panelSwipe, face,
                )
            LandscapeFormat.ThreeColumns ->
                ThreeColumns(
                    layout.threeColumns, nowPlaying, lyricsState, upcoming, showLyrics, onToggleLyrics, scrubMs, sounding,
                    turntable, titleRow, keys, coverSwipe, panelSwipe, face,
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

/** Maquettes A (à plat), C (socle et rail, en creux), E (socle seul), G (en creux cerclé de métal). */
@Composable
private fun TwoColumns(
    styles: LandscapeLayout.Styles,
    nowPlaying: NowPlaying,
    lyricsState: LyricsState,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    scrubMs: Long?,
    sounding: Boolean,
    turntable: TurntableSlot,
    titleRow: PartSlot,
    keys: PartSlot,
    coverSwipe: Modifier,
    panelSwipe: Modifier,
    modifier: Modifier,
) {
    val deckRoll = rememberDrumRoll(styles.deck) { from, to -> cycleStep(from, to) }
    val panelRoll = rememberDrumRoll(styles.panel) { from, to -> cycleStep(from, to) }
    val deckStyle = deckRoll.shown
    val panelStyle = panelRoll.shown
    val flat = deckStyle == DeckStyle.Flat && panelStyle == PanelStyle.Flat
    Row(
        modifier.padding(if (flat) PaddingFlat else PaddingDressed),
        horizontalArrangement = Arrangement.spacedBy(if (flat) VotDimens.space32 else VotDimens.space12),
    ) {
        Box(Modifier.fillMaxHeight().drumRoll(deckRoll, RollAxis.Horizontal).deckSurface(deckStyle)) {
            val aspect = Modifier.fillMaxHeight().aspectRatio(Deck.WIDTH / (Deck.HEIGHT + Deck.ARM_OVERHANG), matchHeightConstraintsFirst = true)
            if (showLyrics) {
                LyricsPanel(lyricsState, nowPlaying, onBack = onToggleLyrics, modifier = Modifier.padding(top = LyricsToggleHeight, bottom = VotDimens.space8).then(aspect))
            } else {
                // Même taille que sous PAROLES, mais centrée sur toute la hauteur, contrepoids compris :
                // PAROLES est à gauche, le contrepoids à droite, ils ne se gênent pas. Remontée ensuite
                // pour que le centre du disque tombe au niveau du milieu des VU, à droite.
                ClearedDeck(
                    turntable,
                    coverSwipe,
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = -DeckRaise)
                        .padding(vertical = (LyricsToggleHeight + VotDimens.space8) / 2)
                        .then(aspect),
                )
            }
            LyricsToggle(showLyrics, onToggleLyrics, Modifier.align(Alignment.TopStart))
        }
        if (deckStyle == DeckStyle.PlinthWithRail) MetalRail()
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .drumRoll(panelRoll, RollAxis.Horizontal)
                .panelSurface(panelStyle)
                .then(panelSwipe)
                .padding(if (panelStyle == PanelStyle.Flat) PaddingNone else PaddingInPanel)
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
 * Maquettes B (à plat), D (socle et rails, un seul panneau en creux), F (socle seul) et H (chaque
 * bloc cerclé de métal). Un VU de chaque côté de la platine ; à droite, les titres à suivre, que
 * PAROLES remplace par les paroles.
 */
@Composable
private fun ThreeColumns(
    styles: LandscapeLayout.Styles,
    nowPlaying: NowPlaying,
    lyricsState: LyricsState,
    upcoming: List<Track>,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    scrubMs: Long?,
    sounding: Boolean,
    turntable: TurntableSlot,
    titleRow: PartSlot,
    keys: PartSlot,
    coverSwipe: Modifier,
    panelSwipe: Modifier,
    modifier: Modifier,
) {
    val vu = rememberVuMeterState(playing = !nowPlaying.isPaused, sounding = sounding, track = nowPlaying.track)
    val deckRoll = rememberDrumRoll(styles.deck) { from, to -> cycleStep(from, to) }
    val panelRoll = rememberDrumRoll(styles.panel) { from, to -> cycleStep(from, to) }
    val deckStyle = deckRoll.shown
    val panelStyle = panelRoll.shown
    val outlined = panelStyle == PanelStyle.Outlined
    val side =
        Modifier
            .fillMaxHeight()
            .drumRoll(panelRoll, RollAxis.Horizontal)
            .then(if (outlined) Modifier.recessed(outlined = true) else Modifier)
            .then(panelSwipe)
            .padding(if (panelStyle == PanelStyle.Flat) PaddingNone else PaddingInPanel)
    Row(
        modifier
            .padding(PaddingDressed)
            .then(if (panelStyle == PanelStyle.Recessed) Modifier.recessed(outlined = false).then(panelSwipe).padding(PaddingInPanel) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        Column(Modifier.weight(1f).then(side), verticalArrangement = Arrangement.spacedBy(VotDimens.space14)) {
            Spacer(Modifier.height(LyricsToggleHeight))
            VuDials(vu, listOf(0))
            titleRow(Modifier)
        }
        if (deckStyle == DeckStyle.PlinthWithRail) MetalRail()
        Column(Modifier.weight(1.5f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.weight(1f).fillMaxWidth().drumRoll(deckRoll, RollAxis.Horizontal).deckSurface(deckStyle),
                contentAlignment = Alignment.Center,
            ) {
                ClearedDeck(turntable, coverSwipe, Modifier.fillMaxHeight())
            }
            Spacer(Modifier.height(VotDimens.space12))
            Column(
                Modifier
                    .drumRoll(panelRoll, RollAxis.Horizontal)
                    .then(if (outlined) Modifier.recessed(outlined = true).padding(PaddingInPanel) else Modifier)
                    .then(panelSwipe),
                verticalArrangement = Arrangement.spacedBy(VotDimens.space8),
            ) {
                CounterFace(nowPlaying, scrubMs)
                keys(Modifier)
            }
        }
        if (deckStyle == DeckStyle.PlinthWithRail) MetalRail()
        Column(Modifier.weight(1f).then(side), verticalArrangement = Arrangement.spacedBy(VotDimens.space14)) {
            LyricsToggle(showLyrics, onToggleLyrics, Modifier.align(Alignment.End))
            VuDials(vu, listOf(1))
            if (showLyrics) {
                LyricsPanel(lyricsState, nowPlaying, onBack = onToggleLyrics, modifier = Modifier.weight(1f).fillMaxWidth(), compact = true)
            } else {
                UpNext(upcoming)
            }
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
    coverModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val total = Deck.HEIGHT + Deck.ARM_OVERHANG
    BoxWithConstraints(modifier.aspectRatio(Deck.WIDTH / total, matchHeightConstraintsFirst = true)) {
        turntable(
            Modifier
                .padding(top = maxHeight * (Deck.ARM_OVERHANG / total))
                .fillMaxWidth()
                .aspectRatio(Deck.WIDTH / Deck.HEIGHT),
            coverModifier,
        )
    }
}

private val PaddingFlat = PaddingValues(horizontal = 20.dp)
private val PaddingDressed = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
private val PaddingInPanel = PaddingValues(12.dp)
private val PaddingNone = PaddingValues(0.dp)
private val LyricsToggleHeight = 48.dp

/** Mesuré sur le téléphone : de quoi aligner le centre du disque sur le milieu des VU à deux colonnes. */
private val DeckRaise = 14.dp

private fun Modifier.deckSurface(style: DeckStyle): Modifier =
    if (style == DeckStyle.Flat) this else plinth().padding(horizontal = 12.dp, vertical = 4.dp)

private fun Modifier.panelSurface(style: PanelStyle): Modifier =
    when (style) {
        PanelStyle.Flat -> this
        PanelStyle.Recessed -> recessed(outlined = false)
        PanelStyle.Outlined -> recessed(outlined = true)
    }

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

/** Les prochains titres de la file, en lieu des artistes similaires des maquettes. */
@Composable
private fun UpNext(tracks: List<Track>) {
    Column(verticalArrangement = Arrangement.spacedBy(VotDimens.space8)) {
        Text(stringResource(R.string.sleeve_up_next), style = DeckLabelTextStyle, color = VinylTextMuted)
        if (tracks.isEmpty()) {
            Text(stringResource(R.string.sleeve_empty), style = MaterialTheme.typography.bodySmall, color = VinylTextMuted)
        }
        tracks.take(UP_NEXT_COUNT).forEach { track ->
            Column {
                Text(track.name, style = MaterialTheme.typography.bodyMedium, color = VinylTextEmphasis, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artistNames, style = MaterialTheme.typography.bodySmall, color = VinylTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private const val UP_NEXT_COUNT = 4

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

/** Les paroles dans un cadre ; un toucher les range. */
@Composable
private fun LyricsPanel(
    lyricsState: LyricsState,
    nowPlaying: NowPlaying,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .clip(shape)
            .background(VinylSurfaceHigh)
            .border(1.dp, VinylOutline, shape)
            .clickable(onClickLabel = stringResource(R.string.player_lyrics_back), onClick = onBack),
    ) {
        LyricsBody(lyricsState, nowPlaying, onDismiss = onBack, compact = compact)
    }
}
