package com.edro08.vistra.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.edro08.vistra.domain.model.PixelGradientTheme

object VistraDimens {
    val PixelCornerRadius = 4.dp
    val AlbumCornerRadius = 4.dp
    val DenseGridGap = 2.dp
    val AlbumGridHorizontalGap = 10.dp
    val AlbumGridVerticalGap = 14.dp
    val ScreenHorizontalPadding = 16.dp
    val TopBarButtonSize = 36.dp
    val FabSize = 48.dp
    val SheetCornerRadius = 12.dp
}

@Composable
fun VistraTheme(
    gradientTheme: PixelGradientTheme = PixelGradientTheme.ARGON,
    content: @Composable () -> Unit,
) {
    val gradientSpec = gradientTheme.toSpec()
    val colorScheme = darkColorScheme(
        primary = gradientSpec.primary,
        onPrimary = VistraColors.TextOnAccent,
        primaryContainer = gradientSpec.soft,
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
    CompositionLocalProvider(LocalVistraGradient provides gradientSpec) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VistraTypography,
            content = content,
        )
    }
}
