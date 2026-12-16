package com.edro08.vistra.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.edro08.vistra.R
import com.edro08.vistra.domain.model.CbzPageKey
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.CoverSource
import com.edro08.vistra.domain.model.LooseThumbnailKey
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.domain.model.VideoThumbnailKey
import com.edro08.vistra.domain.repository.VideoMetadataProvider
import com.edro08.vistra.ui.theme.GeistMonoFontFamily
import com.edro08.vistra.ui.theme.LocalVistraGradient
import com.edro08.vistra.ui.theme.VistraColors
import com.edro08.vistra.ui.theme.VistraDimens
import java.io.File

val LocalVideoMetadataProvider = staticCompositionLocalOf<VideoMetadataProvider?> { null }

@Composable
fun rememberVideoDurationMs(
    filePath: String,
    lastModified: Long,
    initialDurationMs: Long? = null,
): Long? {
    val provider = LocalVideoMetadataProvider.current
    var durationMs by remember(filePath, lastModified, initialDurationMs) {
        mutableStateOf(
            initialDurationMs ?: provider?.peekDurationMs(filePath, lastModified),
        )
    }
    LaunchedEffect(filePath, lastModified, provider) {
        if (durationMs == null && provider != null) {
            durationMs = provider.getDurationMs(filePath, lastModified)
        }
    }
    return durationMs
}

fun CoverSource.toImageModel(): Any = when (this) {
    is CoverSource.FileCover -> LooseThumbnailKey(filePath, lastModified)
    is CoverSource.VideoCover -> VideoThumbnailKey(filePath, lastModified)
    is CoverSource.CbzCover -> CbzPageKey(cbzPath, entryName, lastModified)
}

fun MediaItem.toImageModel(): Any = when (this) {
    is MediaItem.ImageFile -> File(path)
    is MediaItem.VideoFile -> VideoThumbnailKey(path, lastModified)
    is MediaItem.CbzPage -> CbzPageKey(cbzPath, entryName, lastModified)
}

fun MediaItem.toThumbnailModel(): Any = when (this) {
    is MediaItem.ImageFile -> LooseThumbnailKey(path, lastModified)
    is MediaItem.VideoFile -> VideoThumbnailKey(path, lastModified)
    is MediaItem.CbzPage -> CbzPageKey(cbzPath, entryName, lastModified)
}

/**
 * Compact Geist OLED video duration pill (`▶ 0:14`, `▶ 1:05:22`) shown in the
 * bottom-right corner of video thumbnails and album covers whose cover is a video.
 */
@Composable
fun VideoDurationBadge(
    durationMs: Long?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = Color(0xD10D0D0F),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Video",
                tint = VistraColors.TextPrimary,
                modifier = Modifier.size(11.dp),
            )
            if (durationMs != null) {
                Text(
                    text = formatVideoDuration(durationMs),
                    fontFamily = GeistMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = VistraColors.TextPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

fun formatElementCount(count: Int): String = when {
    count == 1 -> "1 elemento"
    count >= 10_000 -> String.format(java.util.Locale.US, "%.1fk elementos", count / 1000.0)
    count >= 1_000 -> String.format(java.util.Locale.US, "%,d elementos", count)
    else -> "$count elementos"
}

@Composable
fun VistraCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color(0xFF0D0D0F),
) {
    val gradient = LocalVistraGradient.current
    Surface(
        onClick = onClick,
        modifier = modifier.size(VistraDimens.TopBarButtonSize),
        shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, gradient.subtleBorderBrush),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = VistraColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun VistraTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            VistraCircleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Volver",
                onClick = onBack,
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        val titleModifier = Modifier
            .weight(1f)
            .let { base ->
                if (onTitleClick != null) base.clickable(onClick = onTitleClick) else base
            }
            .basicMarquee()
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                brush = LocalVistraGradient.current.horizontalBrush,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = titleModifier,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Composable
fun <T> SegmentedModePill(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = VistraColors.SurfaceMuted,
        border = BorderStroke(1.dp, VistraColors.GlassBorder),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) VistraColors.AccentPrimary else Color.Transparent)
                        .clickable { onSelect(value) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) VistraColors.TextOnAccent else VistraColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumCard(
    collection: MediaCollection,
    displayName: String = collection.name,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(VistraDimens.AlbumCornerRadius))
                .background(VistraColors.SurfaceMuted)
                .border(
                    width = 0.5.dp,
                    color = VistraColors.BorderSubtle,
                    shape = RoundedCornerShape(VistraDimens.AlbumCornerRadius),
                ),
        ) {
            val cover = collection.cover
            if (cover != null) {
                AsyncImage(
                    model = cover.toImageModel(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = VistraColors.TextMuted,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            // Top-left origin tag: hidden dot-folder or .nomedia
            val originTag = when {
                collection.isHiddenDot -> "Oculta"
                collection.hasNomedia -> ".nomedia"
                else -> null
            }
            if (originTag != null) {
                OverlayTag(
                    text = originTag,
                    containerColor = VistraColors.GlassStrong,
                    textColor = VistraColors.TextSecondary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                )
            }

            // Top-right CBZ badge
            if (collection.type == CollectionType.CBZ) {
                OverlayTag(
                    text = "CBZ",
                    containerColor = LocalVistraGradient.current.primary.copy(alpha = 0.9f),
                    textColor = VistraColors.TextOnAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                )
            }

            // Bottom-right video duration pill when folder cover is a video
            if (cover is CoverSource.VideoCover) {
                val durationMs = rememberVideoDurationMs(cover.filePath, cover.lastModified)
                VideoDurationBadge(
                    durationMs = durationMs,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = formatElementCount(collection.itemCount),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OverlayTag(
    text: String,
    containerColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(VistraDimens.PixelCornerRadius))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
    }
}

@Composable
fun DensePhotoGrid(
    items: List<MediaItem>,
    onItemClick: (Int) -> Unit,
    resumePageIndex: Int? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(VistraDimens.DenseGridGap),
        verticalArrangement = Arrangement.spacedBy(VistraDimens.DenseGridGap),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { index, item ->
                when (item) {
                    is MediaItem.ImageFile -> item.path
                    is MediaItem.VideoFile -> item.path
                    is MediaItem.CbzPage -> "${item.cbzPath}#${item.entryName}#$index"
                }
            },
        ) { index, item ->
            val isResume = resumePageIndex != null && index == resumePageIndex
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(VistraColors.SurfaceDark)
                    .then(
                        if (isResume) {
                            Modifier.border(2.dp, VistraColors.AccentPrimary)
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onItemClick(index) },
            ) {
                AsyncImage(
                    model = item.toThumbnailModel(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item is MediaItem.VideoFile) {
                    val durationMs = rememberVideoDurationMs(
                        filePath = item.path,
                        lastModified = item.lastModified,
                        initialDurationMs = item.durationMs,
                    )
                    VideoDurationBadge(
                        durationMs = durationMs,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp),
                    )
                }
                if (isResume) {
                    OverlayTag(
                        text = "Pág. ${index + 1}",
                        containerColor = VistraColors.AccentPrimary,
                        textColor = VistraColors.TextOnAccent,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingSearchFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradient = LocalVistraGradient.current
    Surface(
        onClick = onClick,
        modifier = modifier.size(VistraDimens.FabSize),
        shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
        color = Color(0xFF0D0D0F),
        border = BorderStroke(1.dp, gradient.borderBrush),
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = R.drawable.ic_search_mono),
                contentDescription = "Buscar",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun SearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradient = LocalVistraGradient.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
        color = Color(0xFF0D0D0F),
        border = BorderStroke(1.dp, gradient.borderBrush),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_search_mono),
                contentDescription = null,
                tint = VistraColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = VistraColors.TextMuted,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = VistraColors.TextPrimary),
                    cursorBrush = SolidColor(VistraColors.AccentPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cerrar búsqueda",
                tint = VistraColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onClose),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortOrderSheet(
    currentSort: SortOrder,
    onSelectSort: (SortOrder) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VistraColors.SheetSurface,
        shape = RoundedCornerShape(
            topStart = VistraDimens.SheetCornerRadius,
            topEnd = VistraDimens.SheetCornerRadius,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Ordenar por",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(12.dp))

            val options = listOf(
                SortOrder.NAME_ASC to "Nombre (A → Z · orden natural)",
                SortOrder.NAME_DESC to "Nombre (Z → A · orden natural)",
                SortOrder.DATE_DESC to "Más recientes primero",
                SortOrder.DATE_ASC to "Más antiguos primero",
            )
            options.forEach { (order, label) ->
                val selected = order == currentSort
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onSelectSort(order)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) VistraColors.AccentPrimary else VistraColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = VistraColors.AccentPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionDetailSheet(
    title: String,
    path: String?,
    itemCount: Int? = null,
    isCbz: Boolean? = null,
    onDismiss: () -> Unit,
    onOpen: (() -> Unit)? = null,
) {
    val gradient = LocalVistraGradient.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VistraColors.SheetSurface,
        contentColor = VistraColors.TextPrimary,
        shape = RoundedCornerShape(topStart = VistraDimens.SheetCornerRadius, topEnd = VistraDimens.SheetCornerRadius),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Detalle",
                style = MaterialTheme.typography.labelMedium,
                color = gradient.primary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    brush = gradient.horizontalBrush,
                ),
            )
            if (isCbz != null || itemCount != null) {
                val info = buildList {
                    if (isCbz != null) add(if (isCbz) "Archivo CBZ" else "Carpeta")
                    if (itemCount != null) add(formatElementCount(itemCount))
                }.joinToString(" · ")
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VistraColors.TextSecondary,
                )
            }
            if (!path.isNullOrBlank()) {
                Text(
                    text = formatDisplayPath(path),
                    style = MaterialTheme.typography.bodySmall,
                    color = VistraColors.TextMuted,
                )
            }
            if (onOpen != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onOpen()
                    },
                    shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gradient.primary,
                        contentColor = VistraColors.TextOnAccent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Abrir")
                }
            }
        }
    }
}

/** Formats raw storage paths into clean user-facing breadcrumbs (e.g. `Download › Vistra`). */
fun formatDisplayPath(rawPath: String): String {
    val prefixes = listOf("/storage/emulated/0/", "/storage/emulated/0", "/sdcard/", "/sdcard")
    val relative = prefixes.firstNotNullOfOrNull { prefix ->
        when {
            rawPath == prefix -> ""
            rawPath.startsWith(prefix) -> rawPath.removePrefix(prefix).trimStart('/')
            else -> null
        }
    } ?: return rawPath
    return if (relative.isEmpty()) "Almacenamiento interno" else relative.replace("/", " › ")
}
