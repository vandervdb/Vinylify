package org.vander.android.vinylify.feature.settings

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.BuildConfig
import org.vander.android.vinylify.R
import org.vander.android.vinylify.data.history.ListeningStats
import org.vander.android.vinylify.designsystem.AndroidAppTheme
import org.vander.android.vinylify.designsystem.VinylFeedbackErrorText
import org.vander.android.vinylify.designsystem.VinylSurfaceCard
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens

/** Écran empilé dans `MainGraph` (registre push) : il garde la dock et se quitte par `‹`. */
@Serializable
object SettingsRoute

private const val SPOTIFY_ACCOUNT_URL = "https://www.spotify.com/account"

fun NavGraphBuilder.settingsNavGraph(onBack: () -> Unit) {
    composable<SettingsRoute> {
        val viewModel: SettingsViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val uriHandler = LocalUriHandler.current
        SettingsScreen(
            state = state,
            versionName = BuildConfig.VERSION_NAME,
            onBack = onBack,
            onManageAccount = { uriHandler.openUri(SPOTIFY_ACCOUNT_URL) },
            onSignOut = viewModel::signOut,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    versionName: String,
    onBack: () -> Unit,
    onManageAccount: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // `rememberSaveable` : la boîte de confirmation survit à une rotation.
    var confirmingSignOut by rememberSaveable { mutableStateOf(false) }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(modifier.statusBarsPadding()) {
        if (landscape) {
            // Paysage : retour et titre sur une ligne, le profil à gauche, les cartes à droite.
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
                }
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineLarge, color = VinylTextEmphasis)
            }
            // Un seul défilement pour les deux colonnes : le profil seul dépasse la hauteur utile.
            Row(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = VotDimens.screenPadding, end = VotDimens.screenPadding, bottom = VotDimens.space12)) {
                Box(Modifier.weight(1f)) { ProfileHeader(state) }
                Column(Modifier.weight(1f)) {
                    SettingsSections(state, versionName, onManageAccount) { confirmingSignOut = true }
                }
            }
        } else {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
            }
            // Défilable : le profil, les cartes et la déconnexion dépassent un petit écran.
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = VotDimens.screenPadding)) {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineLarge, color = VinylTextEmphasis)

                Spacer(Modifier.height(VotDimens.space20))
                ProfileHeader(state)

                Spacer(Modifier.height(VotDimens.space30))
                SettingsSections(state, versionName, onManageAccount) { confirmingSignOut = true }
                Spacer(Modifier.height(VotDimens.space20))
            }
        }
    }

    if (confirmingSignOut) {
        AlertDialog(
            onDismissRequest = { confirmingSignOut = false },
            title = { Text(stringResource(R.string.settings_sign_out_title)) },
            text = { Text(stringResource(R.string.settings_sign_out_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingSignOut = false
                        onSignOut()
                    },
                ) { Text(stringResource(R.string.profile_sign_out), color = VinylFeedbackErrorText) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingSignOut = false }) { Text(stringResource(R.string.settings_cancel)) }
            },
        )
    }
}

/** Les cartes Compte, Statistiques d'écoute et À propos, puis la déconnexion : sous le profil en portrait, à droite en paysage. */
@Composable
private fun SettingsSections(
    state: SettingsUiState,
    versionName: String,
    onManageAccount: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    SectionLabel(stringResource(R.string.settings_section_account))
    Card {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onManageAccount).padding(VotDimens.space14),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.profile_account), color = VinylTextEmphasis)
            Text(stringResource(R.string.profile_account_manage), color = VinylTextMuted)
        }
    }

    Spacer(Modifier.height(VotDimens.space20))
    SectionLabel(stringResource(R.string.settings_section_stats))
    Card {
        StatsBlock(stringResource(R.string.settings_stats_week), state.weekStats)
        Spacer(Modifier.height(VotDimens.space8))
        StatsBlock(stringResource(R.string.settings_stats_month), state.monthStats)
        Text(
            stringResource(R.string.settings_stats_note),
            style = MaterialTheme.typography.bodySmall,
            color = VinylTextMuted,
            modifier = Modifier.padding(start = VotDimens.space14, end = VotDimens.space14, bottom = VotDimens.space14),
        )
    }

    Spacer(Modifier.height(VotDimens.space20))
    SectionLabel(stringResource(R.string.settings_section_about))
    Card {
        Row(Modifier.fillMaxWidth().padding(VotDimens.space14), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.settings_version), color = VinylTextEmphasis)
            Text(versionName, color = VinylTextMuted)
        }
    }

    Spacer(Modifier.height(VotDimens.space32))
    OutlinedButton(onClick = onSignOutClick, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.profile_sign_out), color = VinylFeedbackErrorText)
    }
}

/** Une période : son titre, puis le temps d'écoute, le nombre d'écoutes, l'artiste et le titre en tête. */
@Composable
private fun StatsBlock(
    title: String,
    stats: ListeningStats?,
) {
    val empty = stringResource(R.string.settings_stats_empty)
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = VinylTextSecondary,
        modifier = Modifier.padding(start = VotDimens.space14, end = VotDimens.space14, top = VotDimens.space14),
    )
    StatRow(stringResource(R.string.settings_stats_time), stats?.let { formatListeningTime(it.listeningMs) } ?: empty)
    StatRow(stringResource(R.string.settings_stats_plays), stats?.playCount?.toString() ?: empty)
    StatRow(stringResource(R.string.settings_stats_top_artist), stats?.topArtist ?: empty)
    StatRow(stringResource(R.string.settings_stats_top_track), stats?.topTrack ?: empty)
}

@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = VotDimens.space14, vertical = VotDimens.space8),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = VinylTextEmphasis)
        Text(value, color = VinylTextMuted, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

/** « 12 h 05 » au-delà d'une heure, « 42 min » en deçà. */
@Composable
private fun formatListeningTime(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) {
        stringResource(R.string.settings_stats_duration_hm, minutes / 60, minutes % 60)
    } else {
        stringResource(R.string.settings_stats_duration_m, minutes)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary, modifier = Modifier.padding(bottom = VotDimens.space8))
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(VinylSurfaceCard, MaterialTheme.shapes.medium)) { content() }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0D12, heightDp = 700)
@Composable
private fun SettingsScreenPreview() {
    AndroidAppTheme {
        SettingsScreen(
            state =
                SettingsUiState(
                    userName = "Théo",
                    isPremium = true,
                    albumCount = 243,
                    likedCount = 1284,
                    followingCount = 61,
                    weekStats = ListeningStats(38, 8_040_000, "Air", "La Femme d'argent"),
                    monthStats = ListeningStats(161, 34_200_000, "Daft Punk", "Alive 2007"),
                ),
            versionName = "0.1.0",
            onBack = {},
            onManageAccount = {},
            onSignOut = {},
        )
    }
}
