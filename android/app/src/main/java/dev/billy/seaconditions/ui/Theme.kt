package dev.billy.seaconditions.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SeaColors {
    val Bg = Color(0xFF071A21)
    val Card = Color(0xFF0D2D38)
    val CardHero = Color(0xFF103542)
    val Border = Color(0xFF1B4B5C)
    val Text = Color(0xFFF3F7F8)
    val TextSoft = Color(0xFF9DC0CB)
    val TextMuted = Color(0xFF6C919E)

    val Gold = Color(0xFFF2C94C)
    val GoldDark = Color(0xFF10252D)
    val Coral = Color(0xFFE8745B)

    val GoBg = Color(0xFF1BB978)
    val GoText = Color(0xFF06291B)
    val FairBg = Color(0xFFF2C94C)
    val FairText = Color(0xFF2B2104)
    val SkipBg = Color(0xFF234957)
    val SkipText = Color(0xFF9DC0CB)
}

private val SeaColorScheme = darkColorScheme(
    primary = SeaColors.Gold,
    onPrimary = SeaColors.GoldDark,
    secondary = SeaColors.GoBg,
    onSecondary = SeaColors.GoText,
    background = SeaColors.Bg,
    onBackground = SeaColors.Text,
    surface = SeaColors.Card,
    onSurface = SeaColors.Text,
    surfaceVariant = SeaColors.CardHero,
    onSurfaceVariant = SeaColors.TextSoft,
    error = SeaColors.Coral
)

@Composable
fun SeaConditionsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SeaColorScheme,
        content = content
    )
}
