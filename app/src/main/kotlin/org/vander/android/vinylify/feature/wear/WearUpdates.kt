package org.vander.android.vinylify.feature.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.vander.android.vinylify.feature.widget.WidgetState
import org.vander.android.vinylify.feature.widget.widgetSnapshots
import org.vander.android.vinylify.wearprotocol.STATE_KEY
import org.vander.android.vinylify.wearprotocol.STATE_PATH
import org.vander.spotify.android.SpotifyPlayer
import javax.inject.Inject

/** Tant que l'application vit et tient la liaison, la montre suit la lecture sans rien demander. */
class WearUpdates
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val player: SpotifyPlayer,
        private val states: WearStates,
    ) {
        fun start(scope: CoroutineScope) {
            scope.launch {
                widgetSnapshots(player).filter { it.live }.collectLatest {
                    val state = states.from(WidgetState.Playing(it.nowPlaying))
                    val request = PutDataMapRequest.create(STATE_PATH)
                    request.dataMap.putByteArray(STATE_KEY, state.encode())
                    // Un téléphone sans montre fait échouer la tâche, sans autre effet.
                    Wearable.getDataClient(context).putDataItem(request.asPutDataRequest().setUrgent())
                }
            }
        }
    }
