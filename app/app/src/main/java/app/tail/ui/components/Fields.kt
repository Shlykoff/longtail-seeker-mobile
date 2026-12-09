package app.tail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.tail.ui.theme.Mono

/**
 * Figma "TextField": label above a 56 dp field, supporting text below. State comes from the data:
 * Default (empty), Focused, Filled, Error. The clear button shows once there is text.
 */
@Composable
fun TailTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    supportingText: String? = null,
    isError: Boolean = false,
    leadingIcon: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val c = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    val (borderColor, borderWidth) = when {
        isError -> c.error to 2.dp
        focused -> c.primary to 2.dp
        value.isEmpty() -> c.outlineVariant to 1.dp
        else -> c.outline to 1.dp
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        BasicTextField(
            value = value, onValueChange = onValueChange, singleLine = true,
            textStyle = Mono.body.copy(color = c.onSurface),
            cursorBrush = SolidColor(c.primary),
            interactionSource = source,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxSize().clip(shape).background(c.surfaceContainerLow).border(borderWidth, borderColor, shape).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (leadingIcon != null) Icon(leadingIcon, null, Modifier.size(24.dp), tint = c.onSurfaceVariant)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1)
                        inner()
                    }
                    if (value.isNotEmpty()) Icon(TailIcons.X, "Clear", Modifier.size(24.dp).clickable { onValueChange("") }, tint = c.onSurfaceVariant)
                }
            },
        )
        if (supportingText != null) Text(supportingText, style = MaterialTheme.typography.bodySmall, color = if (isError) c.error else c.onSurfaceVariant)
    }
}
