package app.tail.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.tail.R

// Variable fonts (OFL): Inter for text, JetBrains Mono for numbers and addresses.
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variable(res: Int, w: FontWeight) =
    Font(res, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))

val Inter = FontFamily(
    variable(R.font.inter, FontWeight.Normal),
    variable(R.font.inter, FontWeight.Medium),
    variable(R.font.inter, FontWeight.SemiBold),
    variable(R.font.inter, FontWeight.Bold),
)

val JetBrainsMono = FontFamily(
    variable(R.font.jetbrains_mono, FontWeight.Normal),
    variable(R.font.jetbrains_mono, FontWeight.Medium),
)

private fun t(size: Int, line: Int, w: FontWeight, tracking: Float = 0f, family: FontFamily = Inter) =
    TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, fontWeight = w, letterSpacing = tracking.sp)

// Figma "Type" variables.
val TailTypography = Typography(
    displaySmall = t(36, 44, FontWeight.Bold),
    headlineMedium = t(28, 36, FontWeight.SemiBold),
    headlineSmall = t(24, 32, FontWeight.SemiBold),
    titleLarge = t(22, 28, FontWeight.SemiBold),
    titleMedium = t(16, 24, FontWeight.SemiBold, 0.15f),
    titleSmall = t(14, 20, FontWeight.SemiBold, 0.1f),
    bodyLarge = t(16, 24, FontWeight.Normal, 0.5f),
    bodyMedium = t(14, 20, FontWeight.Normal, 0.25f),
    bodySmall = t(12, 16, FontWeight.Normal, 0.4f),
    labelLarge = t(14, 20, FontWeight.Medium, 0.1f),
    labelMedium = t(12, 16, FontWeight.Medium, 0.5f),
    labelSmall = t(11, 16, FontWeight.Medium, 0.5f),
)

object Mono {
    val title = t(20, 28, FontWeight.Medium, family = JetBrainsMono)
    val body = t(14, 20, FontWeight.Normal, family = JetBrainsMono)
    val label = t(12, 16, FontWeight.Medium, family = JetBrainsMono)
    fun big(size: TextUnit) = TextStyle(fontFamily = JetBrainsMono, fontSize = size, fontWeight = FontWeight.Medium)
}
