package org.vander.android.vinylify.feature.crate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.vander.android.vinylify.data.crate.CrateCatalog
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.data.crate.CrateSource
import org.vander.android.vinylify.data.crate.CrateStore
import org.vander.android.vinylify.data.crate.RecordKind
import org.vander.android.vinylify.data.crate.datedAndSorted
import org.vander.android.vinylify.data.crate.draw
import org.vander.android.vinylify.data.crate.forgottenRecords
import org.vander.android.vinylify.data.crate.onCrate
import org.vander.android.vinylify.data.crate.step
import org.vander.android.vinylify.data.history.HistorySync
import org.vander.android.vinylify.data.history.PlayHistoryStore
import org.vander.android.vinylify.feature.startIndex
import org.vander.android.vinylify.util.logFailure
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.SpotifyPlayer
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.TrackId
import javax.inject.Inject
import kotlin.random.Random

/** Titres likés relus pour retrouver un titre dont le rang a changé depuis la copie locale. */
private const val LIKED_SEARCH_WINDOW = 50

/** Ce qui empêche de montrer ou de lire un disque. */
enum class CrateProblem {
    /** Spotify n'a pas répondu ; la copie gardée, s'il y en a une, reste affichée. */
    Refresh,

    /** La lecture demandée a échoué. */
    Playback,
}

/**
 * @property records la sélection, de l'écoute la plus ancienne à la plus récente.
 * @property current le disque posé sur le bac ; `null` si la sélection est vide.
 * @property loading la sélection n'a jamais été chargée et le chargement est en cours.
 */
data class CrateUiState(
    val source: CrateSource = CrateSource.Playlists,
    val listOpen: Boolean = false,
    val records: List<CrateRecord> = emptyList(),
    val current: CrateRecord? = null,
    val loading: Boolean = true,
    val problem: CrateProblem? = null,
    val nowMs: Long = 0,
) {
    val canDraw: Boolean get() = records.size > 1
}

private data class Choice(
    val source: CrateSource = CrateSource.Playlists,
    val listOpen: Boolean = false,
    val key: String? = null,
)

private data class Shelf(
    val source: CrateSource,
    val records: List<CrateRecord>,
    val loaded: Boolean,
)

private data class Trouble(
    val failed: Set<CrateSource> = emptySet(),
    val playback: Boolean = false,
)

/** Le bac : choisir une sélection, la feuilleter, tirer un disque au hasard et le lire. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CrateViewModel(
    private val spotify: SpotifyClient,
    private val player: SpotifyPlayer,
    private val catalog: CrateCatalog,
    private val store: CrateStore,
    private val history: PlayHistoryStore,
    private val historySync: HistorySync,
    logger: Logger,
    private val random: Random,
    private val nowMs: () -> Long,
) : ViewModel() {
    @Inject
    constructor(
        spotify: SpotifyClient,
        player: SpotifyPlayer,
        catalog: CrateCatalog,
        store: CrateStore,
        history: PlayHistoryStore,
        historySync: HistorySync,
        logger: Logger,
    ) : this(spotify, player, catalog, store, history, historySync, logger, Random.Default, System::currentTimeMillis)

    private val log = logger.withTag("CrateViewModel")

    private val choice = MutableStateFlow(Choice())
    private val trouble = MutableStateFlow(Trouble())
    private val refreshing = mutableSetOf<CrateSource>()

    private val shelf: Flow<Shelf> = choice.map { it.source }.distinctUntilChanged().flatMapLatest(::shelfOf)

    val state: StateFlow<CrateUiState> =
        combine(shelf, choice, trouble) { shelf, choice, trouble ->
            // Un instant sépare le changement de sélection de l'arrivée de ses disques.
            val ready = shelf.source == choice.source
            val records = if (ready) shelf.records else emptyList()
            val current = records.onCrate(choice.key)
            val failed = choice.source in trouble.failed
            CrateUiState(
                source = choice.source,
                listOpen = choice.listOpen,
                records = records,
                current = current,
                loading = !(ready && shelf.loaded) && !failed,
                problem =
                    when {
                        trouble.playback -> CrateProblem.Playback
                        failed -> CrateProblem.Refresh
                        else -> null
                    },
                nowMs = nowMs(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CrateUiState())

    init {
        viewModelScope.launch {
            spotify.session.first { it is SessionState.Authorized }
            launch { historySync.sync() }
            refresh(choice.value.source)
        }
    }

    /** Choisit [source] et ouvre sa liste ; le bouton de la liste ouverte la referme. */
    fun select(source: CrateSource) {
        choice.update {
            if (it.source == source) it.copy(listOpen = !it.listOpen) else it.copy(source = source, listOpen = true)
        }
        clearPlaybackProblem()
        refresh(source)
    }

    /** Pose le disque [key] sur le bac. */
    fun place(key: String) {
        choice.update { it.copy(key = key) }
        clearPlaybackProblem()
    }

    /** Feuillette de [offset] disques. */
    fun step(offset: Int) {
        val current = state.value
        current.records.step(current.current?.key, offset)?.let { place(it.key) }
    }

    fun draw() {
        val current = state.value
        if (!current.canDraw) return
        current.records.draw(current.current?.key, random)?.let { place(it.key) }
    }

    fun retry() {
        refresh(choice.value.source, force = true)
    }

    fun listen() {
        val record = state.value.current ?: return
        clearPlaybackProblem()
        viewModelScope.launch {
            play(record)
                .logFailure(log) { "Playback of ${record.key} failed" }
                .onFailure { trouble.update { it.copy(playback = true) } }
        }
    }

    private suspend fun play(record: CrateRecord): Result<Unit> =
        when (record.kind) {
            RecordKind.Track ->
                if (choice.value.source == CrateSource.Liked) playLiked(record) else player.play(TrackId(record.id))
            RecordKind.Album ->
                spotify.album(record.id).fold(
                    onSuccess = { player.playAlbum(it.album, startIndex(it.tracks, player.nowPlaying.value, random)) },
                    onFailure = { Result.failure(it) },
                )
            RecordKind.Playlist ->
                player.playPlaylist(
                    Playlist(PlaylistId(record.id), record.title, record.trackCount),
                    startIndex(emptyList(), player.nowPlaying.value, random, total = record.trackCount),
                )
        }

    /**
     * Lit le titre liké puis la suite de la collection. De nouveaux likes décalent les rangs : le
     * titre est cherché à partir de celui qu'il avait, et lu seul s'il reste introuvable.
     */
    private suspend fun playLiked(record: CrateRecord): Result<Unit> {
        val page = spotify.savedTracks(limit = LIKED_SEARCH_WINDOW, offset = record.position).getOrNull()
        val shift = page?.tracks?.indexOfFirst { it.id.value == record.id } ?: -1
        return if (shift >= 0) player.playLikedTracks(record.position + shift) else player.play(TrackId(record.id))
    }

    private fun refresh(
        source: CrateSource,
        force: Boolean = false,
    ) {
        if (!refreshing.add(source)) return
        trouble.update { it.copy(failed = it.failed - source) }
        viewModelScope.launch {
            try {
                spotify.session.first { it is SessionState.Authorized }
                if (!catalog.refresh(source, force)) {
                    log.w { "Crate refresh failed: $source" }
                    trouble.update { it.copy(failed = it.failed + source) }
                }
            } finally {
                refreshing -= source
            }
        }
    }

    private fun clearPlaybackProblem() = trouble.update { it.copy(playback = false) }

    private fun shelfOf(source: CrateSource): Flow<Shelf> {
        val shelf =
            if (source == CrateSource.Forgotten) {
                history.lastPlays.map { Shelf(source, forgottenRecords(it, nowMs()), loaded = true) }
            } else {
                combine(store.records(source), store.loadedAt(source), history.lastPlays) { records, loadedAt, plays ->
                    Shelf(source, datedAndSorted(records, plays), loaded = loadedAt != null)
                }
            }
        // Le disque montré est retenu : une écoute qui reclasse la sélection ne doit pas le changer.
        return shelf.map { next ->
            choice.update { choice ->
                if (choice.source != source) choice else choice.copy(key = next.records.onCrate(choice.key)?.key ?: choice.key)
            }
            next
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
