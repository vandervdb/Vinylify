package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import coil.compose.AsyncImage
import org.vander.android.vinylify.util.spotifyImageUrl
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.AndroidAppTheme
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.component.VinylSnackTone
import org.vander.android.vinylify.designsystem.component.VinylSnackbarData
import org.vander.android.vinylify.designsystem.component.VinylSnackbarHostState
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.TrackId

/**
 * La fenêtre « Ajouter à une playlist », ouverte par un appui long sur le cœur.
 *
 * @property playlists celles où l'utilisateur peut écrire, à mesure que les pages arrivent.
 * @property loading des pages sont encore attendues.
 * @property failed la liste n'a pas pu être lue en entier (réseau, ou compte inconnu).
 * @property adding un ajout est en vol : les lignes sont inertes, pour ne pas ajouter deux fois.
 */
data class PlaylistPickerState(
    val track: TrackId,
    val title: String,
    val playlists: List<Playlist> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
    val adding: Boolean = false,
)

/** Issue d'un ajout, à annoncer par un message : la fenêtre, elle, est déjà refermée ou rouverte. */
sealed interface PlaylistAddResult {
    data class Added(
        val playlistName: String,
    ) : PlaylistAddResult

    /** Spotify refuse : le jeton n'a pas les permissions d'écriture, il faut se reconnecter. */
    data object NeedsReconnect : PlaylistAddResult

    data object Failed : PlaylistAddResult
}

/**
 * Spotify n'accepte l'ajout que dans une playlist dont on est propriétaire ou qui est
 * collaborative. Sans propriétaire connu, on n'en propose pas : un 403 vaut moins qu'une ligne absente.
 */
internal fun Playlist.isEditableBy(userId: String): Boolean = collaborative || (ownerId != null && ownerId == userId)

/** Filtre par nom, sans tenir compte de la casse ; une recherche vide garde tout. */
internal fun List<Playlist>.matching(query: String): List<Playlist> {
    val needle = query.trim()
    if (needle.isEmpty()) return this
    return filter { it.name.contains(needle, ignoreCase = true) }
}

/**
 * Une seule fenêtre pour toute l'app, tenue par [PlayerViewModel] : le cœur du Lecteur et celui
 * du MiniPlayer l'ouvrent de la même façon. Elle annonce aussi l'issue de l'ajout par [snack].
 */
@Composable
fun PlaylistPickerHost(
    player: PlayerViewModel,
    snack: VinylSnackbarHostState,
) {
    val state by player.picker.collectAsStateWithLifecycle()
    state?.let {
        PlaylistPickerDialog(
            state = it,
            onPick = player::addToPlaylist,
            onDismiss = player::closePlaylistPicker,
        )
    }

    val added = stringResource(R.string.playlist_picker_added)
    val reconnect = stringResource(R.string.playlist_picker_needs_reconnect)
    val failed = stringResource(R.string.playlist_picker_failed)
    LaunchedEffect(player) {
        player.pickerResults.collect { result ->
            val (message, tone) =
                when (result) {
                    is PlaylistAddResult.Added -> added.format(result.playlistName) to VinylSnackTone.Success
                    PlaylistAddResult.NeedsReconnect -> reconnect to VinylSnackTone.Error
                    PlaylistAddResult.Failed -> failed to VinylSnackTone.Error
                }
            snack.show(VinylSnackbarData(message = message, tone = tone))
        }
    }
}

@Composable
internal fun PlaylistPickerDialog(
    state: PlaylistPickerState,
    onPick: (Playlist) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(state.playlists, query) { state.playlists.matching(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.playlist_picker_title))
                Text(
                    state.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylTextSecondary,
                    maxLines = 1,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VotDimens.space8)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.playlist_picker_search_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 320.dp)) {
                    when {
                        shown.isNotEmpty() ->
                            LazyColumn {
                                items(shown, key = { it.id.value }) { playlist ->
                                    PlaylistRow(playlist, enabled = !state.adding, onClick = { onPick(playlist) })
                                }
                            }

                        state.loading ->
                            CircularProgressIndicator(Modifier.align(Alignment.Center))

                        else ->
                            Text(
                                stringResource(
                                    when {
                                        query.isNotBlank() -> R.string.playlist_picker_no_match
                                        state.failed -> R.string.playlist_picker_load_failed
                                        else -> R.string.playlist_picker_empty
                                    },
                                ),
                                color = VinylTextSecondary,
                                modifier = Modifier.align(Alignment.Center),
                            )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = VotDimens.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        AsyncImage(
            model = spotifyImageUrl(playlist.cover?.url),
            contentDescription = null,
            placeholder = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic),
            error = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic),
            fallback = rememberVectorPainter(Icons.AutoMirrored.Filled.QueueMusic),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(COVER_SIZE).clip(RoundedCornerShape(4.dp)),
        )
        Column(Modifier.weight(1f)) {
            Text(
                playlist.name,
                style = MaterialTheme.typography.bodyLarge,
                color = VinylTextEmphasis,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(R.plurals.playlist_picker_track_count, playlist.trackCount, playlist.trackCount),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        }
    }
}

private val COVER_SIZE = 48.dp

@Preview(showBackground = true, backgroundColor = 0xFF3A2780)
@Composable
private fun PlaylistPickerPreview() {
    AndroidAppTheme {
        PlaylistPickerDialog(
            state =
                PlaylistPickerState(
                    track = TrackId("t"),
                    title = "First Floor",
                    playlists =
                        listOf(
                            Playlist(PlaylistId("a"), "Late night", trackCount = 42, ownerId = "me"),
                            Playlist(PlaylistId("b"), "House", trackCount = 1, ownerId = "me"),
                        ),
                    loading = false,
                ),
            onPick = {},
            onDismiss = {},
        )
    }
}
