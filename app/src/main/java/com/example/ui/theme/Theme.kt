package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CinemaColorScheme = darkColorScheme(
    primary = CinemaTeal,
    secondary = CinemaGold,
    tertiary = CinemaOrange,
    background = CinemaBlack,
    surface = CinemaSlate,
    onPrimary = CinemaBlack,
    onSecondary = CinemaBlack,
    onBackground = CinemaWhite,
    onSurface = CinemaWhite,
    surfaceVariant = CinemaSlateLight
)

@Composable
fun CineMuseTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CinemaColorScheme,
        typography = Typography,
        content = content
    )
}
