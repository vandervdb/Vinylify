package org.vander.android.vinylify.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.SpotifyTrackCover
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperDim
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens

private val AVATAR_SIZE = 96.dp

/** Photo, nom, offre et les trois compteurs du compte. */
@Composable
fun ProfileHeader(
    state: SettingsUiState,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(state)
        Spacer(Modifier.height(VotDimens.space14))
        Text(state.userName.orEmpty(), style = MaterialTheme.typography.headlineMedium, color = VinylTextEmphasis)
        Text(
            text =
                stringResource(
                    if (state.isPremium == true) R.string.profile_connected_premium else R.string.profile_connected,
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = VinylTextSecondary,
        )

        Spacer(Modifier.height(VotDimens.space30))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat(state.albumCount, R.string.profile_stat_albums)
            Stat(state.likedCount, R.string.profile_stat_liked)
            Stat(state.followingCount, R.string.profile_stat_following)
        }
    }
}

@Composable
private fun Avatar(state: SettingsUiState) {
    if (state.avatarUrl != null) {
        SpotifyTrackCover(Modifier.size(AVATAR_SIZE).clip(CircleShape), model = state.avatarUrl)
        return
    }
    // Sans photo : l'initiale, comme Spotify le fait.
    Box(Modifier.size(AVATAR_SIZE).background(VinylCopperDim, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            state.userName?.firstOrNull()?.uppercase().orEmpty(),
            style = MaterialTheme.typography.headlineLarge,
            color = VinylCopper,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Stat(
    value: Int?,
    labelRes: Int,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value?.toString() ?: "–", style = MaterialTheme.typography.headlineSmall, color = VinylTextEmphasis)
        Text(stringResource(labelRes), style = MaterialTheme.typography.bodySmall, color = VinylTextSecondary)
    }
}
