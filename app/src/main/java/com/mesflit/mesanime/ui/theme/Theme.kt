package com.mesflit.mesanime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.mesflit.mesanime.data.AccentTheme

object MesColors {
    /** Backed by snapshot state so every composable reading the accent recomposes on change. */
    var accentTheme by mutableStateOf(AccentTheme.RED)

    val Background = Color(0xFF0B0D12)
    val Card = Color(0xFF151923)
    val CardElevated = Color(0xFF1D2332)
    val Border = Color(0xFF232938)
    val TextPrimary = Color(0xFFEEF1F7)
    val TextMuted = Color(0xFF8B95A7)
    val Accent: Color get() = Color(accentTheme.main)
    val AccentDark: Color get() = Color(accentTheme.dark)
    val OkGreen = Color(0xFF3ECF6E)
    val Gold = Color(0xFFF5C542)
    val ProgressTrack = Color(0xFF2A3142)
}

@Composable
fun MesAnimeTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = MesColors.Accent,
        onPrimary = Color.White,
        secondary = MesColors.Gold,
        onSecondary = Color.Black,
        tertiary = MesColors.OkGreen,
        background = MesColors.Background,
        onBackground = MesColors.TextPrimary,
        surface = MesColors.Card,
        onSurface = MesColors.TextPrimary,
        surfaceVariant = MesColors.CardElevated,
        onSurfaceVariant = MesColors.TextMuted,
        outline = MesColors.Border,
        error = Color(0xFFFF5252),
        onError = Color.White
    )
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
