package dev.billy.seaconditions.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SeaColors {
    val Sand = Color(0xFFF6F1E7)
    val SandDark = Color(0xFFEBE3D3)
    val Paper = Color(0xFFFFFDF8)
    val Ink = Color(0xFF122634)
    val InkSoft = Color(0xFF485E6E)
    val InkMuted = Color(0xFF7C8F9C)

    val Ocean = Color(0xFF145374)
    val Kelp = Color(0xFF167C55)
    val KelpBg = Color(0xFFDFF5EA)
    val KelpText = Color(0xFF0C4D34)

    val Amber = Color(0xFFC9730E)
    val AmberBg = Color(0xFFFEF0D5)
    val AmberText = Color(0xFF7A4100)

    val Coral = Color(0xFFD94F34)
    val SkipBg = Color(0xFFEFEAE0)
    val GoldButton = Color(0xFFFFD166)
    val AheadTint = Color(0xFFF1F8F4)
}

private val SeaColorScheme = lightColorScheme(
    primary = SeaColors.Ocean,
    onPrimary = Color.White,
    secondary = SeaColors.Kelp,
    onSecondary = Color.White,
    background = SeaColors.Sand,
    onBackground = SeaColors.Ink,
    surface = SeaColors.Paper,
    onSurface = SeaColors.Ink,
    surfaceVariant = SeaColors.SandDark,
    onSurfaceVariant = SeaColors.InkSoft,
    error = SeaColors.Coral
)

@Composable
fun SeaConditionsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SeaColorScheme,
        content = content
    )
}
