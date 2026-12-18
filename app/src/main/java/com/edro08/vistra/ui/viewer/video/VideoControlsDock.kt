package com.edro08.vistra.ui.viewer.video

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.vistra.ui.components.formatVideoDuration
import com.edro08.vistra.ui.theme.GeistMonoFontFamily
import com.edro08.vistra.ui.theme.VistraColors

private val ActiveVideoTint = Color(0xFF60A5FA)

/**
 * Variante 3 — Geist OLED Video Bottom Overlay:
 * - Full-width subtle bottom gradient with custom thin rounded scrubber (white track + circular thumb)
 *   and GeistMono start/total timecodes underneath.
 * - Centered compact Geist OLED 5-icon dock ([ Play/Pause · Mute · Loop | Details · Share ])
 *   matching Vistra's image viewer dock silhouette.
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
    onScrubbingChanged: (Boolean) -> Unit = {},
    onInteraction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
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

    DisposableEffect(Unit) {
        onDispose { onScrubbingChanged(false) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.60f),
                        Color.Black.copy(alpha = 0.86f),
                    ),
                ),
            )
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(
                start = if (isLandscape) 28.dp else 16.dp,
                end = if (isLandscape) 28.dp else 16.dp,
                top = if (isLandscape) 18.dp else 28.dp,
                bottom = if (isLandscape) 12.dp else 16.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Floating thin rounded scrubber + timecodes underneath
        VideoScrubberBar(
            fraction = sliderFraction,
            isScrubbing = isScrubbing,
            enabled = durationMs > 0L && !state.hasError,
            onScrubStart = { fraction ->
                isScrubbing = true
                scrubFraction = fraction
                onScrubbingChanged(true)
                onInteraction()
                onSeekTo((fraction * durationMs).toLong())
            },
            onScrubMove = { fraction ->
                scrubFraction = fraction
                onSeekTo((fraction * durationMs).toLong())
            },
            onScrubEnd = { fraction ->
                onSeekTo((fraction * durationMs).toLong())
                isScrubbing = false
                onScrubbingChanged(false)
                onInteraction()
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatVideoDuration(displayPosMs),
                fontFamily = GeistMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
            )
            Text(
                text = formatVideoDuration(durationMs),
                fontFamily = GeistMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 10.dp))

        // Centered compact Geist OLED 5-icon dock (same silhouette as image dock)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xE60D0D0F),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = {
                        onInteraction()
                        onTogglePlayPause()
                    },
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
                    onClick = {
                        onInteraction()
                        onToggleMute()
                    },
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
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onToggleLoop()
                    },
                    enabled = !state.hasError,
                ) {
                    Icon(
                        imageVector = if (state.isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = if (state.isLooping) "Desactivar bucle" else "Activar bucle",
                        tint = if (state.isLooping) ActiveVideoTint else VistraColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(18.dp)
                        .background(Color.White.copy(alpha = 0.16f)),
                )

                IconButton(
                    onClick = {
                        onInteraction()
                        onOpenDetails()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Detalles",
                        tint = VistraColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onShare()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Compartir",
                        tint = VistraColors.TextPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoScrubberBar(
    fraction: Float,
    isScrubbing: Boolean,
    enabled: Boolean,
    onScrubStart: (Float) -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnStart by rememberUpdatedState(onScrubStart)
    val currentOnMove by rememberUpdatedState(onScrubMove)
    val currentOnEnd by rememberUpdatedState(onScrubEnd)

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val target = (offset.x / w).coerceIn(0f, 1f)
                    currentOnStart(target)
                    currentOnEnd(target)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var lastFraction = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        lastFraction = (offset.x / w).coerceIn(0f, 1f)
                        currentOnStart(lastFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        lastFraction = (change.position.x / w).coerceIn(0f, 1f)
                        currentOnMove(lastFraction)
                    },
                    onDragEnd = {
                        currentOnEnd(lastFraction)
                    },
                    onDragCancel = {
                        currentOnEnd(lastFraction)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val thumbRadius = if (isScrubbing) 7.5.dp.toPx() else 6.dp.toPx()
            val trackStroke = if (isScrubbing) 4.dp.toPx() else 3.dp.toPx()
            val centerY = size.height / 2f
            val startX = thumbRadius
            val endX = (size.width - thumbRadius).coerceAtLeast(startX)
            val clamped = fraction.coerceIn(0f, 1f)
            val activeX = startX + (endX - startX) * clamped

            // Inactive rounded track
            drawLine(
                color = Color.White.copy(alpha = 0.24f),
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round,
            )

            // Active rounded track
            if (activeX > startX) {
                drawLine(
                    color = Color.White,
                    start = Offset(startX, centerY),
                    end = Offset(activeX, centerY),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round,
                )
            }

            // Subtle dark halo behind white circular thumb for bright videos
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(activeX, centerY),
            )
            // Circular white thumb
            drawCircle(
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
                radius = thumbRadius,
                center = Offset(activeX, centerY),
            )
        }
    }
}
