package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DualFrameDarkScheme = darkColorScheme(
    primary = LandscapeSkyBlue,
    onPrimary = StudioBlack,
    primaryContainer = StudioSurfaceHighest,
    onPrimaryContainer = HudTextPrimary,
    secondary = PortraitAmber,
    onSecondary = StudioBlack,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = HudTextPrimary,
    tertiary = LevelEmerald,
    onTertiary = StudioBlack,
    background = StudioBackground,
    onBackground = HudTextPrimary,
    surface = StudioSurface,
    onSurface = HudTextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = HudTextSecondary,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = RecCrimson,
    onError = HudTextPrimary
)

@Composable
fun DualFrameTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DualFrameDarkScheme,
        typography = DualFrameTypography,
        content = content
    )
}
