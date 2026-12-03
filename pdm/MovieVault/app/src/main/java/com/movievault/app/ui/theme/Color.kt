package com.movievault.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal data class MovieVaultPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val red: Color,
    val text: Color,
    val muted: Color,
)

internal val DarkMovieVaultPalette = MovieVaultPalette(
    background = Color(0xFF09090B),
    surface = Color(0xFF151518),
    surfaceElevated = Color(0xFF202024),
    red = Color(0xFFE23B45),
    text = Color(0xFFF4F1F1),
    muted = Color(0xFF929096),
)

internal val LightMovieVaultPalette = MovieVaultPalette(
    background = Color(0xFFF7F5F5),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEAE7E8),
    red = Color(0xFFC72F3A),
    text = Color(0xFF1A1718),
    muted = Color(0xFF686367),
)

internal val LocalMovieVaultPalette = staticCompositionLocalOf { DarkMovieVaultPalette }

val VaultBackground: Color @Composable get() = LocalMovieVaultPalette.current.background
val VaultSurface: Color @Composable get() = LocalMovieVaultPalette.current.surface
val VaultSurfaceElevated: Color @Composable get() = LocalMovieVaultPalette.current.surfaceElevated
val VaultRed: Color @Composable get() = LocalMovieVaultPalette.current.red
val VaultText: Color @Composable get() = LocalMovieVaultPalette.current.text
val VaultMuted: Color @Composable get() = LocalMovieVaultPalette.current.muted
