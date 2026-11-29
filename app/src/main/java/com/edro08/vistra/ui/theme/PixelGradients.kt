package com.edro08.vistra.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.edro08.vistra.domain.model.PixelGradientTheme

@Immutable
data class VistraGradientSpec(
    val theme: PixelGradientTheme,
    val colors: List<Color>,
    val primary: Color,
    val soft: Color,
) {
    val horizontalBrush: Brush get() = Brush.horizontalGradient(colors)
    val borderBrush: Brush get() = Brush.linearGradient(colors.map { it.copy(alpha = 0.55f) })
    val subtleBorderBrush: Brush get() = Brush.linearGradient(colors.map { it.copy(alpha = 0.28f) })
}

fun PixelGradientTheme.toSpec(): VistraGradientSpec = when (this) {
    PixelGradientTheme.ARGON -> VistraGradientSpec(
        theme = this,
        colors = listOf(Color(0xFFFDEFF9), Color(0xFFEC38BC), Color(0xFF8B2FC9)),
        primary = Color(0xFFEC38BC),
        soft = Color(0x2EEC38BC),
    )
    PixelGradientTheme.JSHINE -> VistraGradientSpec(
        theme = this,
        colors = listOf(Color(0xFF12C2E9), Color(0xFFC471ED), Color(0xFFF64F59)),
        primary = Color(0xFFC471ED),
        soft = Color(0x2EC471ED),
    )
    PixelGradientTheme.NEUROMANCER -> VistraGradientSpec(
        theme = this,
        colors = listOf(Color(0xFFF953C6), Color(0xFFFF4B8B), Color(0xFFB91D73)),
        primary = Color(0xFFF953C6),
        soft = Color(0x2EF953C6),
    )
    PixelGradientTheme.BY_DESIGN -> VistraGradientSpec(
        theme = this,
        colors = listOf(Color(0xFF009FFF), Color(0xFF9D4EDD), Color(0xFFEC2F4B)),
        primary = Color(0xFF009FFF),
        soft = Color(0x2E009FFF),
    )
    PixelGradientTheme.MAGIC -> VistraGradientSpec(
        theme = this,
        colors = listOf(Color(0xFF59C173), Color(0xFFA17FE0), Color(0xFF7B4DFF)),
        primary = Color(0xFFA17FE0),
        soft = Color(0x2EA17FE0),
    )
    PixelGradientTheme.BLEEM -> VistraGradientSpec(
        theme = this,
        colors = listOf(Color(0xFF4293E6), Color(0xFF1FD1F9), Color(0xFF37E2D5)),
        primary = Color(0xFF1FD1F9),
        soft = Color(0x2E1FD1F9),
    )
}

val LocalVistraGradient = staticCompositionLocalOf { PixelGradientTheme.ARGON.toSpec() }
