package com.edro08.vistra.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.edro08.vistra.R
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.RecentItem
import com.edro08.vistra.domain.model.ScanProgress
import kotlinx.coroutines.flow.StateFlow
import com.edro08.vistra.ui.components.AlbumCard
import com.edro08.vistra.ui.components.CollectionDetailSheet
import com.edro08.vistra.ui.components.FloatingSearchFab
import com.edro08.vistra.ui.components.SearchPill
import com.edro08.vistra.ui.components.SortOrderSheet
import com.edro08.vistra.ui.components.VideoDurationBadge
import com.edro08.vistra.ui.components.VistraCircleIconButton
import com.edro08.vistra.ui.components.VistraTopBar
import com.edro08.vistra.ui.components.formatElementCount
import com.edro08.vistra.ui.components.rememberVideoDurationMs
import com.edro08.vistra.ui.components.toImageModel
import com.edro08.vistra.ui.components.toThumbnailModel
import com.edro08.vistra.ui.theme.LocalVistraGradient
import com.edro08.vistra.ui.theme.VistraColors
import com.edro08.vistra.ui.theme.VistraDimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onRequestAllFilesPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFolder: (MediaCollection) -> Unit,
    onOpenCbz: (MediaCollection) -> Unit,
    onOpenRootImage: (MediaCollection, Int) -> Unit = { _, _ -> },
    onOpenRecent: (RecentItem) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    var showSortSheet by remember { mutableStateOf(false) }
    var detailCollection by remember { mutableStateOf<MediaCollection?>(null) }

    Scaffold(
        containerColor = VistraColors.CanvasBlack,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.isSearchActive) {
                    SearchPill(
                        query = state.searchQuery,
                        onQueryChange = viewModel::updateSearchQuery,
                        onClose = viewModel::closeSearch,
                    )
                } else {
                    VistraTopBar(
                        title = stringResource(R.string.library_title),
                        actions = {
                            if (state.hasStoragePermission && state.rootFolders.isNotEmpty()) {
                                VistraCircleIconButton(
                                    icon = Icons.Rounded.SwapVert,
                                    contentDescription = "Ordenar",
                                    onClick = { showSortSheet = true },
                                )
                            }
                            VistraCircleIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = "Ajustes",
                                onClick = onOpenSettings,
                            )
                        },
                    )
                }

                if (isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = LocalVistraGradient.current.primary,
                        trackColor = VistraColors.SurfaceMuted,
                    )
                }

                when {
                    !state.hasStoragePermission -> {
                        PermissionRationaleState(
                            onGrantClick = onRequestAllFilesPermission,
                        )
                    }

                    state.rootFolders.isEmpty() -> {
                        EmptyRootsState(
                            onAddFolderClick = onOpenSettings,
                        )
                    }

                    state.sections.isEmpty() && state.searchQuery.isNotBlank() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Sin resultados para \"${state.searchQuery}\"",
                                style = MaterialTheme.typography.bodyLarge,
                                color = VistraColors.TextMuted,
                            )
                        }
                    }

                    state.sections.isEmpty() && isScanning -> {
                        InitialScanProgressView(scanProgressFlow = viewModel.scanProgress)
                    }

                    else -> {
                        PullToRefreshBox(
                            isRefreshing = isScanning,
                            onRefresh = { viewModel.refreshAll(forceFullScan = true) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 6.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(22.dp),
                            ) {
                                if (state.recentItems.isNotEmpty() && state.searchQuery.isBlank()) {
                                    item(key = "recientes_section") {
                                        RecientesSection(
                                            items = state.recentItems,
                                            onOpenRecent = onOpenRecent,
                                            onDismissItem = viewModel::removeRecentItem,
                                            onClearAll = viewModel::clearRecentItems,
                                        )
                                    }
                                }
                                items(
                                    items = state.sections,
                                    key = { it.rootCollection.path },
                                ) { section ->
                                    LibraryCarouselSection(
                                        section = section,
                                        onSeeAll = { onOpenFolder(section.rootCollection) },
                                        onTogglePin = {
                                            viewModel.togglePinRoot(section.rootCollection.path, section.isPinned)
                                        },
                                        onOpenCollection = { col ->
                                            if (col.type == CollectionType.CBZ) {
                                                onOpenCbz(col)
                                            } else {
                                                onOpenFolder(col)
                                            }
                                        },
                                        onCollectionLongClick = { detailCollection = it },
                                        onOpenRootImage = { index ->
                                            onOpenRootImage(section.rootCollection, index)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.hasStoragePermission && state.rootFolders.isNotEmpty() && !state.isSearchActive) {
                FloatingSearchFab(
                    onClick = viewModel::openSearch,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 20.dp),
                )
            }
        }
    }

    if (showSortSheet) {
        SortOrderSheet(
            currentSort = state.sortOrder,
            onSelectSort = viewModel::setSortOrder,
            onDismiss = { showSortSheet = false },
        )
    }

    detailCollection?.let { target ->
        CollectionDetailSheet(
            title = target.name,
            path = target.path,
            itemCount = target.itemCount,
            isCbz = target.type == CollectionType.CBZ,
            onDismiss = { detailCollection = null },
            onOpen = {
                if (target.type == CollectionType.CBZ) {
                    onOpenCbz(target)
                } else {
                    onOpenFolder(target)
                }
            },
        )
    }
}

@Composable
private fun PermissionRationaleState(
    onGrantClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.LockOpen,
            contentDescription = null,
            tint = VistraColors.AccentPrimary,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.permission_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.permission_rationale),
            style = MaterialTheme.typography.bodyLarge,
            color = VistraColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onGrantClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VistraColors.AccentPrimary,
                contentColor = VistraColors.TextOnAccent,
            ),
        ) {
            Text(text = stringResource(R.string.permission_cta))
        }
    }
}

@Composable
private fun EmptyRootsState(
    onAddFolderClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            tint = VistraColors.TextMuted,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_library_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_library_body),
            style = MaterialTheme.typography.bodyLarge,
            color = VistraColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onAddFolderClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VistraColors.AccentPrimary,
                contentColor = VistraColors.TextOnAccent,
            ),
        ) {
            Text(text = stringResource(R.string.empty_library_cta))
        }
    }
}

@Composable
private fun LibraryCarouselSection(
    section: LibrarySection,
    onSeeAll: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenCollection: (MediaCollection) -> Unit,
    onCollectionLongClick: (MediaCollection) -> Unit,
    onOpenRootImage: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VistraDimens.ScreenHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val gradient = LocalVistraGradient.current
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onSeeAll),
            ) {
                Text(
                    text = section.rootCollection.name,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 18.sp,
                        brush = if (section.isPinned) gradient.horizontalBrush else null,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatElementCount(section.rootCollection.itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = VistraColors.TextMuted,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(VistraDimens.PixelCornerRadius))
                        .clickable(onClick = onTogglePin),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (section.isPinned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (section.isPinned) "Quitar favorito" else "Fijar favorito",
                        tint = if (section.isPinned) gradient.primary else VistraColors.TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(VistraDimens.PixelCornerRadius))
                        .clickable(onClick = onSeeAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ver más",
                        style = MaterialTheme.typography.labelMedium,
                        color = gradient.primary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = gradient.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (section.childCollections.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VistraDimens.ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(VistraDimens.AlbumGridHorizontalGap),
            ) {
                items(
                    items = section.childCollections,
                    key = { it.path },
                ) { child ->
                    AlbumCard(
                        collection = child,
                        onClick = { onOpenCollection(child) },
                        onLongClick = { onCollectionLongClick(child) },
                        modifier = Modifier.width(128.dp),
                    )
                }
            }
        } else if (section.previewItems.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VistraDimens.ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(VistraDimens.AlbumGridHorizontalGap),
            ) {
                itemsIndexed(
                    items = section.previewItems,
                    key = { index, item ->
                        when (item) {
                            is MediaItem.ImageFile -> item.path
                            is MediaItem.VideoFile -> item.path
                            is MediaItem.CbzPage -> "${item.cbzPath}#${item.entryName}#$index"
                        }
                    },
                ) { index, item ->
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .clip(RoundedCornerShape(VistraDimens.AlbumCornerRadius))
                            .background(VistraColors.SurfaceDark)
                            .clickable { onOpenRootImage(index) },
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
                    }
                }
            }
        }
    }
}

@Composable
private fun RecientesSection(
    items: List<RecentItem>,
    onOpenRecent: (RecentItem) -> Unit,
    onDismissItem: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val gradient = LocalVistraGradient.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VistraDimens.ScreenHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Recientes",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 18.sp,
                    brush = gradient.horizontalBrush,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Limpiar",
                style = MaterialTheme.typography.labelMedium,
                color = VistraColors.TextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(VistraDimens.PixelCornerRadius))
                    .clickable(onClick = onClearAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = VistraDimens.ScreenHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(VistraDimens.AlbumGridHorizontalGap),
        ) {
            items(
                items = items,
                key = { it.collection.path },
            ) { recent ->
                Column(
                    modifier = Modifier
                        .width(128.dp)
                        .clickable { onOpenRecent(recent) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(VistraDimens.AlbumCornerRadius))
                            .background(VistraColors.SurfaceDark),
                    ) {
                        val coverModel = recent.collection.cover?.toImageModel()
                        if (coverModel != null) {
                            AsyncImage(
                                model = coverModel,
                                contentDescription = recent.collection.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (recent.collection.type == CollectionType.CBZ) {
                            androidx.compose.material3.Surface(
                                shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
                                color = gradient.primary.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp),
                            ) {
                                Text(
                                    text = "CBZ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VistraColors.TextOnAccent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                )
                            }
                        }
                        androidx.compose.material3.Surface(
                            onClick = { onDismissItem(recent.collection.path) },
                            shape = RoundedCornerShape(VistraDimens.PixelCornerRadius),
                            color = androidx.compose.ui.graphics.Color(0xCC0D0D0F),
                            border = BorderStroke(1.dp, gradient.subtleBorderBrush),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Quitar de recientes",
                                    tint = VistraColors.TextPrimary,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = recent.collection.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Pág. ${recent.lastPageIndex + 1} / ${recent.totalPages.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VistraColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun InitialScanProgressView(
    scanProgressFlow: StateFlow<ScanProgress>,
) {
    val scanProgress by scanProgressFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            color = VistraColors.AccentPrimary,
            modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        val folderLabel = scanProgress.currentFolderName
        val countLabel = formatElementCount(scanProgress.scannedItems)
        Text(
            text = if (folderLabel.isNotBlank()) {
                "Indexando $folderLabel..."
            } else {
                "Indexando carpetas..."
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (scanProgress.scannedItems > 0) {
                "$countLabel procesados"
            } else {
                "Esto puede tardar unos segundos en bibliotecas grandes."
            },
            style = MaterialTheme.typography.bodySmall,
            color = VistraColors.TextMuted,
            textAlign = TextAlign.Center,
        )
    }
}
