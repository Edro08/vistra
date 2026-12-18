package com.edro08.vistra.ui.viewer.video

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.ui.components.toThumbnailModel
import com.edro08.vistra.ui.theme.GeistMonoFontFamily
import com.edro08.vistra.ui.theme.VistraColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerPage(
    video: MediaItem.VideoFile,
    isActivePage: Boolean,
    controller: VideoPlayerController,
    controlsVisible: Boolean,
    initialLoop: Boolean,
    initialMute: Boolean,
    onToggleControls: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playbackState by controller.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackOnLeft by remember { mutableStateOf(false) }
    var seekFeedbackJob by remember { mutableStateOf<Job?>(null) }

    // Prepare & start playback only when this page is the active pager item
    LaunchedEffect(isActivePage, video.path) {
        if (isActivePage) {
            controller.prepareAndPlay(
                filePath = video.path,
                loopDefault = initialLoop,
                muteDefault = initialMute,
            )
        } else {
            controller.pauseIfActive(video.path)
        }
    }

    // Periodic scrubber position sync while active and playing (80ms for smooth short-clip scrubbing)
    LaunchedEffect(isActivePage, playbackState.isPlaying, video.path) {
        while (isActivePage && playbackState.activePath == video.path && playbackState.isPlaying) {
            controller.syncPosition()
            delay(80L)
        }
    }

    // Strict lifecycle safety: pause immediately on ON_PAUSE / ON_STOP (AC-12)
    DisposableEffect(lifecycleOwner, isActivePage, video.path) {
        val observer = LifecycleEventObserver { _, event ->
            if (isActivePage && (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP)) {
                controller.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.pauseIfActive(video.path)
        }
    }

    val isBoundToThisVideo = isActivePage && playbackState.activePath == video.path
    val player = if (isBoundToThisVideo) controller.exoPlayer else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VistraColors.CanvasBlack)
            .onSizeChanged { containerSize = it }
            .pointerInput(video.path, isActivePage) {
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { tapOffset ->
                        if (!isActivePage || playbackState.hasError) return@detectTapGestures
                        val width = containerSize.width.toFloat()
                        if (width <= 0f) return@detectTapGestures
                        when {
                            tapOffset.x < width * 0.4f -> {
                                controller.seekBy(-10_000L)
                                seekFeedbackOnLeft = true
                                seekFeedbackText = "↺ -10s"
                                seekFeedbackJob?.cancel()
                                seekFeedbackJob = scope.launch {
                                    delay(650L)
                                    seekFeedbackText = null
                                }
                            }
                            tapOffset.x > width * 0.6f -> {
                                controller.seekBy(10_000L)
                                seekFeedbackOnLeft = false
                                seekFeedbackText = "+10s ↻"
                                seekFeedbackJob?.cancel()
                                seekFeedbackJob = scope.launch {
                                    delay(650L)
                                    seekFeedbackText = null
                                }
                            }
                            else -> {
                                controller.togglePlayPause()
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            !isBoundToThisVideo -> {
                // Static cached thumbnail while adjacent/inactive in HorizontalPager
                AsyncImage(
                    model = video.toThumbnailModel(),
                    contentDescription = video.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            playbackState.hasError -> {
                VideoErrorCard(
                    fileName = video.name,
                    onOpenDetails = onOpenDetails,
                )
            }

            player != null -> {
                val aspectRatio = playbackState.aspectRatio
                val surfaceModifier = if (aspectRatio != null && aspectRatio > 0f) {
                    Modifier.aspectRatio(aspectRatio)
                } else {
                    Modifier.fillMaxSize()
                }
                PlayerSurface(
                    player = player,
                    surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                    modifier = surfaceModifier,
                )
            }
        }

        // Buffering spinner
        if (isBoundToThisVideo && playbackState.isBuffering && !playbackState.hasError) {
            CircularProgressIndicator(
                color = VistraColors.AccentPrimary,
                modifier = Modifier.size(36.dp),
            )
        }

        // Subtle center Play button ONLY when paused and dock controls are hidden (no duplicate Play/Pause)
        val showCenterButton = isBoundToThisVideo &&
            !playbackState.hasError &&
            !playbackState.isBuffering &&
            !playbackState.isPlaying &&
            !controlsVisible
        AnimatedVisibility(
            visible = showCenterButton,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                onClick = controller::togglePlayPause,
                shape = RoundedCornerShape(8.dp),
                color = Color(0xDB0D0D0F),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pausar" else "Reproducir",
                        tint = VistraColors.TextPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }

        // Transient ±10s seek feedback pill
        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (seekFeedbackOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 36.dp),
        ) {
            seekFeedbackText?.let { label ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xDB0D0D0F),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = label,
                        fontFamily = GeistMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = VistraColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoErrorCard(
    fileName: String,
    onOpenDetails: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF0D0D0F),
        border = BorderStroke(1.dp, Color(0x66EF4444)),
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 340.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No se pudo reproducir el video",
                style = MaterialTheme.typography.titleMedium,
                color = VistraColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Formato o códec no compatible con el decodificador de hardware del dispositivo ($fileName).",
                style = MaterialTheme.typography.bodySmall,
                color = VistraColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onOpenDetails,
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VistraColors.AccentPrimary,
                    contentColor = VistraColors.TextOnAccent,
                ),
            ) {
                Text("Ver detalles")
            }
        }
    }
}
