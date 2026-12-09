package app.tail.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkScheme = darkColorScheme(
    background = Neutral.N950,
    onBackground = Neutral.N50,
    surface = Neutral.N950,
    onSurface = Neutral.N50,
    onSurfaceVariant = Neutral.N300,
    surfaceContainerLowest = Neutral.N1000,
    surfaceContainerLow = Neutral.N900,
    surfaceContainer = Neutral.N850,
    surfaceContainerHigh = Neutral.N800,
    surfaceContainerHighest = Neutral.N700,
    outline = Neutral.N500,
    outlineVariant = Neutral.N700,
    primary = Indigo.I300,
    onPrimary = Indigo.I900,
    primaryContainer = Indigo.I800,
    onPrimaryContainer = Indigo.I100,
    error = Red.R300,
    onError = Red.R900,
    errorContainer = Red.R900,
    onErrorContainer = Red.R100,
    inverseSurface = Neutral.N100,
    inverseOnSurface = Neutral.N900,
    scrim = Color(0x99000000),
)

// radius/xs..xl from the Figma "Layout" collection.
private val TailShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val LocalTailColors = staticCompositionLocalOf { DarkTailColors }

val MaterialTheme.tail: TailColors
    @Composable get() = LocalTailColors.current

// Dark only for now. A light scheme is a second Theme collection in Figma, planned after the core flows.
@Composable
fun TailTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTailColors provides DarkTailColors) {
        MaterialTheme(colorScheme = DarkScheme, typography = TailTypography, shapes = TailShapes, content = content)
    }
}
