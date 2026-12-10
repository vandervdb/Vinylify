package org.vander.android.vinylify.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material.MaterialTheme

class WearActivity : ComponentActivity() {
    private val viewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val ui by viewModel.ui.collectAsStateWithLifecycle()
                // Au réveil de la montre, ce qui est affiché peut dater : on redemande.
                LifecycleResumeEffect(Unit) {
                    viewModel.startListening()
                    onPauseOrDispose { viewModel.stopListening() }
                }
                PlayerScreen(ui, viewModel::send)
            }
        }
    }
}
