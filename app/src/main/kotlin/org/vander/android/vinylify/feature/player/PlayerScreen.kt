package org.vander.android.vinylify.feature.player

import androidx.navigation.toRoute
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.EnterExitState
import org.vander.android.vinylify.navigation.PLAYER_DISC_KEY
import org.vander.android.vinylify.navigation.LocalPlayerCoverKey
import org.vander.android.vinylify.navigation.CRATE_TO_PLAYER_MS
import org.vander.android.vinylify.navigation.CRATE_COVER_KEY
import org.vander.android.vinylify.navigation.crateToPlayerEnter
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.compose.foundation.background
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.DeckTitleTextStyle
import org.vander.android.vinylify.designsystem.VinylOutline
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import android.content.res.Configuration
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.displayCutoutPadding
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.feature.lyrics.LyricsBody
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.R
import org.vander.android.vinylify.util.largeCoverRequest
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.component.SpinningDisc
import org.vander.android.vinylify.designsystem.component.coverHiddenArc
import org.vander.android.vinylify.feature.lyrics.LyricsState
import org.vander.android.vinylify.feature.lyrics.LyricsViewModel
import org.vander.android.vinylify.feature.lyrics.lineAt
import org.vander.android.vinylify.designsystem.component.Tonearm
import org.vander.android.vinylify.designsystem.component.rememberNeedleContact
import org.vander.android.vinylify.designsystem.component.tonearmDrag
import org.vander.android.vinylify.designsystem.modifier.drawGrainOverlay
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import org.vander.android.vinylify.navigation.LocalDestinationScope
import org.vander.android.vinylify.navigation.PLAYER_COVER_KEY
import org.vander.android.vinylify.navigation.PLAYER_COVER_MS
import org.vander.android.vinylify.navigation.playerEnter
import org.vander.android.vinylify.navigation.playerExit
import org.vander.android.vinylify.navigation.sharedCover
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.android.NowPlaying

/**
 * Écran 06, **modale** : il vit à la racine du graphe, hors de `MainGraph`, donc `ScreenChrome`
 * ne lui donne ni dock ni MiniPlayer. Le `⌄` en haut à gauche encode ce registre.
 */
@Serializable
data class PlayerRoute(
    /** Ouvert par « Lecture » dans le Bac : il se referme de lui-même. Pas par le MiniPlayer, même sur le Bac. */
    val fromCrate: Boolean = false,
)

fun NavGraphBuilder.playerNavGraph(
    playerOwner: @Composable (NavBackStackEntry) -> PlayerViewModel,
    lyricsOwner: @Composable (NavBackStackEntry) -> LyricsViewModel,
    onClose: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
) {
    composable<PlayerRoute>(
        enterTransition = { if (targetState.toRoute<PlayerRoute>().fromCrate) crateToPlayerEnter() else playerEnter() },
        popExitTransition = { playerExit() },
        // La page suivante se superpose au Lecteur : il reste en place dessous, sans fondu.
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
    ) { entry ->
        val viewModel = playerOwner(entry)
        val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
        val isSaved by viewModel.isSaved.collectAsStateWithLifecycle()
        val neighbors by viewModel.neighbors.collectAsStateWithLifecycle()
        val lyricsState by lyricsOwner(entry).state.collectAsStateWithLifecycle()
        val upcoming by viewModel.upcoming.collectAsStateWithLifecycle()
        val trackInfo by viewModel.trackInfo.collectAsStateWithLifecycle()
        val savedById by viewModel.savedById.collectAsStateWithLifecycle()
        val queueJump by viewModel.queueJump.collectAsStateWithLifecycle()
        val layoutModel = hiltViewModel<LandscapeLayoutViewModel>(entry)
        val landscapeLayout by layoutModel.layout.collectAsStateWithLifecycle()
        val sleep by layoutModel.sleep.collectAsStateWithLifecycle()
        val fromCrate = remember(entry) { entry.toRoute<PlayerRoute>().fromCrate }
        val coverKey = if (fromCrate) CRATE_COVER_KEY else PLAYER_COVER_KEY
        // Venu du Bac par « Écouter » : le Lecteur se referme de lui-même, un instant après l'arrivée du disque,
        // mais pas sous le nez de la demande de permission micro.
        val vuPermissionPending = remember { mutableStateOf(false) }
        val currentClose by rememberUpdatedState(onClose)
        LaunchedEffect(entry) {
            if (!fromCrate) return@LaunchedEffect
            snapshotFlow { transition.currentState == EnterExitState.Visible }.first { it }
            delay(CRATE_RETURN_DELAY_MS)
            snapshotFlow { vuPermissionPending.value }.first { !it }
            currentClose()
        }
        CompositionLocalProvider(
            LocalDestinationScope provides this,
            LocalPlayerCoverKey provides coverKey,
            LocalVuPermissionPending provides vuPermissionPending,
        ) {
        PlayerScreen(
            // Pendant un saut dans la file, l'écran reste sur le titre de départ.
            nowPlaying = queueJump?.from ?: nowPlaying,
            riffle = queueJump?.covers,
            // `null` est un état à part entière (inconnu) : pas de repli par `?:` sur le titre traversé.
            isSaved = queueJump.let { if (it != null) it.fromSaved else isSaved },
            neighbors = neighbors,
            lyricsState = lyricsState,
            upcoming = upcoming,
            trackInfo = trackInfo,
            savedById = savedById,
            onOpenSleeve = viewModel::refreshUpcoming,
            onPlayUpcoming = viewModel::playUpcoming,
            onClose = onClose,
            onOpenLyrics = onOpenLyrics,
            onTogglePlayPause = viewModel::togglePlayPause,
            onSkipNext = viewModel::skipNext,
            onSkipPrevious = viewModel::skipPrevious,
            onPreviousTrack = viewModel::previousTrack,
            onSeek = viewModel::seekTo,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeat,
            onToggleSave = viewModel::toggleSave,
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            landscapeLayout = landscapeLayout,
            onLandscapeLayoutChange = layoutModel::update,
            sleep = sleep,
            onSleepMinutes = layoutModel::setSleepMinutes,
        )
        }
    }
}

@Composable
fun PlayerScreen(
    nowPlaying: NowPlaying?,
    isSaved: Boolean?,
    neighbors: CoverNeighbors,
    lyricsState: LyricsState,
    riffle: List<Sleeve>?,
    upcoming: List<Track>,
    trackInfo: TrackInfo = TrackInfo(),
    savedById: Map<TrackId, Boolean>,
    onOpenSleeve: () -> Unit,
    onPlayUpcoming: (Int) -> Unit,
    onClose: () -> Unit,
    onOpenLyrics: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    landscapeLayout: LandscapeLayout = LandscapeLayout(),
    onLandscapeLayoutChange: ((LandscapeLayout) -> LandscapeLayout) -> Unit = {},
    sleep: SleepTimerState = SleepTimerState(),
    onSleepMinutes: (Int) -> Unit = {},
) {
    // Dit à la platine de quel côté sortir la pochette quand un bouton change de titre.
    val skipAnimation = rememberSkipAnimationState()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // En paysage, seul le bouton PAROLES montre les paroles, sur place au lieu de leur modale. Gardé à la rotation.
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    val toggleLyrics = { showLyrics = !showLyrics }
    val screen =
        Modifier
            .fillMaxSize()
            // En paysage, les balayages changent la mise en page : on ferme en repassant en portrait.
            .then(if (landscape) Modifier else Modifier.verticalSwipe(onSwipeDown = onClose, onSwipeUp = onOpenLyrics))
            .background(MaterialTheme.colorScheme.background)
            // Pas de grain la nuit : sur l'ambre éclairé des VU, il ressortait trop.
            .drawGrainOverlay(alpha = if (landscape && landscapeLayout.format == LandscapeFormat.Night) NIGHT_GRAIN else 0.82f)
            .statusBarsPadding()
            .navigationBarsPadding()
            // En paysage, l'encoche de la caméra passe sur un côté.
            .displayCutoutPadding()

    if (landscape) HideSystemBars()

    if (nowPlaying == null) {
        Column(screen) {
            CloseButton(onClose, Modifier.padding(start = VotDimens.screenPadding))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.player_nothing_playing), color = VinylTextMuted)
            }
        }
        return
    }

    // Balayage de la pochette : gauche = suivant, droite = précédent. Les boutons du bas gardent
    // leur sens habituel (le précédent y redémarre le titre passé 3 s).
    // Position visée au bras, montrée aussi par les temps. Remise à zéro à chaque titre.
    val scrub = remember(nowPlaying.track) { ScrubState() }
    // Gardée après le relâchement jusqu'au nouvel état poussé, sinon le bras reviendrait un instant en arrière.
    LaunchedEffect(scrub, nowPlaying) { if (!scrub.dragging) scrub.positionMs = null }
    LaunchedEffect(scrub, scrub.dragging) {
        if (scrub.dragging) return@LaunchedEffect
        delay(SCRUB_HOLD_MS)
        scrub.positionMs = null
    }
    // Rangée d'office à chaque nouveau titre.
    var sleeveOpen by remember(nowPlaying.track) { mutableStateOf(false) }
    // Mêmes conditions que la descente du bras dans [PlayerTurntable].
    val sounding = rememberNeedleContact(down = !nowPlaying.isPaused && riffle == null && !scrub.dragging)
    BackHandler(enabled = sleeveOpen) { sleeveOpen = false }

    val turntable = @Composable { modifier: Modifier, coverModifier: Modifier ->
        PlayerTurntable(
            riffle = riffle,
            upcoming = upcoming,
            savedById = savedById,
            sleeveOpen = sleeveOpen,
            onSleeveChange = {
                sleeveOpen = it
                if (it) onOpenSleeve()
            },
            onPlayUpcoming = {
                sleeveOpen = false
                onPlayUpcoming(it)
            },
            nowPlaying = nowPlaying,
            neighbors = neighbors,
            scrub = scrub,
            onSeek = onSeek,
            lyricsState = lyricsState,
            onNext = onSkipNext,
            onPrevious = onPreviousTrack,
            skipAnimation = skipAnimation,
            modifier = modifier,
            coverModifier = coverModifier,
        )
    }
    val titleRow = @Composable { modifier: Modifier ->
        TrackTitleRow(nowPlaying, isSaved, riffle == null, onToggleSave, onOpenArtist, onOpenAlbum, modifier)
    }
    // Trois colonnes : le titre sur deux lignes, à la taille du nom de l'artiste (qui est à droite) et le cœur au coin de la platine.
    val title = @Composable { modifier: Modifier -> TrackTitle(nowPlaying, onOpenAlbum, modifier, maxLines = 2, style = MaterialTheme.typography.titleMedium) }
    val saveButton = @Composable { modifier: Modifier -> SaveButton(isSaved, riffle == null, onToggleSave, modifier) }
    val face = @Composable { modifier: Modifier ->
        PlayerFace(nowPlaying, if (riffle != null) 0L else scrub.positionMs, sounding, modifier)
    }
    val keys = @Composable { modifier: Modifier ->
        MechanicalKeys(
            playing = !nowPlaying.isPaused,
            shuffle = nowPlaying.shuffle,
            repeat = nowPlaying.repeat,
            onToggleShuffle = onToggleShuffle,
            onPrevious = {
                skipAnimation.expectPrevious()
                onSkipPrevious()
            },
            onTogglePlayPause = onTogglePlayPause,
            onNext = {
                skipAnimation.expectNext()
                onSkipNext()
            },
            onCycleRepeat = onCycleRepeat,
            modifier = modifier,
        )
    }

    if (landscape) {
        LandscapePlayer(
            layout = landscapeLayout,
            onLayoutChange = onLandscapeLayoutChange,
            nowPlaying = nowPlaying,
            lyricsState = lyricsState,
            trackInfo = trackInfo,
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            showLyrics = showLyrics,
            onToggleLyrics = toggleLyrics,
            scrubMs = if (riffle != null) 0L else scrub.positionMs,
            sounding = sounding,
            sleep = sleep,
            onSleepMinutes = onSleepMinutes,
            turntable = turntable,
            titleRow = titleRow,
            title = title,
            saveButton = saveButton,
            keys = keys,
            modifier = screen,
        )
        return
    }

    Column(screen) {
        CloseButton(onClose, Modifier.padding(start = VotDimens.screenPadding))
        // Deux blocs : platine + titre en haut, progression + boutons en bas. Le vide restant se répartit
        // au-dessus de la platine, entre les deux blocs et sous les boutons.
        Spacer(Modifier.height(VotDimens.space20))
        turntable(Modifier.fillMaxWidth().padding(horizontal = VotDimens.deckMargin).aspectRatio(Deck.WIDTH / Deck.HEIGHT), Modifier)
        Spacer(Modifier.height(VotDimens.space12))
        titleRow(Modifier.padding(horizontal = VotDimens.screenPadding))
        Spacer(Modifier.height(VotDimens.space12))
        Spacer(Modifier.weight(0.4f))
        face(Modifier.padding(horizontal = VotDimens.screenPadding))
        Spacer(Modifier.height(VotDimens.space14))
        keys(Modifier.padding(horizontal = VotDimens.screenPadding))

        Spacer(Modifier.weight(1.0f))
        TextButton(onClick = onOpenLyrics, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.player_open_lyrics).uppercase(), style = DeckLabelTextStyle, color = VinylTextMuted)
        }
    }
}

/** Masque les barres système (état et navigation) tant que le Lecteur est affiché ; un balayage depuis un bord les montre un instant. */
@Composable
private fun HideSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window ?: return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
private fun CloseButton(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClose, modifier = modifier) {
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = stringResource(R.string.content_desc_close_player),
            tint = VinylTextEmphasis,
        )
    }
}

@Composable
private fun TrackTitleRow(
    nowPlaying: NowPlaying,
    isSaved: Boolean?,
    canToggleSave: Boolean,
    onToggleSave: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            // Inerte tant que l'ID manque (fichier local, publicité) : rien vers quoi naviguer.
            val artistId = nowPlaying.artistId
            TrackTitle(nowPlaying, onOpenAlbum)
            Text(
                nowPlaying.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = VinylTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = artistId != null) { artistId?.let(onOpenArtist) },
            )
        }
        SaveButton(isSaved, canToggleSave, onToggleSave)
    }
}

/** Le titre, qui ouvre l'album ; inerte tant que l'ID manque (fichier local, publicité). */
@Composable
private fun TrackTitle(
    nowPlaying: NowPlaying,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    style: TextStyle = DeckTitleTextStyle,
) {
    val albumId = nowPlaying.albumId
    Text(
        nowPlaying.title,
        style = style,
        color = VinylTextEmphasis,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clickable(enabled = albumId != null) { albumId?.let(onOpenAlbum) },
    )
}

@Composable
private fun SaveButton(
    isSaved: Boolean?,
    canToggleSave: Boolean,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Toujours affiché : tant que l'état est inconnu, le cœur est vide et un tap le relit.
    val saved = isSaved == true
    // Inerte pendant un saut : il agirait sur un titre qui n'est pas celui affiché.
    IconButton(onClick = onToggleSave, enabled = canToggleSave, modifier = modifier) {
        Icon(
            if (saved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription =
                stringResource(if (saved) R.string.content_desc_remove_from_library else R.string.content_desc_save_to_library),
            tint = if (saved) VinylCopper else VinylTextSecondary,
        )
    }
}

/** Attente maximale du nouvel état après un `seekTo` parti du bras. */
private const val SCRUB_HOLD_MS = 1_500L
private const val NIGHT_GRAIN = 0f

/** Attente, une fois le Lecteur arrivé depuis le Bac, avant qu'il ne redescende. */
private const val CRATE_RETURN_DELAY_MS = 1_000L

/** Déplacement du bras en cours, ou tout juste terminé. */
@Stable
private class ScrubState {
    /** Position visée ; `null` quand la platine suit la lecture. */
    var positionMs by mutableStateOf<Long?>(null)
    var dragging by mutableStateOf(false)

    /** Bras déplacé à l'arrêt : il reste au-dessus du sillon choisi. */
    var held by mutableStateOf(false)
}

/**
 * Platine du Lecteur : le disque reste en place, seule la pochette tourne au balayage de [CrateFlip]
 * (le geste doit partir de la pochette). Le bras, par-dessus, reste en place lui aussi, comme
 * la base d'une vraie platine ; le déplacer avance ou recule le titre, en lecture comme à l'arrêt.
 *
 * Toutes les cotes viennent de [VotDimens.Deck], mises à l'échelle de la largeur disponible.
 */
@Composable
private fun PlayerTurntable(
    riffle: List<Sleeve>?,
    upcoming: List<Track>,
    savedById: Map<TrackId, Boolean>,
    sleeveOpen: Boolean,
    onSleeveChange: (Boolean) -> Unit,
    onPlayUpcoming: (Int) -> Unit,
    nowPlaying: NowPlaying,
    neighbors: CoverNeighbors,
    scrub: ScrubState,
    onSeek: (Long) -> Unit,
    lyricsState: LyricsState,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    skipAnimation: SkipAnimationState,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    val position = rememberLivePosition(nowPlaying)
    val shown = scrub.positionMs ?: position
    val progress = if (nowPlaying.durationMs > 0) shown.toFloat() / nowPlaying.durationMs else 0f
    val currentProgress by rememberUpdatedState(progress)
    val currentSeek by rememberUpdatedState(onSeek)
    val paused by rememberUpdatedState(nowPlaying.isPaused)
    // La reprise repose le bras : la pause suivante le renverra au repos.
    LaunchedEffect(scrub, nowPlaying.isPaused) { if (!nowPlaying.isPaused) scrub.held = false }
    // Course de la pochette (0 = au repos, 1 = sortie) : l'ombre qu'elle porte sur le disque s'efface avec elle.
    val slide = remember { mutableFloatStateOf(0f) }

    // Sortie de la sous-pochette, de 0 à 1.
    val sleeve = animateFloatAsState(if (sleeveOpen) 1f else 0f, tween(SLEEVE_MS, easing = SLEEVE_EASING), label = "sleeve")
    // Vrai tant qu'elle n'est pas entièrement rentrée : elle reste alors au-dessus du bras.
    val sleeveOut by remember { derivedStateOf { sleeve.value > 0.001f } }
    val haptic = LocalHapticFeedback.current
    val setSleeve = { open: Boolean ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSleeveChange(open)
    }
    val density = LocalDensity.current

    // En fin de titre le bras passe devant le bord de la sous-pochette : un appui à cet endroit la sort quand même.
    var deckWidthPx by remember { mutableFloatStateOf(0f) }
    val currentSetSleeve by rememberUpdatedState(setSleeve)
    val canOpen by rememberUpdatedState(!sleeveOpen && riffle == null)
    val armDrag =
        Modifier.tonearmDrag(
            enabled = nowPlaying.durationMs > 0 && !sleeveOpen && riffle == null,
            key = nowPlaying.track to nowPlaying.durationMs,
            progress = { currentProgress.takeIf { !paused || scrub.held } },
            onDrag = {
                scrub.dragging = true
                scrub.positionMs = (it * nowPlaying.durationMs).toLong()
            },
            onRelease = {
                scrub.positionMs?.let(currentSeek)
                scrub.held = paused
                scrub.dragging = false
            },
            onCancel = {
                scrub.positionMs = null
                scrub.dragging = false
            },
            onTap = { if (canOpen && sleeveRegion(deckWidthPx).contains(it)) currentSetSleeve(true) },
        )

    // Au-dessus du titre : la pochette qui tourne déborde de la platine par le bas.
    // [modifier] en fixe la taille, au rapport Deck.WIDTH / Deck.HEIGHT.
    BoxWithConstraints(
        modifier
            .zIndex(1f)
            .onSizeChanged { deckWidthPx = it.width.toFloat() }
            .then(armDrag)
            .sleeveTap(
                enabled = !sleeveOpen && riffle == null,
                region = ::sleeveRegion,
                onTap = { setSleeve(true) },
            ),
    ) {
        val unit = maxWidth / Deck.WIDTH
        val cover = unit * Deck.COVER
        val coverTop = unit * (Deck.COVER_BOTTOM - Deck.COVER)
        val unitPx = with(density) { unit.toPx() }
        val motion = rememberPlatterMotion(playing = !nowPlaying.isPaused)
        Platter(motion, playing = !nowPlaying.isPaused, modifier = Modifier.matchParentSize())
        TurntableDisc(
            disc = unit * Deck.VINYL,
            albumName = nowPlaying.album,
            track = nowPlaying.track,
            spinning = !nowPlaying.isPaused,
            // Lue au moment du swap : la position est celle de cet instant, pas celle de la dernière image.
            currentLyric = { lyricsState.lineAt(interpolatePosition(nowPlaying)) },
            shadowAlpha = { 1f - maxOf(slide.floatValue, sleeve.value) },
            modifier =
                Modifier.offset(
                    x = unit * (Deck.DISC_RIGHT - Deck.PLATTER_RIM - Deck.VINYL),
                    y = unit * (Deck.DISC_BOTTOM - Deck.PLATTER_RIM - Deck.VINYL),
                ),
        )
        InnerSleeve(
            tracks = upcoming,
            savedById = savedById,
            progress = { sleeve.value },
            open = sleeveOut,
            onClose = { setSleeve(false) },
            onPlay = onPlayUpcoming,
            modifier =
                Modifier
                    .zIndex(if (sleeveOut) 1f else 0f)
                    .layout { measurable, constraints ->
                        // Rentrée, la feuille tient dans la pochette ; elle grandit en sortant.
                        val out = sleeve.value
                        fun between(
                            from: Float,
                            to: Float,
                        ) = ((from + (to - from) * out) * unitPx).roundToInt()
                        val width = between(Deck.COVER, Deck.SLEEVE_WIDTH)
                        val height = between(Deck.COVER - 2 * Deck.SLEEVE_INSET, Deck.SLEEVE_HEIGHT)
                        val sheet = measurable.measure(Constraints.fixed(width, height))
                        layout(constraints.minWidth, constraints.minHeight) {
                            sheet.place(
                                between(Deck.SLEEVE_IN, Deck.SLEEVE_OUT),
                                between(Deck.COVER_BOTTOM - Deck.COVER + Deck.SLEEVE_INSET, Deck.SLEEVE_TOP),
                            )
                        }
                    },
        )
        CrateFlip(
            current =
                Sleeve(
                    trackKey = nowPlaying.track,
                    coverUrl = spotifyImageUrl(nowPlaying.coverImageUri),
                    title = nowPlaying.title,
                    artist = nowPlaying.artist,
                    album = nowPlaying.album,
                ),
            neighbors = neighbors,
            onNext = onNext,
            onPrevious = onPrevious,
            skipAnimation = skipAnimation,
            slideFraction = slide,
            riffle = riffle,
            modifier =
                Modifier
                    .zIndex(if (sleeveOut) 2f else 0f)
                    .offset {
                        IntOffset(
                            (-Deck.COVER_ASIDE * sleeve.value * unitPx).roundToInt(),
                            ((Deck.COVER_BOTTOM - Deck.COVER) * unitPx).roundToInt(),
                        )
                    }.sharedCover(LocalPlayerCoverKey.current, playerFlightMs(), flyOnLeave = false)
                    .size(cover)
                    .then(coverModifier),
        ) { shown ->
            TurntableCover(cover = cover, coverUrl = shown.coverUrl)
        }
        if (sleeveOpen) {
            // Ce qui reste de la pochette la range, au toucher ou en la repoussant ; elle ne tourne plus.
            val close = stringResource(R.string.sleeve_close)
            Box(
                Modifier
                    .zIndex(3f)
                    .offset(y = coverTop)
                    .size(unit * (Deck.COVER - Deck.COVER_ASIDE), cover)
                    .pointerInput(Unit) {
                        var dragged = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragged = 0f },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                dragged += delta
                            },
                            onDragEnd = { if (dragged < 0f) onSleeveChange(false) },
                        )
                    }.clickable(onClickLabel = close) { setSleeve(false) },
            )
        }
        Tonearm(
            progress = progress,
            // Relevé pendant qu'on change de disque.
            playing = !nowPlaying.isPaused && riffle == null,
            modifier = Modifier.matchParentSize(),
            held = scrub.held && riffle == null,
            dragged = scrub.dragging,
        )
        if (sleeveOpen) return@BoxWithConstraints
        // Sans barre de progression, c'est par là que TalkBack lit et règle la position.
        val label = stringResource(R.string.content_desc_playback_position)
        val times = stringResource(R.string.playback_position_state, formatTime(shown), formatTime(nowPlaying.durationMs))
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(maxWidth - cover)
                .fillMaxHeight()
                // Au repos, le bras longe le bord de l'écran : sans cela, le tirer ferait « retour ».
                // Android n'exempte que 200 dp par bord, d'où une bande limitée à la course du bras.
                .systemGestureExclusion { bounds ->
                    val height = bounds.size.height.toFloat()
                    Rect(0f, height * ARM_STRIP_TOP, bounds.size.width.toFloat(), height * ARM_STRIP_BOTTOM)
                }.semantics {
                    contentDescription = label
                    stateDescription = times
                    progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f, SEEK_STEPS)
                    setProgress { target ->
                        currentSeek((target.coerceIn(0f, 1f) * nowPlaying.durationMs).toLong())
                        true
                    }
                },
        )
        // Le bord de la sous-pochette, annoncé à part pour TalkBack ; le toucher passe par sleeveTap.
        val show = stringResource(R.string.sleeve_open)
        Box(
            Modifier
                .offset(x = cover, y = coverTop)
                .size(unit * Deck.SLEEVE_IN, cover)
                .semantics {
                    contentDescription = show
                    role = Role.Button
                    onClick {
                        setSleeve(true)
                        true
                    }
                },
        )
    }
}

/** Crans proposés à TalkBack : un pas de 5 % du titre. */
private const val SEEK_STEPS = 19

/** Zone dont le toucher sort la sous-pochette, pour une platine large de [width] pixels. */
private fun sleeveRegion(width: Float): Rect {
    val px = width / Deck.WIDTH
    return Rect(Deck.SLEEVE_TOUCH_FROM * px, (Deck.COVER_BOTTOM - Deck.COVER) * px, Deck.SLEEVE_TOUCH_TO * px, Deck.COVER_BOTTOM * px)
}

private const val SLEEVE_MS = 700
private val SLEEVE_EASING = CubicBezierEasing(0.25f, 0.9f, 0.3f, 1f)

/** Bande du bord droit prise au geste système, en parts de la hauteur de la platine. */
private const val ARM_STRIP_TOP = 0.2f
private const val ARM_STRIP_BOTTOM = 0.8f

private const val GROOVE_RING_RADIUS = 0.83f

private val CoverShape = RoundedCornerShape(4.dp)
private val COVER_ELEVATION = 18.dp

/** Ombre de la pochette sur le disque : opacité au bord, et portée en part du diamètre du disque. */
private const val COVER_SHADOW_ALPHA = 0.9f
private const val COVER_SHADOW_REACH_RATIO = 0.24f

/** Arc maximal du texte gravé ; en dessous de 150° il peut tenir entièrement derrière la pochette. */
private const val GROOVE_TEXT_MAX_ARC_DEGREES = 150f

private val HIDDEN_ARC =
    coverHiddenArc(Deck.DISC_OVERHANG_RATIO, GROOVE_RING_RADIUS, GROOVE_TEXT_MAX_ARC_DEGREES)

/**
 * Le disque, immobile dans son cadre, de diamètre [disc] : il passe derrière la pochette
 * et dépasse à droite de [Deck.DISC_OVERHANG_RATIO]. Le nom de l'album, ou la ligne de
 * paroles en cours, est gravé sur un sillon et tourne avec lui.
 *
 * @param shadowAlpha opacité de l'ombre de la pochette sur le disque, lue au dessin : elle baisse
 *   quand la pochette s'éloigne.
 */
@Composable
private fun TurntableDisc(
    disc: Dp,
    albumName: String,
    track: Any?,
    spinning: Boolean,
    currentLyric: () -> String?,
    shadowAlpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    SpinningDisc(
        spinning = spinning,
        grooveText = albumName,
        // Bande lisse extérieure, centrée à droite : c'est la seule partie du disque hors de la pochette.
        grooveTextRadius = GROOVE_RING_RADIUS,
        grooveTextAngleDegrees = 0f,
        // La ligne de paroles ne remplace le nom de l'album que lorsque le texte est derrière la pochette.
        grooveTextMaxArcDegrees = GROOVE_TEXT_MAX_ARC_DEGREES,
        hiddenArc = HIDDEN_ARC,
        swappedGrooveText = currentLyric,
        // Nouveau titre : le nom de l'album revient tout de suite, tant que les paroles n'ont pas commencé.
        resetKey = track,
        modifier = modifier.sharedCover(PLAYER_DISC_KEY, playerFlightMs(), flyOnLeave = false).size(disc),
    )
    // Ombre de la pochette sur le disque. À part, donc fixe : le disque tourne, pas l'ombre. Limitée
    // au disque, car au-delà de la pochette il n'y a rien sur quoi la porter. Lumière en haut à gauche.
    Canvas(modifier.size(disc).graphicsLayer { alpha = shadowAlpha() }) {
        val edge = size.width * (1f - Deck.DISC_OVERHANG_RATIO)
        clipPath(Path().apply { addOval(Rect(Offset.Zero, size)) }) {
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = COVER_SHADOW_ALPHA),
                    1f to Color.Transparent,
                    startX = edge,
                    endX = edge + size.width * COVER_SHADOW_REACH_RATIO,
                ),
            )
        }
    }
}

/** La pochette, posée au-dessus du disque : ombre portée, puis arête éclairée par le haut à gauche. */
/** Durée du vol de la pochette et du disque : celle du Bac quand on en vient, celle du MiniPlayer sinon. */
@Composable
private fun playerFlightMs(): Int = if (LocalPlayerCoverKey.current == CRATE_COVER_KEY) CRATE_TO_PLAYER_MS else PLAYER_COVER_MS

@Composable
private fun TurntableCover(
    cover: Dp,
    coverUrl: String?,
) {
    AsyncImage(
        // Sans image d'attente : préchargée, la pochette vient aussitôt de la mémoire.
        model = largeCoverRequest(LocalContext.current, coverUrl),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier
                .size(cover)
                .shadow(COVER_ELEVATION, CoverShape, ambientColor = Color.Black, spotColor = Color.Black)
                .drawWithContent {
                    drawContent()
                    drawRoundRect(
                        brush =
                            Brush.linearGradient(
                                0f to Color.White.copy(alpha = 0.30f),
                                0.5f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.35f),
                            ),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }.clip(CoverShape),
    )
}

/** Façade : voyant, compteur et durée. [scrubMs], position visée au bras, prend le pas quand elle est renseignée. */
@Composable
internal fun PlayerFace(
    nowPlaying: NowPlaying,
    scrubMs: Long?,
    sounding: Boolean,
    modifier: Modifier = Modifier,
) {
    val position = rememberLivePosition(nowPlaying)
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .background(VinylSurfaceHigh, shape)
            .border(1.dp, VinylOutline, shape)
            .padding(VotDimens.space10),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VotDimens.space8)) {
            TapeCounterRow(
                positionMs = scrubMs ?: position,
                duration = formatTime(nowPlaying.durationMs),
                playing = !nowPlaying.isPaused,
            )
            VuMeters(playing = !nowPlaying.isPaused, sounding = sounding, track = nowPlaying.track)
        }
    }
}

internal fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1_000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

