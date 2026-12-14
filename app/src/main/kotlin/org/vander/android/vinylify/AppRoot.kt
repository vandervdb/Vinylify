package org.vander.android.vinylify

import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import org.vander.android.vinylify.feature.artist.ArtistRoute
import org.vander.android.vinylify.feature.album.AlbumRoute
import org.vander.android.vinylify.feature.MediaLinks
import org.vander.android.vinylify.feature.LocalMediaLinks
import org.vander.android.vinylify.navigation.SideRail
import org.vander.android.vinylify.navigation.RailInset
import org.vander.android.vinylify.feature.player.HideSystemBars
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.BoxScope
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.vander.android.vinylify.designsystem.VinylInk
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.component.VinylSnackTone
import org.vander.android.vinylify.designsystem.component.VinylSnackbarData
import org.vander.android.vinylify.designsystem.component.VinylSnackbarHost
import org.vander.android.vinylify.designsystem.component.VinylSnackbarHostState
import org.vander.android.vinylify.designsystem.component.rememberVinylSnackbarHostState
import org.vander.android.vinylify.designsystem.modifier.drawGrainOverlay
import org.vander.android.vinylify.feature.connection.ConnectionRoute
import org.vander.android.vinylify.feature.connection.SessionViewModel
import org.vander.android.vinylify.feature.player.MiniPlayer
import org.vander.android.vinylify.feature.player.PlayerRoute
import org.vander.android.vinylify.feature.player.PlayerViewModel
import org.vander.android.vinylify.feature.player.PlaylistPickerHost
import org.vander.android.vinylify.navigation.AppNavHost
import org.vander.android.vinylify.navigation.BottomBar
import org.vander.android.vinylify.navigation.LocalDestinationScope
import org.vander.android.vinylify.navigation.LocalSharedTransitionScope
import org.vander.android.vinylify.navigation.MainGraph
import org.vander.android.vinylify.navigation.NavItem
import org.vander.android.vinylify.navigation.PLAYER_CLOSE_MS
import org.vander.android.vinylify.navigation.PLAYER_COVER_MS
import org.vander.android.vinylify.navigation.ScreenChrome
import org.vander.android.vinylify.navigation.navigateToTab
import org.vander.android.vinylify.navigation.screenChrome
import org.vander.spotify.auth.SessionState

/**
 * Racine de composition : possède le `NavController` et le snackbar, et passe à [MainShell]
 * ce qu'il faut pour la mise en page.
 *
 * Appelée une fois la session restaurée (le splash tient jusque-là, voir `MainActivity`) : la
 * destination de départ dépend de sa réponse et ne doit pas changer ensuite.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppRoot(session: SessionViewModel) {
    val navController = rememberNavController()
    val backEntry by navController.currentBackStackEntryAsState()
    val chrome = backEntry?.destination.screenChrome()

    // Le padding de la bande du bas s'applique au NavHost entier : dès que la navigation démarre, il
    // s'appliquerait aussi à l'écran de connexion encore visible pendant son fondu, qui remonterait
    // d'un coup. On le retient jusqu'à ce que cet écran ait quitté la composition ; l'Accueil, ancré
    // en haut, ne bouge pas quand son viewport rétrécit ensuite.
    val visibleEntries by navController.visibleEntries.collectAsStateWithLifecycle()
    // Le Lecteur de même : à sa fermeture il finit de s'effacer sous la bande, qui ne doit pas le pousser vers le haut.
    val connectionStillVisible =
        visibleEntries.any { it.destination.hasRoute(ConnectionRoute::class) || it.destination.hasRoute(PlayerRoute::class) }

    val sessionState by session.session.collectAsStateWithLifecycle()
    val startDestination =
        remember { if (session.session.value is SessionState.Authorized) MainGraph::class else ConnectionRoute::class }

    // Déconnexion depuis les Réglages : la session repasse à SignedOut alors qu'on est dans MainGraph.
    // Hors de MainGraph (démarrage sur la connexion) ce n'est pas une déconnexion, donc rien à faire.
    LaunchedEffect(sessionState) {
        val inMainGraph = backEntry?.destination?.hierarchy?.any { it.hasRoute(MainGraph::class) } == true
        if (sessionState is SessionState.SignedOut && inMainGraph) {
            navController.navigate(ConnectionRoute) {
                popUpTo(MainGraph) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val snack = rememberVinylSnackbarHostState()
    AuthFailureSnackbarEffect(sessionState, snack, onRetry = session::signIn)

    // L'entrée de MainGraph tant qu'elle est dans la pile : le Lecteur et les Paroles, hors du graphe,
    // l'ont encore sous eux. `null` hors connexion, et dès que la déconnexion l'a retirée de la pile : le
    // MiniPlayer finit de s'effacer alors que `getBackStackEntry` lèverait.
    val mainGraphEntry = remember(backEntry) { runCatching { navController.getBackStackEntry<MainGraph>() }.getOrNull() }

    // Hors du slot MiniPlayer : la reconnexion doit aussi jouer sur les écrans qui ne l'affichent pas,
    // Lecteur et Paroles compris, où une liaison coupée en arrière-plan laissait toutes les touches muettes.
    if (mainGraphEntry != null) {
        val player = hiltViewModel<PlayerViewModel>(mainGraphEntry)
        ReconnectPlayerEffect(player)
        // Une seule fenêtre pour le cœur du Lecteur comme celui du MiniPlayer.
        PlaylistPickerHost(player, snack)
    }

    val links = remember(navController) { navController.mediaLinks() }

    // Le MiniPlayer et le NavHost sont frères : la portée partagée les couvre tous deux.
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this, LocalMediaLinks provides links) {
            MainShell(
                chrome = chrome,
                holdBottomPadding = connectionStillVisible,
                snack = snack,
                selectedTab = NavItem.all.firstOrNull { it.isSelectedIn(backEntry?.destination) },
                onTabSelected = navController::navigateToTab,
                // Un slot et non un ViewModel en paramètre : le corps ne s'exécute que lorsque le shell
                // dessine le MiniPlayer, donc dans `MainGraph`. Sans entrée du graphe, il n'y a rien à montrer.
                miniPlayer = {
                    mainGraphEntry?.let { parent ->
                        // Lié à l'entrée du graphe, pas à la destination : sinon un changement d'onglet
                        // le viderait et rouvrirait la liaison App Remote.
                        val player = hiltViewModel<PlayerViewModel>(parent)
                        val nowPlaying by player.nowPlaying.collectAsStateWithLifecycle()
                        val connection by player.connection.collectAsStateWithLifecycle()
                        val isSaved by player.heartFilled.collectAsStateWithLifecycle()
                        MiniPlayer(
                            nowPlaying = nowPlaying,
                            connection = connection,
                            isSaved = isSaved,
                            onOpen = { navController.navigate(PlayerRoute()) },
                            onTogglePlayPause = player::togglePlayPause,
                            onToggleSave = player::toggleSave,
                            onSeek = player::seekTo,
                            onSkipNext = player::skipNext,
                            onPreviousTrack = player::previousTrack,
                            onRetryConnect = player::retryConnect,
                            onOpenPlaylists = player::openPlaylistPicker,
                        )
                    }
                },
            ) { padding ->
                AppNavHost(
                    navController = navController,
                    session = session,
                    contentPadding = padding,
                    startDestination = startDestination,
                )
            }
        }
    }
}

/**
 * La page s'empile sur l'onglet courant, le Lecteur et les Paroles se refermant d'abord. Toucher le
 * nom de la page déjà affichée ne l'empile pas une seconde fois.
 */
private fun NavHostController.mediaLinks() =
    MediaLinks(
        openAlbum = { id ->
            val top = currentBackStackEntry
            if (top?.destination?.hasRoute<AlbumRoute>() != true || top.toRoute<AlbumRoute>().id != id) {
                navigate(AlbumRoute(id)) { popUpTo<PlayerRoute> { inclusive = true } }
            }
        },
        openArtist = { id ->
            val top = currentBackStackEntry
            if (top?.destination?.hasRoute<ArtistRoute>() != true || top.toRoute<ArtistRoute>().id != id) {
                navigate(ArtistRoute(id)) { popUpTo<PlayerRoute> { inclusive = true } }
            }
        },
    )

/** Une tentative de reconnexion à chaque passage au premier plan. */
@Composable
private fun ReconnectPlayerEffect(player: PlayerViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(player, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { player.reconnectWhenLost() }
    }
}

/**
 * L'encadrement autour du contenu : grain, bande du bas, snackbar.
 *
 * La bande est une **sœur** du contenu, pas un parent : c'est ce qui laisse le MiniPlayer
 * survivre à un changement de destination. D'où la hauteur mesurée à la main et renvoyée en
 * [PaddingValues] — aucune relation de layout ne le fait ici, contrairement à `Scaffold`.
 */
@Composable
private fun MainShell(
    chrome: ScreenChrome,
    holdBottomPadding: Boolean,
    snack: VinylSnackbarHostState,
    selectedTab: NavItem?,
    onTabSelected: (NavItem) -> Unit,
    miniPlayer: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    var bandHeight by remember { mutableStateOf(0.dp) }
    // `chrome` décrit déjà la destination d'arrivée : à l'ouverture du Lecteur il n'a plus de MiniPlayer, alors
    // que la bande finit de s'effacer. On garde la dernière valeur vue avec la bande, pour que la pochette
    // partagée ait son point de départ pendant le vol.
    var miniPlayerShown by remember { mutableStateOf(chrome.miniPlayer) }
    if (chrome.bottomBar) miniPlayerShown = chrome.miniPlayer
    val density = LocalDensity.current
    // En paysage la hauteur manque : un rail à gauche remplace la barre du bas, le MiniPlayer reste en bas,
    // et les barres système se masquent comme dans le Lecteur.
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    if (landscape && chrome.bottomBar) HideSystemBars()

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawGrainOverlay(alpha = 0.82f)
                .then(if (landscape) Modifier.displayCutoutPadding() else Modifier),
        ) {
            content(
                PaddingValues(
                    start = if (landscape && chrome.bottomBar) RailInset else 0.dp,
                    bottom = if (chrome.bottomBar && !holdBottomPadding) bandHeight else 0.dp,
                ),
            )

            if (landscape) {
                LandscapeChrome(
                    visible = chrome.bottomBar,
                    miniPlayerShown = miniPlayerShown,
                    selectedTab = selectedTab,
                    onTabSelected = onTabSelected,
                    miniPlayer = miniPlayer,
                    onBandHeight = { bandHeight = with(density) { it.toDp() } },
                    scope = this,
                )
            }

            // Le fondu garde le MiniPlayer composé pendant le vol : sans lui, la pochette partagée n'aurait plus de point de départ.
            if (!landscape) AnimatedVisibility(
                visible = chrome.bottomBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(PLAYER_CLOSE_MS)),
                exit = fadeOut(tween(PLAYER_COVER_MS)),
            ) {
                CompositionLocalProvider(LocalDestinationScope provides this) {
                    Column(
                        Modifier
                            .onSizeChanged { bandHeight = with(density) { it.height.toDp() } }
                            // Fond AVANT les insets : il doit couvrir la zone de navigation système.
                            .background(VinylInk)
                            .navigationBarsPadding()
                            .padding(
                                start = VotDimens.dockMargin,
                                end = VotDimens.dockMargin,
                                top = VotDimens.space10,
                                bottom = VotDimens.dockMargin,
                            ),
                        verticalArrangement = Arrangement.spacedBy(VotDimens.space10),
                    ) {
                        if (miniPlayerShown) miniPlayer()
                        BottomBar(selected = selectedTab, onSelect = onTabSelected)
                    }
                }
            }
        }

        VinylSnackbarHost(snack, Modifier.align(Alignment.TopCenter))
    }
}

/** Rail à gauche et MiniPlayer en bas à droite du rail, avec le même fondu que la bande du portrait. */
@Composable
private fun LandscapeChrome(
    visible: Boolean,
    miniPlayerShown: Boolean,
    selectedTab: NavItem?,
    onTabSelected: (NavItem) -> Unit,
    miniPlayer: @Composable () -> Unit,
    onBandHeight: (Int) -> Unit,
    scope: BoxScope,
) = with(scope) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.CenterStart),
        enter = fadeIn(tween(PLAYER_CLOSE_MS)),
        exit = fadeOut(tween(PLAYER_COVER_MS)),
    ) {
        SideRail(
            selected = selectedTab,
            onSelect = onTabSelected,
            modifier = Modifier.fillMaxHeight().padding(start = VotDimens.space6, top = VotDimens.space6, bottom = VotDimens.space6),
        )
    }
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.BottomStart),
        enter = fadeIn(tween(PLAYER_CLOSE_MS)),
        exit = fadeOut(tween(PLAYER_COVER_MS)),
    ) {
        CompositionLocalProvider(LocalDestinationScope provides this) {
            Column(
                Modifier
                    .onSizeChanged { onBandHeight(it.height) }
                    .padding(start = RailInset, end = VotDimens.space6, top = VotDimens.space6, bottom = VotDimens.space6),
            ) {
                if (miniPlayerShown) miniPlayer()
            }
        }
    }
}

@Composable
private fun AuthFailureSnackbarEffect(
    sessionState: SessionState,
    snack: VinylSnackbarHostState,
    onRetry: () -> Unit,
) {
    val title = stringResource(R.string.snack_auth_failed_title)
    val message = stringResource(R.string.snack_auth_failed_message)
    val retryLabel = stringResource(R.string.snack_retry)

    LaunchedEffect(sessionState) {
        if (sessionState !is SessionState.Failed) return@LaunchedEffect
        snack.show(
            VinylSnackbarData(
                message = message,
                title = title,
                tone = VinylSnackTone.Error,
                actionLabel = retryLabel,
                onAction = onRetry,
            ),
        )
    }
}
