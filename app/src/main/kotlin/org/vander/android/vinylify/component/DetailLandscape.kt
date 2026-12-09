package org.vander.android.vinylify.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.component.MarqueeLazyColumn

/** La pochette en paysage : la hauteur utile est d'environ 280 dp, de quoi la laisser entière sans écraser le reste. */
val LandscapeCoverSize = 200.dp

/**
 * Page de détail en paysage (Album, Playlist, Titres likés) : retour, pochette, infos et bouton au
 * centre, liste des titres à droite. La hauteur manque, la largeur non.
 */
@Composable
fun DetailLandscape(
    onBack: () -> Unit,
    cover: @Composable () -> Unit,
    info: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    tracks: LazyListScope.() -> Unit,
) {
    DetailLandscapeFrame(onBack, modifier) {
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { cover() }
        Column(Modifier.weight(1.1f).fillMaxHeight().padding(horizontal = VotDimens.space12), verticalArrangement = Arrangement.Center, content = info)
        MarqueeLazyColumn(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentPadding = PaddingValues(end = VotDimens.screenPadding, bottom = VotDimens.space12),
            verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
            content = tracks,
        )
    }
}

/** Le cadre seul : le retour à gauche, [content] à droite. Sert aussi aux états de chargement et d'échec. */
@Composable
fun DetailLandscapeFrame(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(modifier.statusBarsPadding().padding(bottom = VotDimens.space8)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
        }
        content()
    }
}
