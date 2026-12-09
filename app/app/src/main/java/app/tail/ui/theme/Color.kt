package app.tail.ui.theme

import androidx.compose.ui.graphics.Color

// Figma "Primitives" and "Theme / Dark" variables, 1:1.
object Neutral {
    val N50 = Color(0xFFF6F7F9)
    val N100 = Color(0xFFEAECF0)
    val N300 = Color(0xFFAFB5C5)
    val N400 = Color(0xFF8991A9)
    val N500 = Color(0xFF656E8B)
    val N700 = Color(0xFF383D4D)
    val N800 = Color(0xFF272A35)
    val N850 = Color(0xFF1E2129)
    val N900 = Color(0xFF181A21)
    val N950 = Color(0xFF111318)
    val N1000 = Color(0xFF0B0C0F)
}

object Indigo {
    val I100 = Color(0xFFE1E2F9)
    val I300 = Color(0xFF9C9FEC)
    val I800 = Color(0xFF191D85)
    val I900 = Color(0xFF12145E)
}

object Green {
    val G100 = Color(0xFFE4F6ED)
    val G300 = Color(0xFFA7E2C4)
    val G900 = Color(0xFF1C5438)
}

object Amber {
    val A100 = Color(0xFFFDF2DE)
    val A300 = Color(0xFFF7D592)
    val A900 = Color(0xFF684808)
}

object Red {
    val R100 = Color(0xFFFAE2E1)
    val R300 = Color(0xFFEDA19B)
    val R900 = Color(0xFF5F1611)
}

/** Semantic colors that Material3 has no slot for (success / warning). */
data class TailColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

val DarkTailColors = TailColors(
    success = Green.G300,
    onSuccess = Green.G900,
    successContainer = Green.G900,
    onSuccessContainer = Green.G100,
    warning = Amber.A300,
    onWarning = Amber.A900,
    warningContainer = Amber.A900,
    onWarningContainer = Amber.A100,
)
