package org.vander.android.vinylify.wear

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val TOGGLE_PATH = "/vinylify/toggle"
private const val TIMEOUT_S = 12L

class WearActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                var status by remember { mutableStateOf("Prêt") }
                var busy by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            status = "…"
                            scope.launch {
                                status = togglePlayback(context)
                                busy = false
                            }
                        },
                    ) { Text("⏯") }
                    Text(status, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private suspend fun togglePlayback(context: Context): String =
    withContext(Dispatchers.IO) {
        runCatching {
            val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes, TIMEOUT_S, TimeUnit.SECONDS)
            val phone = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull() ?: return@runCatching "Téléphone absent"
            val request = Wearable.getMessageClient(context).sendRequest(phone.id, TOGGLE_PATH, ByteArray(0))
            String(Tasks.await(request, TIMEOUT_S, TimeUnit.SECONDS))
        }.getOrElse {
            Log.w("VinylifyWear", "Commande non aboutie", it)
            "Pas de réponse"
        }
    }
