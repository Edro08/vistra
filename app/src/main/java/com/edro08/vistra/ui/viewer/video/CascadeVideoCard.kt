package com.edro08.vistra.ui.viewer.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.ui.components.VideoDurationBadge
import com.edro08.vistra.ui.components.rememberVideoDurationMs
import com.edro08.vistra.ui.components.toThumbnailModel
import com.edro08.vistra.ui.theme.VistraColors

/**
 * Cascade Mode (Option B — Locked Gate 1):
 * Renders a compact static cached thumbnail with a centered Estilo 4 `▶` overlay
 * and bottom-right duration pill. Zero ExoPlayer instances are created while scrolling
 * vertically; tapping jumps straight to Pager mode at this video's index.
 */
@Composable
fun CascadeVideoCard(
    video: MediaItem.VideoFile,
    onOpenInPager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val durationMs = rememberVideoDurationMs(
        filePath = video.path,
        lastModified = video.lastModified,
        initialDurationMs = video.durationMs,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(VistraColors.SurfaceDark)
            .clickable(onClick = onOpenInPager),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = video.toThumbnailModel(),
            contentDescription = video.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xDB0D0D0F),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Reproducir video",
                    tint = VistraColors.TextPrimary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        VideoDurationBadge(
            durationMs = durationMs,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        )
    }
}
