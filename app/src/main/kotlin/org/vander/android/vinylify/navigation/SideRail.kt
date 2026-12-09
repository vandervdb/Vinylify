package org.vander.android.vinylify.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylNavIconInactive
import org.vander.android.vinylify.designsystem.VinylOutline
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import org.vander.android.vinylify.designsystem.VotDimens

private val RailShape = RoundedCornerShape(36.dp)
private val RailItemShape = RoundedCornerShape(14.dp)

/** Largeur du rail ; le contenu des écrans se décale de [RailInset], marges comprises. */
val RailWidth = 76.dp
val RailInset = RailWidth + 12.dp

/**
 * Le rail d'onglets des écrans en paysage (page « Autres écrans paysage » de la maquette) : il remplace
 * le [BottomBar] quand la hauteur manque. Comme lui, il ne garde aucun état : l'appelant dérive
 * [selected] de la pile et navigue dans [onSelect]. Seul l'onglet choisi porte son libellé, sous l'icône.
 */
@Composable
fun SideRail(
    selected: NavItem?,
    onSelect: (NavItem) -> Unit,
    modifier: Modifier = Modifier,
    navItems: List<NavItem> = NavItem.all,
) {
    Column(
        modifier =
            modifier
                .width(RailWidth)
                .background(VinylSurfaceHigh, RailShape)
                .border(1.dp, VinylOutline, RailShape)
                .padding(horizontal = VotDimens.space6, vertical = VotDimens.space12),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        navItems.forEach { item ->
            RailItem(item = item, selected = item == selected, onClick = { onSelect(item) })
        }
    }
}

@Composable
private fun RailItem(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(item.labelRes)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RailItemShape)
                .background(if (selected) VinylCopper.copy(alpha = 0.18f) else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(vertical = VotDimens.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = if (selected) null else label,
            tint = if (selected) VinylCopperSoft else VinylNavIconInactive,
            modifier = Modifier.size(VotDimens.dockIcon),
        )
        if (selected) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                color = VinylCopperSoft,
                maxLines = 1,
            )
        }
    }
}
