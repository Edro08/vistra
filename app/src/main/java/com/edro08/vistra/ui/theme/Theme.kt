package com.edro08.vistra.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

object VistraDimens {
    val AlbumCornerRadius = 12.dp
    val DenseGridGap = 2.dp
    val AlbumGridHorizontalGap = 10.dp
    val AlbumGridVerticalGap = 14.dp
    val ScreenHorizontalPadding = 16.dp
    val TopBarButtonSize = 36.dp
    val FabSize = 48.dp
    val SheetCornerRadius = 22.dp
}

private val VistraDarkColorScheme = darkColorScheme(
    primary = VistraColors.AccentPrimary,
    onPrimary = VistraColors.TextOnAccent,
    primaryContainer = VistraColors.AccentSoft,
    onPrimaryContainer = VistraColors.TextPrimary,
    background = VistraColors.CanvasBlack,
    onBackground = VistraColors.TextPrimary,
    surface = VistraColors.SurfaceDark,
    onSurface = VistraColors.TextPrimary,
    surfaceVariant = VistraColors.Elevated,
    onSurfaceVariant = VistraColors.TextSecondary,
    outline = VistraColors.GlassBorder,
    error = VistraColors.StatusError,
)

@Composable
fun VistraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VistraDarkColorScheme,
        typography = VistraTypography,
        content = content,
    )
}
