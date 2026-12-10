package org.vander.android.vinylify.wear

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.vander.android.vinylify.wearprotocol.LYRICS_PATH
import org.vander.android.vinylify.wearprotocol.STATE_KEY
import org.vander.android.vinylify.wearprotocol.STATE_PATH
import org.vander.android.vinylify.wearprotocol.WearCommand
import org.vander.android.vinylify.wearprotocol.WearLyrics
import org.vander.android.vinylify.wearprotocol.WearLyricsStatus
import org.vander.android.vinylify.wearprotocol.WearState
import java.util.concurrent.TimeUnit

private const val TIMEOUT_S = 14L

data class PlayerUi(
    val state: WearState? = null,
    /** Horloge de la montre à la réception de [state]. */
    val receivedAtMs: Long = 0,
    val busy: Boolean = false,
    /** Le téléphone n'a pas pu être joint. */
    val error: String? = null,
    val lyrics: WearLyrics? = null,
)

class PlayerViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val _ui = MutableStateFlow(PlayerUi())
    val ui = _ui.asStateFlow()

    private val listener =
        DataClient.OnDataChangedListener { events ->
            events
                .filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == STATE_PATH }
                .mapNotNull { DataMapItem.fromDataItem(it.dataItem).dataMap.getByteArray(STATE_KEY) }
                .mapNotNull(WearState::decode)
                .forEach(::show)
        }

    fun startListening() {
        Wearable.getDataClient(getApplication<Application>()).addListener(listener)
        send(WearCommand.Refresh)
    }

    fun stopListening() {
        Wearable.getDataClient(getApplication<Application>()).removeListener(listener)
    }

    fun send(command: WearCommand) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val reply = withContext(Dispatchers.IO) { request(command) }
            reply.fold(::show) { failure ->
                Log.w("VinylifyWear", "$command non aboutie", failure)
                _ui.update { it.copy(error = failure.message ?: "Pas de réponse") }
            }
            _ui.update { it.copy(busy = false) }
        }
    }

    /** Sans effet si les paroles du titre affiché sont déjà là. */
    fun loadLyrics() {
        val title = _ui.value.state?.title ?: return
        val known = _ui.value.lyrics
        if (known?.title == title && known.status != WearLyricsStatus.Failed) return
        _ui.update { it.copy(lyrics = null) }
        viewModelScope.launch {
            val reply =
                withContext(Dispatchers.IO) {
                    ask(LYRICS_PATH).mapCatching { WearLyrics.decode(it) ?: error("Réponse illisible") }
                }
            val lyrics =
                reply.getOrElse { failure ->
                    Log.w("VinylifyWear", "Paroles non reçues", failure)
                    WearLyrics(WearLyricsStatus.Failed, title)
                }
            _ui.update { it.copy(lyrics = lyrics) }
        }
    }

    private fun show(state: WearState) {
        _ui.update { it.copy(state = state, receivedAtMs = SystemClock.elapsedRealtime(), error = null) }
    }

    private fun request(command: WearCommand): Result<WearState> =
        ask(command.path).mapCatching { WearState.decode(it) ?: error("Réponse illisible") }

    private fun ask(path: String): Result<ByteArray> {
        val context = getApplication<Application>()
        return runCatching {
            val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes, TIMEOUT_S, TimeUnit.SECONDS)
            val phone = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull() ?: error("Téléphone absent")
            runCatching {
                Tasks.await(
                    Wearable.getMessageClient(context).sendRequest(phone.id, path, ByteArray(0)),
                    TIMEOUT_S,
                    TimeUnit.SECONDS,
                )
            }.getOrElse { throw IllegalStateException("Pas de réponse", it) }
        }
    }
}
