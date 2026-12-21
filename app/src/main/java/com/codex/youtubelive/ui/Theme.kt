package com.codex.youtubelive.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val YoutubeRed = Color(0xFFFF3D36)
val Ink = Color(0xFFF5F5F5)
val Muted = Color(0xFFA7ADB3)
val PageBackground = Color(0xFF070909)
val PanelBackground = Color(0xFF101314)
val PanelRaised = Color(0xFF191D1F)
val PanelLine = Color(0xFF30363A)
val Danger = Color(0xFFFF6B63)
val Mint = Color(0xFF82E6B5)

private val DarkColors = darkColorScheme(
    primary = YoutubeRed,
    onPrimary = Color.White,
    secondary = Color(0xFFFF8A80),
    onSecondary = Color(0xFF260000),
    background = PageBackground,
    onBackground = Ink,
    surface = PanelBackground,
    onSurface = Ink,
    surfaceVariant = PanelRaised,
    onSurfaceVariant = Muted,
    outline = PanelLine,
    error = Danger,
    onError = Color(0xFF2B0000)
)

@Composable
fun YoutubeLiveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
