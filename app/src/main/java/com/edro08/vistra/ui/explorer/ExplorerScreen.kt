package com.edro08.vistra.ui.explorer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.edro08.vistra.R
import com.edro08.vistra.domain.model.CollectionType
import com.edro08.vistra.domain.model.ExplorationMode
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.SortOrder
import com.edro08.vistra.ui.components.AlbumCard
import com.edro08.vistra.ui.components.CollectionDetailSheet
import com.edro08.vistra.ui.components.DensePhotoGrid
import com.edro08.vistra.ui.components.SortOrderSheet
import com.edro08.vistra.ui.components.VideoDurationBadge
import com.edro08.vistra.ui.components.VistraCircleIconButton
import com.edro08.vistra.ui.components.VistraTopBar
import com.edro08.vistra.ui.components.rememberVideoDurationMs
import com.edro08.vistra.ui.components.toThumbnailModel
import com.edro08.vistra.ui.theme.LocalVistraGradient
import com.edro08.vistra.ui.theme.VistraColors
import com.edro08.vistra.ui.theme.VistraDimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerScreen(
    viewModel: ExplorerViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSubCollection: (MediaCollection) -> Unit,
    onOpenViewer: (folderOrCbzPath: String, startIndex: Int, isCbz: Boolean, sortOrder: SortOrder) -> Unit,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSortSheet by remember { mutableStateOf(false) }
    var showCurrentDetail by remember { mutableStateOf(false) }
    var detailCollection by remember { mutableStateOf<MediaCollection?>(null) }

    Scaffold(
        containerColor = VistraColors.CanvasBlack,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            VistraTopBar(
                title = state.title,
                onBack = onBack,
                onTitleClick = { showCurrentDetail = true },
                actions = {
                    if (!state.isCbz) {
                        val nextMode = if (state.explorationMode == ExplorationMode.STRUCTURED) {
                            ExplorationMode.FLATTENED_COVERS
                        } else {
                            ExplorationMode.STRUCTURED
                        }
                        VistraCircleIconButton(
                            icon = if (state.explorationMode == ExplorationMode.STRUCTURED) {
                                Icons.Rounded.GridView
                            } else {
                                Icons.Rounded.Folder
                            },
                            contentDescription = if (state.explorationMode == ExplorationMode.STRUCTURED) {
                                "Ver por portadas"
                            } else {
                                "Ver por carpetas"
                            },
                            onClick = { viewModel.setExplorationMode(nextMode) },
                        )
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

            if (state.isScanning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = LocalVistraGradient.current.primary,
                    trackColor = VistraColors.SurfaceMuted,
                )
            }

            PullToRefreshBox(
                isRefreshing = state.isScanning,
                onRefresh = viewModel::refreshCurrentRoot,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    state.isCbz -> {
                        DensePhotoGrid(
                            items = state.cbzPages,
                            resumePageIndex = state.cbzResumePageIndex,
                            gridState = gridState,
                            onItemClick = { index ->
                                onOpenViewer(state.currentPath, index, true, state.sortOrder)
                            },
                        )
                    }

                    state.explorationMode == ExplorationMode.FLATTENED_COVERS -> {
                        FlattenedCoversGrid(
                            rootPath = state.rootPath,
                            collections = state.flattenedCollections,
                            gridState = gridState,
                            onCollectionLongClick = { detailCollection = it },
                            onOpenCollection = { collection ->
                                if (collection.path == state.rootPath) {
                                    // Root loose images card ("En esta carpeta")
                                    onOpenViewer(state.rootPath, 0, false, state.sortOrder)
                                } else {
                                    onOpenSubCollection(collection)
                                }
                            },
                        )
                    }

                    else -> {
                        StructuredContent(
                            collections = state.childCollections,
                            looseMedia = state.looseMedia,
                            gridState = gridState,
                            onOpenSubCollection = onOpenSubCollection,
                            onCollectionLongClick = { detailCollection = it },
                            onOpenMedia = { index ->
                                onOpenViewer(state.currentPath, index, false, state.sortOrder)
                            },
                        )
                    }
                }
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

    if (showCurrentDetail) {
        CollectionDetailSheet(
            title = state.title,
            path = state.currentPath,
            itemCount = if (state.isCbz) state.cbzPages.size else state.childCollections.size + state.looseMedia.size,
            isCbz = state.isCbz,
            onDismiss = { showCurrentDetail = false },
        )
    }

    detailCollection?.let { target ->
        CollectionDetailSheet(
            title = target.name,
            path = target.path,
            itemCount = target.itemCount,
            isCbz = target.type == CollectionType.CBZ,
            onDismiss = { detailCollection = null },
            onOpen = { onOpenSubCollection(target) },
        )
    }
}

@Composable
private fun FlattenedCoversGrid(
    rootPath: String,
    collections: List<MediaCollection>,
    gridState: LazyGridState,
    onOpenCollection: (MediaCollection) -> Unit,
    onCollectionLongClick: (MediaCollection) -> Unit = {},
) {
    if (collections.isEmpty()) {
        EmptyFolderPlaceholder()
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = VistraDimens.ScreenHorizontalPadding,
            end = VistraDimens.ScreenHorizontalPadding,
            top = 4.dp,
            bottom = 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(VistraDimens.AlbumGridHorizontalGap),
        verticalArrangement = Arrangement.spacedBy(VistraDimens.AlbumGridVerticalGap),
    ) {
        items(
            items = collections,
            key = { it.path },
        ) { collection ->
            val label = if (collection.path == rootPath && collection.type == CollectionType.FOLDER) {
                "En esta carpeta"
            } else {
                collection.name
            }
            AlbumCard(
                collection = collection,
                displayName = label,
                onClick = { onOpenCollection(collection) },
                onLongClick = { onCollectionLongClick(collection) },
            )
        }
    }
}

@Composable
private fun StructuredContent(
    collections: List<MediaCollection>,
    looseMedia: List<MediaItem>,
    gridState: LazyGridState,
    onOpenSubCollection: (MediaCollection) -> Unit,
    onCollectionLongClick: (MediaCollection) -> Unit,
    onOpenMedia: (Int) -> Unit,
) {
    if (collections.isEmpty() && looseMedia.isEmpty()) {
        EmptyFolderPlaceholder()
        return
    }

    if (collections.isEmpty()) {
        // Pure dense 3-column edge-to-edge loose media grid
        DensePhotoGrid(
            items = looseMedia,
            gridState = gridState,
            onItemClick = onOpenMedia,
        )
        return
    }

    // Combined view: child folders/CBZs (matching Portadas 3-col metrics) + loose images (dense edge-to-edge)
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(VistraDimens.DenseGridGap),
        verticalArrangement = Arrangement.spacedBy(VistraDimens.DenseGridGap),
    ) {
        itemsIndexed(
            items = collections,
            key = { _, it -> "col::${it.path}" },
            contentType = { _, _ -> "collection" },
        ) { index, collection ->
            val (startPad, endPad) = when (index % 3) {
                0 -> VistraDimens.ScreenHorizontalPadding to 0.dp
                1 -> 8.dp to 8.dp
                else -> 0.dp to VistraDimens.ScreenHorizontalPadding
            }
            Box(
                modifier = Modifier.padding(
                    start = startPad,
                    end = endPad,
                    bottom = VistraDimens.AlbumGridVerticalGap - VistraDimens.DenseGridGap,
                ),
            ) {
                AlbumCard(
                    collection = collection,
                    onClick = { onOpenSubCollection(collection) },
                    onLongClick = { onCollectionLongClick(collection) },
                )
            }
        }

        if (looseMedia.isNotEmpty()) {
            item(
                span = { GridItemSpan(3) },
                contentType = "spacer",
            ) {
                Spacer(modifier = Modifier.height(10.dp))
            }
            itemsIndexed(
                items = looseMedia,
                key = { index, item ->
                    when (item) {
                        is MediaItem.ImageFile -> "img::${item.path}"
                        is MediaItem.VideoFile -> "vid::${item.path}"
                        is MediaItem.CbzPage -> "cbz::${item.cbzPath}#${item.entryName}#$index"
                    }
                },
                contentType = { _, item -> if (item is MediaItem.VideoFile) "video" else "image" },
            ) { index, item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(VistraColors.SurfaceDark)
                        .clickable { onOpenMedia(index) },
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

@Composable
private fun EmptyFolderPlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Esta carpeta no contiene elementos compatibles",
            style = MaterialTheme.typography.bodyLarge,
            color = VistraColors.TextMuted,
        )
    }
}
