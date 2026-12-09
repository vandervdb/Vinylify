package org.vander.android.vinylify.feature.crate

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.SpotifyTrackCover
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.data.crate.CrateSource
import org.vander.android.vinylify.data.crate.RecordKind
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.GrooveFontFamily
import org.vander.android.vinylify.designsystem.ListTitleTextStyle
import org.vander.android.vinylify.designsystem.VinylArmMetal
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylFeedbackErrorText
import org.vander.android.vinylify.designsystem.VinylOnCopper
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextPrimary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.withNumerals

private val Halo = Color(0xFFB0542E)
private val ChipSelected = Color(0xFF34251F)
private val ChipBorder = Color(0xFF3A4454)
private val ChipShape = RoundedCornerShape(percent = 50)
private val KeyShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
private val KEY_TRAVEL = 5.dp
private val ITEM_WIDTH = 88.dp
private val THUMBNAIL = 56.dp
private const val DISABLED_ALPHA = 0.4f

/** Les trois sélections, dans l'ordre des boutons. */
private val SOURCES = listOf(CrateSource.Liked, CrateSource.Playlists, CrateSource.Forgotten)

@Composable
fun CrateScreen(
    state: CrateUiState,
    onSelect: (CrateSource) -> Unit,
    onPlace: (String) -> Unit,
    onStep: (Int) -> Unit,
    onDraw: () -> Unit,
    onDrawn: () -> Unit,
    onListen: () -> Unit,
    onRetry: () -> Unit,
    openPlayer: Flow<Unit>,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberCrateMotion()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Le titre est lancé : le disque sort d'abord de sa pochette, puis le Lecteur s'ouvre depuis là.
    LaunchedEffect(openPlayer) {
        openPlayer.collect {
            motion.pullDisc()
            onOpenPlayer()
        }
    }
    Column(
        modifier
            .fillMaxSize()
            .drawBehind {
                // Halo cuivré en ellipse, qui descend du haut de l'écran.
                val radius = size.width * 0.65f
                val center = Offset(size.width / 2, 0f)
                scale(scaleX = 1f, scaleY = size.height * 0.42f / radius, pivot = center) {
                    drawCircle(Brush.radialGradient(listOf(Halo.copy(alpha = 0.75f), Halo.copy(alpha = 0f)), center, radius), radius, center)
                }
            }.statusBarsPadding()
            // Petits écrans et grandes polices : tout reste atteignable en faisant défiler.
            .verticalScroll(rememberScrollState())
            .padding(vertical = VotDimens.space14),
        verticalArrangement = Arrangement.spacedBy(VotDimens.space14),
    ) {
        val stage = @Composable { m: Modifier ->
            CrateStage(
                records = state.records,
                current = state.current,
                riffle = state.riffle,
                onDrawn = onDrawn,
                onStep = onStep,
                motion = motion,
                modifier = m,
            )
        }
        val keys = @Composable {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(VotDimens.space10),
            ) {
                DrawKey(enabled = state.canDraw, onClick = onDraw, modifier = Modifier.weight(1f).fillMaxHeight())
                ListenButton(enabled = state.current != null && !state.busy, onClick = onListen, modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
        if (landscape) {
            // Paysage : titre, pastilles et compte sur une ligne ; le bac à gauche, le disque posé et les touches à droite.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = VotDimens.space20),
                horizontalArrangement = Arrangement.spacedBy(VotDimens.space14),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CrateTitle()
                SourceButtons(state, onSelect, Modifier.weight(1f))
                if (!state.loading) CrateCount(state)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = VotDimens.space20),
                horizontalArrangement = Arrangement.spacedBy(VotDimens.space20),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stage(Modifier.weight(1f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VotDimens.space14)) {
                    Caption(state, horizontalPadding = 0.dp)
                    keys()
                    state.problem?.let { Problem(it, onRetry) }
                }
            }
        } else {
            Header(state)
            SourceButtons(state, onSelect)
            stage(Modifier.padding(horizontal = VotDimens.space20))
            Caption(state)
            Box(Modifier.padding(horizontal = VotDimens.space20)) { keys() }
            state.problem?.let { Problem(it, onRetry) }
        }
        if (state.listOpen) Shelf(state, onPlace)
    }
}

@Composable
private fun Header(state: CrateUiState) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = VotDimens.space20),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        CrateTitle()
        if (!state.loading) CrateCount(state)
    }
}

@Composable
private fun CrateTitle() {
    Text(
        stringResource(R.string.nav_label_crate),
        fontFamily = GrooveFontFamily,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        color = VinylTextEmphasis,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun CrateCount(state: CrateUiState) {
    val count = state.records.size
    Text(
        pluralStringResource(countLabel(state.source), count, count).uppercase(),
        style = DeckLabelTextStyle,
        color = VinylTextMuted,
    )
}

@Composable
private fun SourceButtons(
    state: CrateUiState,
    onSelect: (CrateSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val group = stringResource(R.string.crate_sources)
    val opened = stringResource(R.string.crate_list_open)
    val closed = stringResource(R.string.crate_list_closed)
    Row(
        modifier
            .horizontalScroll(rememberScrollState())
            .then(if (modifier == Modifier) Modifier.padding(horizontal = VotDimens.space20) else Modifier)
            .semantics { contentDescription = group },
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space8),
    ) {
        SOURCES.forEach { source ->
            val chosen = source == state.source
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(ChipShape)
                    .background(if (chosen) ChipSelected else Color.Transparent)
                    .border(1.dp, if (chosen) VinylCopper else ChipBorder, ChipShape)
                    .clickable(enabled = !state.busy, role = Role.Button) { onSelect(source) }
                    .semantics {
                        selected = chosen
                        stateDescription = if (chosen && state.listOpen) opened else closed
                    }.padding(horizontal = VotDimens.space14),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(buttonLabel(source)),
                    style = ListTitleTextStyle.copy(fontSize = 13.sp),
                    color = if (chosen) VinylCopperSoft else VinylTextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Titre du disque posé, puis ses artistes et sa dernière écoute ; ou ce qui l'empêche d'être là. */
@Composable
private fun Caption(
    state: CrateUiState,
    horizontalPadding: Dp = VotDimens.space20,
) {
    val record = state.current
    val title =
        when {
            state.busy -> stringResource(R.string.crate_riffling)
            record != null -> record.title
            state.loading -> stringResource(R.string.crate_loading)
            state.problem == CrateProblem.Refresh -> stringResource(R.string.crate_failed)
            else -> stringResource(emptyTitle(state.source))
        }
    val detail =
        if (state.busy) {
            ""
        } else if (record == null && state.loading) {
            state.progress?.let { stringResource(R.string.crate_loading_progress, it.loaded, it.total) }.orEmpty()
        } else if (record != null) {
            val about =
                if (record.kind == RecordKind.Playlist) {
                    pluralStringResource(R.plurals.library_sub_liked, record.trackCount, record.trackCount)
                } else {
                    record.subtitle.orEmpty()
                }
            listOf(about, status(ageOf(record.lastPlayedAtMs, state.nowMs))).filter { it.isNotBlank() }.joinToString(" · ")
        } else if (!state.loading && state.problem == null) {
            stringResource(emptyHint(state.source))
        } else {
            ""
        }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            // Pas d'annonce pendant le chargement : le compte changerait sans cesse.
            .semantics(mergeDescendants = true) { if (!state.loading) liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            fontFamily = GrooveFontFamily,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            color = VinylTextEmphasis,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            detail.withNumerals(),
            style = MaterialTheme.typography.bodySmall,
            color = VinylTextMuted,
            textAlign = TextAlign.Center,
            minLines = 1,
        )
    }
}

/** « PIOCHER » : une touche argentée de platine, qui s'enfonce sous le doigt. */
@Composable
private fun DrawKey(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val label = stringResource(R.string.crate_draw)
    Box(
        modifier
            .heightIn(min = 48.dp + KEY_TRAVEL)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.matchParentSize().padding(top = KEY_TRAVEL).background(Color.Black, KeyShape))
        Row(
            Modifier
                .fillMaxSize()
                .padding(bottom = KEY_TRAVEL)
                .offset(y = if (pressed) KEY_TRAVEL - 1.dp else 0.dp)
                .background(Brush.verticalGradient(listOf(VinylArmMetal, VinylArmMetalDim)), KeyShape),
            horizontalArrangement = Arrangement.spacedBy(VotDimens.space8, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Shuffle, contentDescription = null, tint = VinylSurfaceHigh, modifier = Modifier.size(20.dp))
            Text(label, style = DeckLabelTextStyle.copy(fontSize = 11.sp), color = VinylSurfaceHigh, maxLines = 1)
        }
    }
}

@Composable
private fun ListenButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .padding(bottom = KEY_TRAVEL)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(ChipShape)
            .background(VinylCopper)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space8, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = VinylOnCopper, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.action_listen), style = MaterialTheme.typography.labelLarge, color = VinylOnCopper, maxLines = 1)
    }
}

@Composable
private fun Problem(
    problem: CrateProblem,
    onRetry: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = VotDimens.space20)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (problem == CrateProblem.Refresh) R.string.crate_refresh_failed else R.string.crate_play_failed),
            style = MaterialTheme.typography.bodySmall,
            color = VinylFeedbackErrorText,
            textAlign = TextAlign.Center,
        )
        if (problem == CrateProblem.Refresh) {
            Box(
                Modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onRetry).padding(horizontal = VotDimens.space14),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.snack_retry), style = MaterialTheme.typography.labelMedium, color = VinylCopperSoft)
            }
        }
    }
}

/** La sélection en ligne, de l'écoute la plus ancienne à la plus récente. */
@Composable
private fun Shelf(
    state: CrateUiState,
    onPlace: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VotDimens.space8)) {
        Column(Modifier.padding(horizontal = VotDimens.space20)) {
            Text(
                stringResource(listTitle(state.source)),
                fontFamily = GrooveFontFamily,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                color = VinylTextPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.crate_list_order), style = MaterialTheme.typography.bodySmall, color = VinylTextMuted)
        }
        // Une position de défilement par sélection.
        key(state.source) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VotDimens.space20),
                horizontalArrangement = Arrangement.spacedBy(VotDimens.space12),
            ) {
                items(state.records, key = { it.key }) { record -> ShelfItem(record, state.nowMs, !state.busy, onPlace) }
            }
        }
    }
}

@Composable
private fun ShelfItem(
    record: CrateRecord,
    nowMs: Long,
    enabled: Boolean,
    onPlace: (String) -> Unit,
) {
    val note = note(ageOf(record.lastPlayedAtMs, nowMs))
    val description = stringResource(R.string.content_desc_place_on_crate, record.title, note)
    Column(
        Modifier
            .width(ITEM_WIDTH)
            .clickable(enabled = enabled, role = Role.Button) { onPlace(record.key) }
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                if (!enabled) disabled()
                onClick {
                    onPlace(record.key)
                    true
                }
            },
    ) {
        SpotifyTrackCover(
            modifier = Modifier.size(THUMBNAIL).clip(RoundedCornerShape(VotDimens.radiusSleeve)),
            model = record.coverUrl,
        )
        Text(
            record.title,
            style = ListTitleTextStyle.copy(fontSize = 13.sp, lineHeight = 17.sp),
            color = VinylTextEmphasis,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = VotDimens.space4),
        )
        Text(note.withNumerals(), style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp), color = VinylCopperSoft, maxLines = 2)
    }
}

/** Sous le titre du disque posé : « pas écouté depuis 7 mois ». */
@Composable
private fun status(age: Age): String =
    when (age) {
        Age.Never -> stringResource(R.string.crate_status_never)
        Age.Today -> stringResource(R.string.crate_status_today)
        is Age.Days -> pluralStringResource(R.plurals.crate_status_days, age.count, age.count)
        else -> stringResource(R.string.crate_status_since, note(age))
    }

/** Dans la liste : l'ancienneté seule. */
@Composable
private fun note(age: Age): String =
    when (age) {
        Age.Never -> stringResource(R.string.crate_note_never)
        Age.Today -> stringResource(R.string.crate_note_today)
        is Age.Days -> pluralStringResource(R.plurals.crate_age_days, age.count, age.count)
        is Age.Weeks -> pluralStringResource(R.plurals.crate_age_weeks, age.count, age.count)
        is Age.Months -> pluralStringResource(R.plurals.crate_age_months, age.count, age.count)
        is Age.Years -> pluralStringResource(R.plurals.crate_age_years, age.count, age.count)
    }

@StringRes
private fun buttonLabel(source: CrateSource): Int =
    when (source) {
        CrateSource.Liked -> R.string.crate_button_liked
        CrateSource.Playlists -> R.string.crate_button_playlists
        CrateSource.Forgotten -> R.string.crate_button_forgotten
    }

private fun countLabel(source: CrateSource): Int =
    when (source) {
        CrateSource.Liked -> R.plurals.crate_count_liked
        CrateSource.Playlists -> R.plurals.crate_count_playlists
        CrateSource.Forgotten -> R.plurals.crate_count_forgotten
    }

@StringRes
private fun listTitle(source: CrateSource): Int =
    when (source) {
        CrateSource.Liked -> R.string.crate_list_liked
        CrateSource.Playlists -> R.string.crate_list_playlists
        CrateSource.Forgotten -> R.string.crate_list_forgotten
    }

@StringRes
private fun emptyTitle(source: CrateSource): Int =
    when (source) {
        CrateSource.Liked -> R.string.crate_empty_liked
        CrateSource.Playlists -> R.string.crate_empty_playlists
        CrateSource.Forgotten -> R.string.crate_empty_forgotten
    }

@StringRes
private fun emptyHint(source: CrateSource): Int =
    when (source) {
        CrateSource.Liked -> R.string.crate_empty_liked_hint
        CrateSource.Playlists -> R.string.crate_empty_playlists_hint
        CrateSource.Forgotten -> R.string.crate_empty_forgotten_hint
    }
