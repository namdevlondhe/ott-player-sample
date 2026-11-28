package dev.namdev.ottplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val ActivateKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Clickable for both a touch screen and a remote. Foundation's `clickable` is focusable only outside touch mode,
 * so a TV app that was ever touched (or a test) loses D-pad focus; this one is always focusable and activates on
 * center/enter.
 */
@Composable
fun Modifier.pressable(
    interaction: MutableInteractionSource,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val current by rememberUpdatedState(onClick)
    // Only a key-up whose key-down landed here clicks: the press that reveals the controls moves focus to a
    // button, and its key-up must not press that button.
    val pressed = remember { booleanArrayOf(false) }
    return this
        .semantics(mergeDescendants = true) {
            this.role = role
            onClick { current(); true }
        }
        .onKeyEvent {
            if (it.key !in ActivateKeys) return@onKeyEvent false
            when (it.type) {
                KeyEventType.KeyDown -> pressed[0] = true
                KeyEventType.KeyUp -> if (pressed[0]) {
                    pressed[0] = false
                    current()
                }
            }
            true
        }
        .onFocusChanged { if (!it.isFocused) pressed[0] = false }
        .focusable(interactionSource = interaction)
        .pointerInput(Unit) { detectTapGestures { current() } }
}

/** A round icon button with a focus ring. */
@Composable
fun RoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val dimens = LocalDimens.current
    Box(
        modifier
            .scale(if (focused) dimens.focusScale else 1f)
            .size(if (primary) dimens.iconButton + 12.dp else dimens.iconButton)
            .background(
                when {
                    focused -> OttColors.Focus
                    primary -> OttColors.Primary
                    else -> Color.White.copy(alpha = 0.12f)
                },
                CircleShape,
            )
            .semantics { contentDescription = description }
            .pressable(interaction, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (focused || primary) OttColors.OnPrimary else OttColors.OnSurface,
            modifier = Modifier.size(if (primary) 32.dp else 26.dp),
        )
    }
}

/** A pill with an optional icon, e.g. "Go live" or "Quality · Auto". */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = Color.White.copy(alpha = 0.12f),
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val dimens = LocalDimens.current
    Row(
        modifier
            .scale(if (focused) dimens.focusScale else 1f)
            .background(if (focused) OttColors.Focus else accent, RoundedCornerShape(50))
            .pressable(interaction, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val color = if (focused) OttColors.OnPrimary else OttColors.OnSurface
        icon?.let { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** The border a focused card or row gets. */
fun Modifier.focusBorder(focused: Boolean, shape: Shape, width: androidx.compose.ui.unit.Dp): Modifier =
    if (focused) border(width, OttColors.Focus, shape) else this
