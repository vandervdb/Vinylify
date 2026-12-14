package org.vander.android.vinylify.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.vander.android.vinylify.data.playlist.PlaylistIndex
import org.vander.android.vinylify.feature.widget.PlayerLink
import org.vander.android.vinylify.util.logFailure
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.SpotifyClient
import org.vander.spotify.SpotifyError
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.PlayerConnection
import org.vander.spotify.android.RepeatMode
import org.vander.spotify.android.SpotifyPlayer
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.Queue
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId
import javax.inject.Inject

/**
 * Lecture en cours, partagée entre le MiniPlayer et l'écran Lecteur.
 *
 * Il doit être obtenu avec le **même** `ViewModelStoreOwner` aux deux endroits (l'entrée de
 * back stack de `MainGraph`) : deux instances ouvriraient deux fois la liaison App Remote.
 * Les deux axes de la lib restent séparés ici — la connexion de la liaison
 * ([connection]) est indépendante de l'identité ([SpotifyClient.session]).
 */
@HiltViewModel
class PlayerViewModel
    @Inject
    constructor(
        private val spotify: SpotifyClient,
        private val player: SpotifyPlayer,
        logger: Logger,
        private val link: PlayerLink,
        private val playlistIndex: PlaylistIndex,
    ) : ViewModel() {
        private val log = logger.withTag("PlayerViewModel")

        val nowPlaying: StateFlow<NowPlaying?> = player.nowPlaying
        val connection: StateFlow<PlayerConnection> = player.connection

        /** `null` tant que l'état « liké » du titre courant n'est pas connu. */
        private val _isSaved = MutableStateFlow<Boolean?>(null)
        val isSaved: StateFlow<Boolean?> = _isSaved.asStateFlow()

        /**
         * Ce que montre le cœur : plein si le titre est liké **ou** dans une playlist modifiable.
         * Le tap, lui, ne regarde que [isSaved] : il aime ou retire le titre.
         */
        val heartFilled: StateFlow<Boolean?> =
            combine(_isSaved, nowPlaying, playlistIndex.tracks) { saved, playing, inPlaylists ->
                if (playing?.track?.let { it in inPlaylists } == true) true else saved
            }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

        /** Pochettes de part et d'autre du titre joué, pour les montrer pendant qu'on feuillette. */
        private val _neighbors = MutableStateFlow(CoverNeighbors())
        val neighbors: StateFlow<CoverNeighbors> = _neighbors.asStateFlow()

        /** Année, genres, artistes et avatar du titre courant, pour le Lecteur en paysage. */
        private val _trackInfo = MutableStateFlow(TrackInfo())
        val trackInfo: StateFlow<TrackInfo> = _trackInfo.asStateFlow()

        /** Titres à suivre, pour la sous-pochette. */
        private val _upcoming = MutableStateFlow<List<Track>>(emptyList())
        val upcoming: StateFlow<List<Track>> = _upcoming.asStateFlow()

        /** État « liké » des titres déjà demandés, gardé d'un titre à l'autre pour ne pas le redemander. */
        private val _savedById = MutableStateFlow<Map<TrackId, Boolean>>(emptyMap())
        val savedById: StateFlow<Map<TrackId, Boolean>> = _savedById.asStateFlow()

        /** La fenêtre « Ajouter à une playlist » ; `null` quand elle est fermée. */
        private val _picker = MutableStateFlow<PlaylistPickerState?>(null)
        val picker: StateFlow<PlaylistPickerState?> = _picker.asStateFlow()

        private val _pickerResults = MutableSharedFlow<PlaylistAddResult>(extraBufferCapacity = 1)
        val pickerResults: SharedFlow<PlaylistAddResult> = _pickerResults.asSharedFlow()

        private var pickerLoad: Job? = null

        private var jump: Job? = null

        /** Relecture de la file en cours : la précédente est abandonnée quand une nouvelle part. */
        private var refresh: Job? = null

        /** Saut en cours vers un titre éloigné ; `null` le reste du temps. */
        private val _queueJump = MutableStateFlow<QueueJump?>(null)
        val queueJump: StateFlow<QueueJump?> = _queueJump.asStateFlow()

        init {
            logConnection()
            link.retain()
            connectWhenSignedIn()
            trackSavedState()
            syncPlaylistIndex()
            trackNeighbors()
            trackUpcomingSaved()
            trackInfoState()
        }

        fun toggleSave() {
            val track = nowPlaying.value?.track ?: return
            // État inconnu (lecture échouée ou pas encore revenue) : un tap relit au lieu de deviner.
            val target =
                _isSaved.value?.not() ?: run {
                    viewModelScope.launch {
                        val saved = readSaved(track)
                        // Un autre titre a pu prendre la place pendant la lecture : son cœur n'est pas celui-ci.
                        if (nowPlaying.value?.track == track) _isSaved.value = saved
                    }
                    return
                }
            viewModelScope.launch {
                spotify
                    .setSaved(track, target)
                    .logFailure(log) { "Set saved=$target on ${track.value} failed" }
                    .onSuccess {
                        // L'état de ce titre est retenu quoi qu'il arrive ; le cœur affiché, lui, n'est
                        // celui de ce titre que s'il est encore joué.
                        if (nowPlaying.value?.track == track) _isSaved.value = target
                        remember(track, target)
                    }
            }
        }

        /** Ouvre le choix d'une playlist pour le titre joué ; sans titre, il n'y a rien à ajouter. */
        fun openPlaylistPicker() {
            val playing = nowPlaying.value ?: return
            // Sans identifiant (fichier local, publicité) il n'y a rien à ajouter.
            val track = playing.track ?: return
            _picker.value = PlaylistPickerState(track = track, title = playing.title)
            loadPickerPlaylists()
        }

        fun closePlaylistPicker() {
            pickerLoad?.cancel()
            _picker.value = null
        }

        fun addToPlaylist(playlist: Playlist) {
            val state = _picker.value?.takeIf { !it.adding } ?: return
            _picker.value = state.copy(adding = true)
            viewModelScope.launch {
                spotify
                    .addToPlaylist(playlist.id, state.track)
                    .logFailure(log) { "Add ${state.track.value} to ${playlist.id.value} failed" }
                    .onSuccess {
                        playlistIndex.recordAdded(playlist.id, state.track)
                        closePlaylistPicker()
                        _pickerResults.emit(PlaylistAddResult.Added(playlist.name))
                    }.onFailure { error ->
                        // La fenêtre reste ouverte : on peut réessayer ou choisir une autre playlist.
                        _picker.update { it?.copy(adding = false) }
                        val forbidden = error is SpotifyError.Api && error.status == HTTP_FORBIDDEN
                        _pickerResults.emit(if (forbidden) PlaylistAddResult.NeedsReconnect else PlaylistAddResult.Failed)
                    }
            }
        }

        /** Lit toutes les pages de playlists et ne garde que celles où l'on peut écrire. */
        private fun loadPickerPlaylists() {
            pickerLoad?.cancel()
            pickerLoad =
                viewModelScope.launch {
                    val me = spotify.currentUser().logFailure(log) { "Current user failed to load" }.getOrNull()?.id?.value
                    if (me == null) {
                        _picker.update { it?.copy(loading = false, failed = true) }
                        return@launch
                    }
                    val editable = mutableListOf<Playlist>()
                    var offset: Int? = 0
                    while (offset != null) {
                        val page =
                            spotify.savedPlaylists(offset = offset).logFailure(log) { "Playlists page $offset failed" }.getOrNull()
                        if (page == null) {
                            _picker.update { it?.copy(loading = false, failed = true) }
                            return@launch
                        }
                        // Une playlist peut revenir sur deux pages si la liste bouge pendant la lecture.
                        val known = editable.mapTo(HashSet()) { it.id }
                        editable += page.playlists.filter { it.isEditableBy(me) && known.add(it.id) }
                        _picker.update { it?.copy(playlists = editable.toList()) }
                        offset = page.nextOffset
                    }
                    _picker.update { it?.copy(loading = false) }
                }
        }

        fun togglePlayPause() {
            val playing = nowPlaying.value ?: return
            viewModelScope.launch {
                val result = if (playing.isPaused) player.resume() else player.pause()
                result.logFailure(log) { if (playing.isPaused) "Resume failed" else "Pause failed" }
            }
        }

        fun skipNext() {
            viewModelScope.launch { player.skipNext().logFailure(log) { "Skip next failed" } }
        }

        fun skipPrevious() {
            viewModelScope.launch { player.skipPrevious().logFailure(log) { "Skip previous failed" } }
        }

        /**
         * « Titre précédent » tel que Spotify le fait : passé [RESTART_THRESHOLD_MS] de lecture, le
         * premier `skipPrevious` ne fait que **redémarrer** le titre courant. Pour un swipe qui
         * promet de changer de titre, on enchaîne donc un second appel dans ce cas.
         */
        fun previousTrack() {
            val playing = nowPlaying.value ?: return
            viewModelScope.launch {
                if (interpolatePosition(playing) > RESTART_THRESHOLD_MS) player.skipPrevious()
                player.skipPrevious().logFailure(log) { "Previous track failed" }
            }
        }

        fun seekTo(positionMs: Long) {
            viewModelScope.launch { player.seekTo(positionMs).logFailure(log) { "Seek to $positionMs ms failed" } }
        }

        fun toggleShuffle() {
            val playing = nowPlaying.value ?: return
            viewModelScope.launch { player.setShuffle(!playing.shuffle).logFailure(log) { "Set shuffle failed" } }
        }

        fun cycleRepeat() {
            val playing = nowPlaying.value ?: return
            val next =
                when (playing.repeat) {
                    RepeatMode.Off -> RepeatMode.Context
                    RepeatMode.Context -> RepeatMode.Track
                    RepeatMode.Track -> RepeatMode.Off
                }
            viewModelScope.launch { player.setRepeat(next).logFailure(log) { "Set repeat $next failed" } }
        }

        /**
         * Joue le titre à la place [index] des titres à suivre en sautant jusqu'à lui : lancé
         * directement, il remplacerait la file. Un saut en cours ignore les demandes suivantes.
         *
         * Au-delà du titre juste suivant, [queueJump] est renseigné le temps du défilement des
         * pochettes, pour que la platine n'affiche pas les titres traversés.
         */
        fun playUpcoming(index: Int) {
            val queued = _upcoming.value
            if (index !in queued.indices || jump?.isActive == true) return
            val from = nowPlaying.value ?: return
            val target = queued[index].id
            if (index > 0) {
                val covers = riffleCovers(queued.take(index + 1).map { it.toSleeve() })
                _queueJump.value = QueueJump(from, covers, fromSaved = heartFilled.value)
            }
            jump =
                viewModelScope.launch {
                    try {
                        if (index == 0) {
                            player.skipNext().logFailure(log) { "Skip to next queued track failed" }
                            return@launch
                        }
                        // Le défilement se joue en entier même quand les sauts sont immédiats.
                        val riffle = launch { delay((RIFFLE_DELAY_MS + RIFFLE_MS + RIFFLE_SETTLE_MS).toLong()) }
                        repeat(index + 1) {
                            if (player.skipNext().logFailure(log) { "Queue jump to #$index failed" }.isFailure) {
                                riffle.cancel()
                                return@launch
                            }
                        }
                        // Si Spotify n'arrive pas au titre choisi, la platine reprend le titre réellement joué.
                        withTimeoutOrNull(JUMP_TIMEOUT_MS) { nowPlaying.first { it?.track == target } }
                        riffle.join()
                    } finally {
                        _queueJump.value = null
                    }
                }
        }

        /** Relit la file : elle a pu changer depuis le dernier titre, par exemple depuis Spotify. */
        fun refreshUpcoming() {
            val playing = nowPlaying.value ?: return
            refresh?.cancel()
            refresh =
                viewModelScope.launch {
                    val queue = queueFor(playing) ?: return@launch
                    // Le titre a pu changer pendant la requête : sa file serait celle de l'ancien, décalée d'un cran.
                    if (nowPlaying.value?.track != playing.track) return@launch
                    _upcoming.value = queue.upcoming
                    _neighbors.update { it.copy(next = queue.upcoming.firstOrNull()?.toSleeve()) }
                }
        }

        /**
         * La file quand elle annonce bien le titre de [playing] : la Web API met un instant à
         * suivre, d'où quelques essais. Le nom suffit à défaut de l'identifiant : Spotify peut jouer
         * un titre sous un autre identifiant que celui de la file. `null` si elle ne suit pas ou si
         * un autre titre a pris la place.
         */
        private suspend fun queueFor(playing: NowPlaying): Queue? {
            val track = playing.track ?: return null
            var announced: Track? = null
            repeat(QUEUE_ATTEMPTS) { attempt ->
                if (nowPlaying.value?.track != track) return null
                val queue = spotify.refreshQueue().logFailure(log) { "Queue failed to load" }.getOrNull()
                announced = queue?.currentlyPlaying
                if (announced?.id == track || announced?.name == playing.title) return queue
                delay(QUEUE_RETRY_STEP_MS * (attempt + 1))
            }
            log.w {
                "Queue gave up: playing ${track.value} \"${playing.title}\", " +
                    "queue announces ${announced?.id?.value} \"${announced?.name}\""
            }
            return null
        }

        fun retryConnect() {
            viewModelScope.launch { player.connect().logFailure(log) { "App Remote connection failed" } }
        }

        /**
         * Attend que la liaison soit en échec (Spotify la coupe volontiers en arrière-plan), puis
         * tente **une seule** réouverture : pas de boucle si Spotify reste injoignable.
         *
         * La tentative part dans `viewModelScope` : annulée avec l'appelant, `connect()` laisserait
         * la liaison bloquée en `Connecting`.
         */
        suspend fun reconnectWhenLost() {
            connection.first { it is PlayerConnection.Failed }
            log.i { "App Remote link lost, reconnecting once" }
            retryConnect()
        }

        /** Relit les infos du titre à chaque changement, en annulant la lecture précédente. */
        private fun trackInfoState() {
            viewModelScope.launch {
                player.nowPlaying
                    .filterNotNull()
                    .distinctUntilChangedBy { it.track }
                    .collectLatest { playing ->
                        _trackInfo.value = TrackInfo()
                        _trackInfo.value = readInfo(playing)
                    }
            }
        }

        /** Chaque lecture est facultative : un refus de Spotify laisse son champ vide, sans bloquer les autres. */
        private suspend fun readInfo(playing: NowPlaying): TrackInfo =
            coroutineScope {
                val album = async { playing.albumId?.let { id -> spotify.album(id).logFailure(log) { "Album $id failed" }.getOrNull() } }
                val artist = async { playing.artistId?.let { id -> spotify.artist(id).logFailure(log) { "Artist $id failed" }.getOrNull()?.artist } }
                val detail = album.await()
                val main = artist.await()
                TrackInfo(
                    year = detail?.album?.releaseYear,
                    avatarUrl = main?.cover?.url,
                    // L'album en premier, mais Spotify les laisse presque toujours vides : l'artiste prend le relais.
                    genres = (detail?.album?.genres?.takeIf { it.isNotEmpty() } ?: main?.genres.orEmpty()).take(MAX_GENRES),
                )
            }

        /** Relit l'état « liké » à chaque changement de titre, en annulant la lecture précédente. */
        private fun trackSavedState() {
            viewModelScope.launch {
                player.nowPlaying
                    .map { it?.track }
                    .distinctUntilChanged()
                    .collectLatest { track ->
                        _isSaved.value = null
                        if (track != null) _isSaved.value = readSaved(track)
                    }
            }
        }

        /**
         * La précédente vient des titres vus passer ; la suivante de la file d'attente, relue tant
         * qu'elle annonce encore l'ancien titre (la Web API met un instant à suivre).
         */
        private fun trackNeighbors() {
            val history = CoverHistory()
            viewModelScope.launch {
                player.nowPlaying
                    .filterNotNull()
                    .distinctUntilChangedBy { it.track }
                    .collectLatest { playing ->
                        val track = playing.track ?: return@collectLatest
                        val sleeve =
                            Sleeve(track, spotifyImageUrl(playing.coverImageUri), playing.title, playing.artist, playing.album)
                        // La dernière file connue annonce déjà ce qui suit le nouveau titre. S'il n'y figure
                        // pas, la lecture a changé : mieux vaut aucune suite qu'une suite périmée.
                        val position = _upcoming.value.indexOfFirst { it.id == track }
                        _upcoming.value = if (position >= 0) _upcoming.value.drop(position + 1) else emptyList()
                        val known = _upcoming.value.firstOrNull()?.toSleeve()
                        _neighbors.value = CoverNeighbors(previous = history.onTrack(sleeve), next = known)
                        queueFor(playing)?.let { queue ->
                            _upcoming.value = queue.upcoming
                            _neighbors.update { it.copy(next = queue.upcoming.firstOrNull()?.toSleeve()) }
                        }
                    }
            }
        }

        private fun Track.toSleeve() =
            Sleeve(id, album?.images?.firstOrNull()?.url, name, artistNames, album?.name.orEmpty())

        /** Demande l'état « liké » des titres à suivre encore inconnus, quelques-uns à la fois. */
        private fun trackUpcomingSaved() {
            viewModelScope.launch {
                _upcoming.collectLatest { tracks ->
                    tracks
                        .map { it.id }
                        .distinct()
                        .filterNot { it in _savedById.value }
                        .chunked(PARALLEL_SAVED_READS)
                        .forEach { ids -> coroutineScope { ids.forEach { launch { readSaved(it) } } } }
                }
            }
        }

        private suspend fun readSaved(track: TrackId): Boolean? =
            spotify
                .isSaved(track)
                .logFailure(log) { "Saved state of ${track.value} failed to load" }
                .onSuccess { remember(track, it) }
                .getOrNull()

        private fun remember(
            track: TrackId,
            saved: Boolean,
        ) = _savedById.update { it + (track to saved) }

        private fun logConnection() {
            viewModelScope.launch {
                connection.collect { log.i { "App Remote: ${it::class.simpleName}" } }
            }
        }

        /** Relit en arrière-plan les playlists modifiées depuis la dernière fois, pour le cœur. */
        private fun syncPlaylistIndex() {
            viewModelScope.launch {
                spotify.session.first { it is SessionState.Authorized }
                playlistIndex.sync()
            }
        }

        private fun connectWhenSignedIn() {
            viewModelScope.launch {
                spotify.session.first { it is SessionState.Authorized }
                player.connect().logFailure(log) { "App Remote connection failed" }
            }
        }

        // La liaison ne se ferme que si le widget ne s'en sert pas non plus.
        override fun onCleared() {
            link.release()
        }


        private companion object {
            const val RESTART_THRESHOLD_MS = 3_000L
            const val PARALLEL_SAVED_READS = 4
            const val QUEUE_ATTEMPTS = 6
            const val QUEUE_RETRY_STEP_MS = 1_000L
            const val JUMP_TIMEOUT_MS = 4_000L
            const val HTTP_FORBIDDEN = 403
            const val MAX_GENRES = 3
        }
    }
