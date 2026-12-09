package app.tail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Figma "Button": Style x Size x State. State is derived: Disabled from `enabled`, Pressed from the touch. */
enum class ButtonStyle { Primary, Tonal, Outline, Text, Danger }

enum class ButtonSize(val height: Dp, val horizontal: Dp) { L(48.dp, 24.dp), M(40.dp, 16.dp) }

private data class ButtonColors(val container: Color, val content: Color, val border: Color? = null)

@Composable
private fun buttonColors(style: ButtonStyle, enabled: Boolean, pressed: Boolean): ButtonColors {
    val c = MaterialTheme.colorScheme
    val none = Color.Transparent
    return when (style) {
        ButtonStyle.Primary -> when {
            !enabled -> ButtonColors(c.surfaceContainerHigh, c.outline)
            pressed -> ButtonColors(c.primaryContainer, c.onPrimaryContainer)
            else -> ButtonColors(c.primary, c.onPrimary)
        }
        ButtonStyle.Tonal -> when {
            !enabled -> ButtonColors(c.surfaceContainer, c.outline)
            pressed -> ButtonColors(c.surfaceContainerHighest, c.onSurface)
            else -> ButtonColors(c.surfaceContainerHigh, c.onSurface)
        }
        ButtonStyle.Outline -> when {
            !enabled -> ButtonColors(none, c.outline, c.outlineVariant)
            pressed -> ButtonColors(c.surfaceContainerHigh, c.primary, c.outline)
            else -> ButtonColors(none, c.primary, c.outline)
        }
        ButtonStyle.Text -> when {
            !enabled -> ButtonColors(none, c.outline)
            pressed -> ButtonColors(c.surfaceContainerHigh, c.primary)
            else -> ButtonColors(none, c.primary)
        }
        ButtonStyle.Danger -> when {
            !enabled -> ButtonColors(c.surfaceContainerHigh, c.outline)
            pressed -> ButtonColors(c.errorContainer, c.onErrorContainer)
            else -> ButtonColors(c.error, c.onError)
        }
    }
}

@Composable
fun TailButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    size: ButtonSize = ButtonSize.L,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val colors = buttonColors(style, enabled, pressed)
    Row(
        modifier.height(size.height).clip(CircleShape).background(colors.container)
            .then(if (colors.border != null) Modifier.border(1.dp, colors.border, CircleShape) else Modifier)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = size.horizontal),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = colors.content)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = colors.content, maxLines = 1)
    }
}

/** Figma "IconButton": Style x State, a 48 dp touch target around a 24 dp icon. */
enum class IconButtonStyle { Standard, Tonal }

@Composable
fun TailIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: IconButtonStyle = IconButtonStyle.Standard,
    enabled: Boolean = true,
    contentDescription: String? = null,
    tint: Color? = null,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val c = MaterialTheme.colorScheme
    val (container, content) = when (style) {
        IconButtonStyle.Standard -> when {
            !enabled -> Color.Transparent to c.outline
            pressed -> c.surfaceContainerHigh to c.onSurface
            else -> Color.Transparent to c.onSurfaceVariant
        }
        IconButtonStyle.Tonal -> when {
            !enabled -> c.surfaceContainer to c.outline
            pressed -> c.surfaceContainerHighest to c.onSurface
            else -> c.surfaceContainerHigh to c.onSurface
        }
    }
    Box(
        modifier.size(48.dp).clip(CircleShape).background(container)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(24.dp), tint = tint ?: content)
    }
}
