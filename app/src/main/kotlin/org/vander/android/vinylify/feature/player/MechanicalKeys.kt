package org.vander.android.vinylify.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylArmMetal
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylInk
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.spotify.android.RepeatMode

private val KEY_HEIGHT = 40.dp
private val MAIN_KEY_HEIGHT = 44.dp
private const val MAIN_KEY_WEIGHT = 1.5f

/** Course d'une touche, qui est aussi l'épaisseur de son ombre au repos. */
private val KEY_TRAVEL = 6.dp
private val KEY_PRESSED_TRAVEL = 5.dp
private const val KEY_STROKE_MS = 90
private val KeyShape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val KeyShadow = Color.Black.copy(alpha = 0.73f)
private val KeyFace = Brush.verticalGradient(listOf(VinylArmMetal, VinylArmMetalDim))

/**
 * Commandes du Lecteur, en touches de platine à cassettes : elles s'enfoncent sous le doigt avec un
 * déclic, et restent enclenchées tant que leur fonction est active.
 */
@Composable
fun MechanicalKeys(
    playing: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space4),
        verticalAlignment = Alignment.Bottom,
    ) {
        Key(
            icon = Icons.Filled.Shuffle,
            label = stringResource(R.string.deck_key_shuffle),
            description = stringResource(R.string.content_desc_shuffle),
            latched = shuffle,
            toggle = true,
            onClick = onToggleShuffle,
        )
        Key(
            icon = Icons.Filled.SkipPrevious,
            label = stringResource(R.string.deck_key_previous),
            description = stringResource(R.string.content_desc_previous),
            onClick = onPrevious,
        )
        Key(
            icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            label = stringResource(if (playing) R.string.deck_key_pause else R.string.deck_key_play),
            description = stringResource(if (playing) R.string.content_desc_pause else R.string.content_desc_play),
            latched = playing,
            height = MAIN_KEY_HEIGHT,
            weight = MAIN_KEY_WEIGHT,
            onClick = onTogglePlayPause,
        )
        Key(
            icon = Icons.Filled.SkipNext,
            label = stringResource(R.string.deck_key_next),
            description = stringResource(R.string.content_desc_next),
            onClick = onNext,
        )
        Key(
            icon = if (repeat == RepeatMode.Track) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
            label = stringResource(R.string.deck_key_repeat),
            description = stringResource(R.string.content_desc_repeat),
            latched = repeat != RepeatMode.Off,
            toggle = true,
            onClick = onCycleRepeat,
        )
    }
}

/**
 * Une touche. La zone tactile ne bouge pas et couvre la course, pour atteindre 48 dp ; seule la
 * face dessinée s'enfonce.
 *
 * @param toggle la touche est un interrupteur : TalkBack annonce si elle est enclenchée.
 */
@Composable
private fun RowScope.Key(
    icon: ImageVector,
    label: String,
    description: String,
    onClick: () -> Unit,
    latched: Boolean = false,
    toggle: Boolean = false,
    height: Dp = KEY_HEIGHT,
    weight: Float = 1f,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk by animateDpAsState(if (pressed || latched) KEY_PRESSED_TRAVEL else 0.dp, tween(KEY_STROKE_MS), label = "key")
    val haptic = LocalHapticFeedback.current
    val click = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    // Libellés liés à la taille de la touche, qui ne grandit pas avec la police du système.
    val labelSize = with(LocalDensity.current) { 6.dp.toSp() }
    Box(
        Modifier
            .weight(weight)
            .height(height + KEY_TRAVEL + VotDimens.space2)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = click)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                if (toggle) selected = latched
                onClick {
                    click()
                    true
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Ombre : la tranche de la touche, que la face recouvre en s'enfonçant.
        Box(Modifier.fillMaxWidth().padding(top = VotDimens.space2).height(height).background(KeyShadow, KeyShape))
        Column(
            Modifier
                .fillMaxWidth()
                .offset(y = sunk - KEY_TRAVEL)
                .height(height)
                .background(KeyFace, KeyShape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = VinylInk, modifier = Modifier.size(18.dp))
            Text(label, style = DeckLabelTextStyle.copy(fontSize = labelSize, lineHeight = labelSize * 1.4f), color = VinylInk, maxLines = 1)
        }
    }
}
