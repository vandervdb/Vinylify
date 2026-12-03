package org.vander.android.vinylify.feature.crate

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.channels.Channel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.vander.android.vinylify.data.crate.CrateCatalog
import org.vander.android.vinylify.data.crate.CrateProgress
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.data.crate.CrateSource
import org.vander.android.vinylify.data.crate.CrateStore
import org.vander.android.vinylify.data.crate.RecordKind
import org.vander.android.vinylify.data.crate.datedAndSorted
import org.vander.android.vinylify.data.crate.forgottenRecords
import org.vander.android.vinylify.data.crate.onCrate
import org.vander.android.vinylify.data.crate.riffle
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
 * @property riffle pochettes d'un tirage en cours, la dernière étant le disque tiré ; `null` au repos.
 *   Pendant un tirage, rien d'autre ne change le bac.
 * @property loading la sélection n'a jamais été chargée et le chargement est en cours.
 * @property progress avancement de ce premier chargement, connu après la première page.
 */
data class CrateUiState(
    val source: CrateSource = CrateSource.Playlists,
    val listOpen: Boolean = false,
    val records: List<CrateRecord> = emptyList(),
    val current: CrateRecord? = null,
    val loading: Boolean = true,
    val problem: CrateProblem? = null,
    val nowMs: Long = 0,
    val riffle: List<CrateRecord>? = null,
    val progress: CrateProgress? = null,
) {
    val busy: Boolean get() = riffle != null
    val canDraw: Boolean get() = records.size > 1 && !busy
}

private data class Choice(
    val source: CrateSource = CrateSource.Playlists,
    val listOpen: Boolean = false,
    val key: String? = null,
    val riffle: List<CrateRecord>? = null,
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
    private val progress = MutableStateFlow<Map<CrateSource, CrateProgress>>(emptyMap())

    // Les trois sélections sont suivies ensemble : passer de l'une à l'autre est immédiat.
    private val shelves: Flow<Map<CrateSource, Shelf>> =
        combine(CrateSource.entries.map(::shelfOf)) { shelves -> shelves.associateBy { it.source } }

    val state: StateFlow<CrateUiState> =
        combine(shelves, choice, trouble, progress) { shelves, choice, trouble, progress ->
            val shelf = shelves.getValue(choice.source)
            val records = shelf.records
            val current = records.onCrate(choice.key)
            // Le disque montré est retenu : une écoute qui reclasse la sélection ne doit pas le changer.
            if (current != null) this.choice.compareAndSet(choice, choice.copy(key = current.key))
            val failed = choice.source in trouble.failed
            CrateUiState(
                source = choice.source,
                listOpen = choice.listOpen,
                records = records,
                current = current,
                loading = !shelf.loaded && !failed,
                problem =
                    when {
                        trouble.playback -> CrateProblem.Playback
                        failed -> CrateProblem.Refresh
                        else -> null
                    },
                nowMs = nowMs(),
                riffle = choice.riffle,
                progress = progress[choice.source],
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
        if (busy) return
        choice.update {
            if (it.source == source) it.copy(listOpen = !it.listOpen) else it.copy(source = source, listOpen = true)
        }
        clearPlaybackProblem()
        refresh(source)
    }

    /** Pose le disque [key] sur le bac. */
    fun place(key: String) {
        if (busy) return
        choice.update { it.copy(key = key) }
        clearPlaybackProblem()
    }

    /** Feuillette de [offset] disques. */
    fun step(offset: Int) {
        val current = state.value
        current.records.step(current.current?.key, offset)?.let { place(it.key) }
    }

    /** Lance un tirage ; l'écran le feuillette puis appelle [finishDraw]. */
    fun draw() {
        val current = state.value
        if (busy || !current.canDraw) return
        clearPlaybackProblem()
        choice.update { it.copy(riffle = current.records.riffle(current.current?.key, random)) }
    }

    /** Pose le disque tiré. */
    fun finishDraw() {
        choice.update { it.copy(key = it.riffle?.lastOrNull()?.key ?: it.key, riffle = null) }
    }

    fun retry() {
        refresh(choice.value.source, force = true)
    }

    /** Le titre est lancé : le Lecteur peut s'ouvrir. */
    private val openPlayerEvents = Channel<Unit>(Channel.CONFLATED)
    val openPlayer: Flow<Unit> = openPlayerEvents.receiveAsFlow()

    private var listening = false

    fun listen() {
        if (busy || listening) return
        val record = state.value.current ?: return
        clearPlaybackProblem()
        listening = true
        viewModelScope.launch {
            try {
                val before = player.nowPlaying.value?.track
                play(record)
                    .logFailure(log) { "Playback of ${record.key} failed" }
                    .onFailure { trouble.update { it.copy(playback = true) } }
                    .onSuccess {
                        // Le Lecteur s'ouvre sur le nouveau titre : sans cette attente, la pochette qui vole vers la
                        // platine serait celle du titre précédent, remplacée en route. Court délai si Spotify tarde.
                        withTimeoutOrNull(OPEN_WAIT_MS) { player.nowPlaying.first { it?.track != before } }
                        openPlayerEvents.send(Unit)
                    }
            } finally {
                listening = false
            }
        }
    }

    private val busy: Boolean get() = choice.value.riffle != null

    private suspend fun play(record: CrateRecord): Result<Unit> =
        when (record.kind) {
            // Par son identifiant, même liké : lu par son rang dans la collection, c'est un autre titre
            // qui démarre, Spotify ne la rangeant pas comme la Web API.
            RecordKind.Track -> player.play(TrackId(record.id))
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

    private fun refresh(
        source: CrateSource,
        force: Boolean = false,
    ) {
        if (!refreshing.add(source)) return
        trouble.update { it.copy(failed = it.failed - source) }
        viewModelScope.launch {
            try {
                spotify.session.first { it is SessionState.Authorized }
                if (!catalog.refresh(source, force) { step -> progress.update { it + (source to step) } }) {
                    log.w { "Crate refresh failed: $source" }
                    trouble.update { it.copy(failed = it.failed + source) }
                }
            } finally {
                refreshing -= source
                progress.update { it - source }
            }
        }
    }

    private fun clearPlaybackProblem() = trouble.update { it.copy(playback = false) }

    private fun shelfOf(source: CrateSource): Flow<Shelf> =
        if (source == CrateSource.Forgotten) {
            history.lastPlays.map { Shelf(source, forgottenRecords(it, nowMs()), loaded = true) }
        } else {
            combine(store.records(source), store.loadedAt(source), history.lastPlays) { records, loadedAt, plays ->
                Shelf(source, datedAndSorted(records, plays), loaded = loadedAt != null)
            }
        }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        // Avec la sortie du disque (350 ms), l'écran change au plus tard 850 ms après « Lecture ».
        const val OPEN_WAIT_MS = 500L
    }
}
