package com.edro08.vistra.ui.viewer.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.vistra.ui.components.formatVideoDuration
import com.edro08.vistra.ui.theme.GeistMonoFontFamily
import com.edro08.vistra.ui.theme.VistraColors

private val ActiveVideoTint = Color(0xFF60A5FA)

/**
 * Geist OLED 5-icon bottom dock for active videos in Pager / Double-Page mode.
 * Reading-mode switcher is intentionally hidden (Gate 1 locked decision).
 */
@Composable
fun VideoControlsDock(
    state: VideoPlaybackState,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleLoop: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenDetails: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = state.durationMs.coerceAtLeast(0L)
    val currentFraction = if (durationMs > 0L) {
        (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sliderFraction = if (isScrubbing) scrubFraction else currentFraction
    val displayPosMs = if (isScrubbing) (scrubFraction * durationMs).toLong() else state.positionMs

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xEB0D0D0F),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Top row: interactive scrubber + GeistMono timecode
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Slider(
                    value = sliderFraction,
                    onValueChange = { fraction ->
                        isScrubbing = true
                        scrubFraction = fraction.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        val targetMs = (scrubFraction * durationMs).toLong()
                        onSeekTo(targetMs)
                        isScrubbing = false
                    },
                    enabled = durationMs > 0L && !state.hasError,
                    colors = SliderDefaults.colors(
                        thumbColor = VistraColors.AccentPrimary,
                        activeTrackColor = VistraColors.AccentPrimary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${formatVideoDuration(displayPosMs)} / ${formatVideoDuration(durationMs)}",
                    fontFamily = GeistMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = VistraColors.TextSecondary,
                    maxLines = 1,
                )
            }

            // Bottom row: 5 compact icons (Play/Pause, Mute, Loop, Details, Share)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onTogglePlayPause,
                    enabled = !state.hasError,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                        tint = VistraColors.TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    enabled = !state.hasError,
                ) {
                    Icon(
                        imageVector = if (state.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (state.isMuted) "Activar sonido" else "Silenciar",
                        tint = if (state.isMuted) ActiveVideoTint else VistraColors.TextPrimary,
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(
                    onClick = onToggleLoop,
                    enabled = !state.hasError,
                ) {
                    Icon(
                        imageVector = if (state.isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = if (state.isLooping) "Desactivar bucle" else "Activar bucle",
                        tint = if (state.isLooping) ActiveVideoTint else VistraColors.TextPrimary,
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(onClick = onOpenDetails) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Detalles",
                        tint = VistraColors.TextPrimary,
                        modifier = Modifier.size(21.dp),
                    )
                }

                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Compartir",
                        tint = VistraColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
