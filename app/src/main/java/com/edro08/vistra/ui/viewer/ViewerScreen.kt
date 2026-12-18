package com.edro08.vistra.ui.viewer

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.edro08.vistra.R
import com.edro08.vistra.domain.model.MediaCollection
import com.edro08.vistra.domain.model.MediaItem
import com.edro08.vistra.domain.model.MediaMetadata
import com.edro08.vistra.domain.model.ViewerMode
import com.edro08.vistra.ui.components.SegmentedModePill
import com.edro08.vistra.ui.components.VistraCircleIconButton
import com.edro08.vistra.ui.components.formatDisplayPath
import com.edro08.vistra.ui.components.formatVideoDuration
import com.edro08.vistra.ui.components.toImageModel
import com.edro08.vistra.ui.components.toThumbnailModel
import com.edro08.vistra.ui.theme.VistraColors
import com.edro08.vistra.ui.theme.VistraDimens
import com.edro08.vistra.ui.viewer.video.CascadeVideoCard
import com.edro08.vistra.ui.viewer.video.VideoControlsDock
import com.edro08.vistra.ui.viewer.video.VideoPlayerController
import com.edro08.vistra.ui.viewer.video.VideoPlayerPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun ViewerScreen(
    viewModel: ViewerViewModel,
    onBack: () -> Unit,
    onOpenSibling: (MediaCollection) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    var showPageJumpSheet by remember { mutableStateOf(false) }

    // Single lifecycle-safe ExoPlayer controller scoped to this ViewerScreen
    val videoController = remember(context) { VideoPlayerController(context) }
    val videoPlaybackState by videoController.state.collectAsStateWithLifecycle()
    DisposableEffect(videoController) {
        onDispose { videoController.release() }
    }

    val activeItem = state.items.getOrNull(state.currentIndex)
    val isActiveVideo = activeItem is MediaItem.VideoFile && state.viewerMode != ViewerMode.CASCADE
    val doublePageSpreads = remember(state.items) { buildDoublePageSpreads(state.items) }
    var isVideoScrubbing by remember { mutableStateOf(false) }
    var videoInteractionTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActiveVideo) {
        if (!isActiveVideo) {
            isVideoScrubbing = false
            videoController.stopAndClear()
        }
    }

    // Auto-hide video controls after 3s while actively playing and not scrubbing
    LaunchedEffect(
        isActiveVideo,
        state.controlsVisible,
        videoPlaybackState.isPlaying,
        isVideoScrubbing,
        videoInteractionTick,
        state.currentIndex,
        state.showDetailsSheet,
        showPageJumpSheet,
    ) {
        if (
            isActiveVideo &&
            state.controlsVisible &&
            videoPlaybackState.isPlaying &&
            !isVideoScrubbing &&
            !videoPlaybackState.hasError &&
            !state.showDetailsSheet &&
            !showPageJumpSheet
        ) {
            delay(3_000L)
            viewModel.setControlsVisible(false)
        }
    }

    // Immersive system bars toggle
    DisposableEffect(state.controlsVisible) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (state.controlsVisible) {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Adjacent page prefetching: bounded to screen size, disk-only (avoids evicting RAM thumbnails),
    // skips idx±1 in PAGER (handled by beyondViewportPageCount), and cancels on rapid flips.
    DisposableEffect(state.currentIndex, state.items, state.viewerMode) {
        val disposables = if (state.items.isEmpty()) {
            emptyList()
        } else {
            val imageLoader = SingletonImageLoader.get(context)
            val metrics = context.resources.displayMetrics
            val targetW = metrics.widthPixels.coerceAtLeast(1)
            val targetH = metrics.heightPixels.coerceAtLeast(1)
            viewModel.adjacentPrefetchIndices(state.currentIndex, state.items.size)
                .filter { idx ->
                    state.viewerMode != ViewerMode.PAGER || abs(idx - state.currentIndex) > 1
                }
                .mapNotNull { idx ->
                    val item = state.items.getOrNull(idx) ?: return@mapNotNull null
                    val dataModel = if (item is MediaItem.VideoFile) {
                        item.toThumbnailModel()
                    } else {
                        item.toImageModel()
                    }
                    val req = ImageRequest.Builder(context)
                        .data(dataModel)
                        .size(targetW, targetH)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .build()
                    imageLoader.enqueue(req)
                }
        }
        onDispose {
            disposables.forEach { it.dispose() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VistraColors.CanvasBlack),
    ) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = VistraColors.AccentPrimary,
                )
            }

            state.items.isEmpty() -> {
                Text(
                    text = "No se encontraron páginas compatibles",
                    style = MaterialTheme.typography.bodyLarge,
                    color = VistraColors.TextMuted,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            state.viewerMode == ViewerMode.PAGER -> {
                PagerContent(
                    items = state.items,
                    currentIndex = state.currentIndex,
                    isRtl = state.isRtlReading,
                    controlsVisible = state.controlsVisible,
                    videoController = videoController,
                    videoLoopDefault = state.videoLoopDefault,
                    videoMuteDefault = state.videoMuteDefault,
                    onPageChanged = viewModel::onPageChanged,
                    onTapCanvas = viewModel::toggleControls,
                    onOpenDetails = viewModel::openDetails,
                )
            }

            state.viewerMode == ViewerMode.DOUBLE_PAGE -> {
                DoublePageContent(
                    items = state.items,
                    spreads = doublePageSpreads,
                    currentIndex = state.currentIndex,
                    isRtl = state.isRtlReading,
                    controlsVisible = state.controlsVisible,
                    videoController = videoController,
                    videoLoopDefault = state.videoLoopDefault,
                    videoMuteDefault = state.videoMuteDefault,
                    onPageChanged = viewModel::onPageChanged,
                    onTapCanvas = viewModel::toggleControls,
                    onOpenDetails = viewModel::openDetails,
                )
            }

            else -> {
                CascadeContent(
                    items = state.items,
                    currentIndex = state.currentIndex,
                    onPageChanged = viewModel::onPageChanged,
                    onTapCanvas = viewModel::toggleControls,
                    onOpenVideoInPager = viewModel::openVideoInPager,
                )
            }
        }

        // Top floating overlay: unified single bar [ <- | Title    current / total ]
        AnimatedVisibility(
            visible = state.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = androidx.compose.ui.graphics.Color(0xE60D0D0F),
                    border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = ViewerIcons.BackArrow,
                                contentDescription = "Volver",
                                tint = VistraColors.TextPrimary,
                            )
                        }
                        ViewerBarDivider()
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = state.items.size > 1) { showPageJumpSheet = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = VistraColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .basicMarquee(),
                            )
                            if (state.items.isNotEmpty()) {
                                val counterText = if (state.viewerMode == ViewerMode.DOUBLE_PAGE) {
                                    val spreadIdx = findSpreadIndexForItem(doublePageSpreads, state.currentIndex)
                                    val spread = doublePageSpreads.getOrNull(spreadIdx)
                                    if (spread != null && spread.firstIndex != spread.lastIndex) {
                                        "${spread.firstIndex + 1}–${spread.lastIndex + 1} / ${state.items.size}"
                                    } else {
                                        "${state.currentIndex + 1} / ${state.items.size}"
                                    }
                                } else {
                                    "${state.currentIndex + 1} / ${state.items.size}"
                                }
                                Text(
                                    text = counterText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VistraColors.TextSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom floating overlay: Variante 3 full-width gradient + thin scrubber + compact Geist dock
        // for active videos, otherwise unified image/CBZ pill [ Prev | Mode · (RTL) · Details · Share | Next ]
        AnimatedVisibility(
            visible = state.controlsVisible && state.items.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            if (isActiveVideo) {
                VideoControlsDock(
                    state = videoPlaybackState,
                    onTogglePlayPause = videoController::togglePlayPause,
                    onToggleMute = videoController::toggleMute,
                    onToggleLoop = videoController::toggleLoop,
                    onSeekTo = videoController::seekTo,
                    onOpenDetails = viewModel::openDetails,
                    onShare = viewModel::shareCurrentImage,
                    onScrubbingChanged = { isVideoScrubbing = it },
                    onInteraction = { videoInteractionTick++ },
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val hasSiblings = state.previousSibling != null || state.nextSibling != null
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = androidx.compose.ui.graphics.Color(0xE60D0D0F),
                        border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (hasSiblings) {
                                IconButton(
                                    onClick = { state.previousSibling?.let(onOpenSibling) },
                                    enabled = state.previousSibling != null,
                                ) {
                                    Icon(
                                        imageVector = ViewerIcons.PrevChevron,
                                        contentDescription = state.previousSibling?.let { "Anterior: ${it.name}" }
                                            ?: "Sin carpeta anterior",
                                        tint = VistraColors.TextPrimary.copy(
                                            alpha = if (state.previousSibling != null) 1f else 0.28f,
                                        ),
                                    )
                                }
                                ViewerBarDivider()
                            }

                            val nextMode = when (state.viewerMode) {
                                ViewerMode.PAGER -> ViewerMode.CASCADE
                                ViewerMode.CASCADE -> ViewerMode.DOUBLE_PAGE
                                ViewerMode.DOUBLE_PAGE -> ViewerMode.PAGER
                            }
                            IconButton(onClick = { viewModel.setViewerMode(nextMode) }) {
                                Icon(
                                    imageVector = when (state.viewerMode) {
                                        ViewerMode.PAGER -> ViewerIcons.ModePager
                                        ViewerMode.CASCADE -> ViewerIcons.ModeCascade
                                        ViewerMode.DOUBLE_PAGE -> ViewerIcons.ModeDoublePage
                                    },
                                    contentDescription = when (state.viewerMode) {
                                        ViewerMode.PAGER -> "Paginado (toca para cascada)"
                                        ViewerMode.CASCADE -> "Cascada (toca para doble página)"
                                        ViewerMode.DOUBLE_PAGE -> "Doble página (toca para paginado)"
                                    },
                                    tint = VistraColors.TextPrimary,
                                )
                            }
                            if (state.viewerMode != ViewerMode.CASCADE && state.items.size > 1) {
                                IconButton(onClick = viewModel::toggleRtlReading) {
                                    Icon(
                                        imageVector = ViewerIcons.RtlSwap,
                                        contentDescription = if (state.isRtlReading) {
                                            "Lectura derecha a izquierda (Manga)"
                                        } else {
                                            "Lectura izquierda a derecha"
                                        },
                                        tint = if (state.isRtlReading) {
                                            VistraColors.AccentPrimary
                                        } else {
                                            VistraColors.TextPrimary
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = viewModel::openDetails) {
                                Icon(
                                    imageVector = ViewerIcons.InfoBox,
                                    contentDescription = "Detalles",
                                    tint = VistraColors.TextPrimary,
                                )
                            }
                            IconButton(onClick = viewModel::shareCurrentImage) {
                                Icon(
                                    imageVector = ViewerIcons.ShareNodes,
                                    contentDescription = "Compartir",
                                    tint = VistraColors.TextPrimary,
                                )
                            }

                            if (hasSiblings) {
                                ViewerBarDivider()
                                IconButton(
                                    onClick = { state.nextSibling?.let(onOpenSibling) },
                                    enabled = state.nextSibling != null,
                                ) {
                                    Icon(
                                        imageVector = ViewerIcons.NextChevron,
                                        contentDescription = state.nextSibling?.let { "Siguiente: ${it.name}" }
                                            ?: "Sin carpeta siguiente",
                                        tint = VistraColors.TextPrimary.copy(
                                            alpha = if (state.nextSibling != null) 1f else 0.28f,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showDetailsSheet) {
        DetailsBottomSheet(
            metadata = state.detailsMetadata,
            onDismiss = viewModel::closeDetails,
        )
    }

    if (showPageJumpSheet && state.items.size > 1) {
        PageJumpBottomSheet(
            currentIndex = state.currentIndex,
            totalCount = state.items.size,
            onJump = { index ->
                viewModel.onPageChanged(index)
                showPageJumpSheet = false
            },
            onDismiss = { showPageJumpSheet = false },
        )
    }
}

@Composable
private fun PagerContent(
    items: List<MediaItem>,
    currentIndex: Int,
    isRtl: Boolean,
    controlsVisible: Boolean,
    videoController: VideoPlayerController,
    videoLoopDefault: Boolean,
    videoMuteDefault: Boolean,
    onPageChanged: (Int) -> Unit,
    onTapCanvas: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
        pageCount = { items.size },
    )

    LaunchedEffect(currentIndex) {
        val target = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(target)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page -> onPageChanged(page) }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
        reverseLayout = isRtl,
    ) { page ->
        val item = items.getOrNull(page) ?: return@HorizontalPager
        if (item is MediaItem.VideoFile) {
            VideoPlayerPage(
                video = item,
                isActivePage = (page == pagerState.currentPage),
                controller = videoController,
                controlsVisible = controlsVisible,
                initialLoop = videoLoopDefault,
                initialMute = videoMuteDefault,
                onToggleControls = onTapCanvas,
                onOpenDetails = onOpenDetails,
            )
        } else {
            ZoomableImagePage(
                item = item,
                onTap = onTapCanvas,
            )
        }
    }
}

@Composable
private fun DoublePageContent(
    items: List<MediaItem>,
    spreads: List<DoublePageSpread>,
    currentIndex: Int,
    isRtl: Boolean,
    controlsVisible: Boolean,
    videoController: VideoPlayerController,
    videoLoopDefault: Boolean,
    videoMuteDefault: Boolean,
    onPageChanged: (Int) -> Unit,
    onTapCanvas: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val initialSpread = findSpreadIndexForItem(spreads, currentIndex)
        .coerceIn(0, (spreads.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = initialSpread,
        pageCount = { spreads.size },
    )

    LaunchedEffect(currentIndex, spreads) {
        val targetSpread = findSpreadIndexForItem(spreads, currentIndex)
            .coerceIn(0, (spreads.size - 1).coerceAtLeast(0))
        if (pagerState.currentPage != targetSpread && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(targetSpread)
        }
    }

    LaunchedEffect(pagerState, spreads) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { spreadIdx ->
                val spread = spreads.getOrNull(spreadIdx)
                if (spread != null) {
                    onPageChanged(spread.firstIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
                }
            }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
        reverseLayout = isRtl,
    ) { spreadIdx ->
        val spread = spreads.getOrNull(spreadIdx) ?: return@HorizontalPager
        when (spread) {
            is DoublePageSpread.SoloVideo -> {
                VideoPlayerPage(
                    video = spread.video,
                    isActivePage = (spreadIdx == pagerState.currentPage),
                    controller = videoController,
                    controlsVisible = controlsVisible,
                    initialLoop = videoLoopDefault,
                    initialMute = videoMuteDefault,
                    onToggleControls = onTapCanvas,
                    onOpenDetails = onOpenDetails,
                )
            }
            is DoublePageSpread.ImagePair -> {
                ZoomableSpreadPage(
                    first = spread.first,
                    second = spread.second,
                    isRtl = isRtl,
                    onTap = onTapCanvas,
                )
            }
        }
    }
}

@Composable
private fun ZoomableSpreadPage(
    first: MediaItem,
    second: MediaItem?,
    isRtl: Boolean,
    onTap: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scaleAnim = remember(first, second) { Animatable(1f) }
    val offsetAnim = remember(first, second) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(first, second) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (scaleAnim.value > 1.05f) {
                                launch { scaleAnim.animateTo(1f, tween(220)) }
                                launch { offsetAnim.animateTo(Offset.Zero, tween(220)) }
                            } else {
                                val targetScale = 2.5f
                                val targetOffset = computeDoubleTapOffset(tapOffset, targetScale, containerSize)
                                launch { scaleAnim.animateTo(targetScale, tween(220)) }
                                launch { offsetAnim.animateTo(targetOffset, tween(220)) }
                            }
                        }
                    },
                )
            }
            .pointerInput(first, second) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val currentScale = scaleAnim.value
                        if (pointerCount >= 2 || currentScale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val oldOffset = offsetAnim.value
                            val (newScale, newOffset) = computePinchTransform(
                                scale = currentScale,
                                offset = oldOffset,
                                zoom = zoom,
                                pan = pan,
                                centroid = centroid,
                                container = containerSize,
                                maxScale = 5f,
                            )
                            val atHorizontalEdge = pointerCount == 1 &&
                                abs(newOffset.x - oldOffset.x) < 0.5f &&
                                abs(pan.x) > abs(pan.y) * 1.2f
                            if (pointerCount >= 2 || (!atHorizontalEdge && (abs(zoom - 1f) > 0.004f || pan != Offset.Zero))) {
                                scope.launch {
                                    scaleAnim.snapTo(newScale)
                                    offsetAnim.snapTo(newOffset)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val leftItem = if (isRtl && second != null) second else first
        val rightItem = if (isRtl && second != null) first else second
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        ) {
            AsyncImage(
                model = leftItem.toImageModel(),
                contentDescription = leftItem.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            if (rightItem != null) {
                AsyncImage(
                    model = rightItem.toImageModel(),
                    contentDescription = rightItem.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

private fun clampZoomOffset(
    raw: Offset,
    scale: Float,
    container: IntSize,
): Offset {
    if (scale <= 1f || container.width == 0 || container.height == 0) return Offset.Zero
    val maxX = (container.width * (scale - 1f)) / 2f
    val maxY = (container.height * (scale - 1f)) / 2f
    return Offset(
        x = raw.x.coerceIn(-maxX, maxX),
        y = raw.y.coerceIn(-maxY, maxY),
    )
}

private fun computeDoubleTapOffset(
    tapOffset: Offset,
    targetScale: Float,
    container: IntSize,
): Offset {
    if (container.width == 0 || container.height == 0) return Offset.Zero
    val center = Offset(container.width / 2f, container.height / 2f)
    val raw = (center - tapOffset) * (targetScale - 1f)
    return clampZoomOffset(raw, targetScale, container)
}

private fun computePinchTransform(
    scale: Float,
    offset: Offset,
    zoom: Float,
    pan: Offset,
    centroid: Offset,
    container: IntSize,
    minScale: Float = 1f,
    maxScale: Float = 5f,
): Pair<Float, Offset> {
    val newScale = (scale * zoom).coerceIn(minScale, maxScale)
    if (newScale <= 1f) return newScale to Offset.Zero
    val center = Offset(container.width / 2f, container.height / 2f)
    val focalShift = if (centroid != Offset.Unspecified) {
        (centroid - center - offset) * (1f - newScale / scale)
    } else {
        Offset.Zero
    }
    val newOffset = clampZoomOffset(offset + pan + focalShift, newScale, container)
    return newScale to newOffset
}

@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    onTap: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scaleAnim = remember(item) { Animatable(1f) }
    val offsetAnim = remember(item) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (scaleAnim.value > 1.05f || scaleAnim.value < 0.98f) {
                                launch { scaleAnim.animateTo(1f, tween(220)) }
                                launch { offsetAnim.animateTo(Offset.Zero, tween(220)) }
                            } else {
                                val targetScale = 2.5f
                                val targetOffset = computeDoubleTapOffset(tapOffset, targetScale, containerSize)
                                launch { scaleAnim.animateTo(targetScale, tween(220)) }
                                launch { offsetAnim.animateTo(targetOffset, tween(220)) }
                            }
                        }
                    },
                )
            }
            .pointerInput(item) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val currentScale = scaleAnim.value
                        if (pointerCount >= 2 || currentScale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val oldOffset = offsetAnim.value
                            val (newScale, newOffset) = computePinchTransform(
                                scale = currentScale,
                                offset = oldOffset,
                                zoom = zoom,
                                pan = pan,
                                centroid = centroid,
                                container = containerSize,
                                maxScale = 5f,
                            )
                            val atHorizontalEdge = pointerCount == 1 &&
                                abs(newOffset.x - oldOffset.x) < 0.5f &&
                                abs(pan.x) > abs(pan.y) * 1.2f
                            if (pointerCount >= 2 || (!atHorizontalEdge && (abs(zoom - 1f) > 0.004f || pan != Offset.Zero))) {
                                scope.launch {
                                    scaleAnim.snapTo(newScale)
                                    offsetAnim.snapTo(newOffset)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = item.toImageModel(),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y
                },
        )
    }
}

@Composable
private fun CascadeContent(
    items: List<MediaItem>,
    currentIndex: Int,
    onPageChanged: (Int) -> Unit,
    onTapCanvas: () -> Unit,
    onOpenVideoInPager: (Int) -> Unit,
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
    )
    val scope = rememberCoroutineScope()
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var zoomAnimJob by remember { mutableStateOf<Job?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(currentIndex) {
        val target = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (listState.firstVisibleItemIndex != target && !listState.isScrollInProgress) {
            listState.scrollToItem(target)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx -> onPageChanged(idx) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTapCanvas() },
                    onDoubleTap = { tapOffset ->
                        zoomAnimJob?.cancel()
                        zoomAnimJob = scope.launch {
                            val startScale = scale
                            val startOffsetX = offsetX
                            val (targetScale, targetOffsetX) = if (startScale > 1.05f || startScale < 0.98f) {
                                1f to 0f
                            } else {
                                val nextScale = 2.2f
                                val nextOffset = computeDoubleTapOffset(tapOffset, nextScale, containerSize)
                                nextScale to nextOffset.x
                            }
                            launch {
                                animate(startScale, targetScale, animationSpec = tween(220)) { v, _ ->
                                    scale = v
                                }
                            }
                            launch {
                                animate(startOffsetX, targetOffsetX, animationSpec = tween(220)) { v, _ ->
                                    offsetX = v
                                }
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val currentScale = scale
                        if (pointerCount >= 2 || (currentScale > 1.01f && abs(event.calculatePan().x) > abs(event.calculatePan().y))) {
                            val zoom = if (pointerCount >= 2) event.calculateZoom() else 1f
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val (newScale, newOffset) = computePinchTransform(
                                scale = currentScale,
                                offset = Offset(offsetX, 0f),
                                zoom = zoom,
                                pan = Offset(pan.x, 0f),
                                centroid = centroid,
                                container = containerSize,
                                minScale = 0.5f,
                                maxScale = 4f,
                            )
                            if (pointerCount >= 2 || abs(pan.x) > 1f) {
                                zoomAnimJob?.cancel()
                                scale = newScale
                                offsetX = newOffset.x
                                if (pointerCount >= 2) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                },
            verticalArrangement = Arrangement.spacedBy(4.dp),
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
                if (item is MediaItem.VideoFile) {
                    CascadeVideoCard(
                        video = item,
                        onOpenInPager = { onOpenVideoInPager(index) },
                    )
                } else {
                    var loaded by remember(item) { mutableStateOf(false) }
                    AsyncImage(
                        model = item.toImageModel(),
                        contentDescription = item.name,
                        contentScale = ContentScale.FillWidth,
                        onState = { painterState ->
                            loaded = painterState is AsyncImagePainter.State.Success
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!loaded) {
                                    Modifier
                                        .aspectRatio(0.7f)
                                        .background(VistraColors.SurfaceDark)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsBottomSheet(
    metadata: MediaMetadata?,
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
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Detalles",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (metadata == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = VistraColors.AccentPrimary)
                }
            } else {
                DetailRow("Nombre", metadata.name)
                DetailRow("Formato", metadata.format)
                if (metadata.widthPx != null && metadata.heightPx != null) {
                    DetailRow("Resolución", "${metadata.widthPx} × ${metadata.heightPx} px")
                }
                if (metadata.durationMs != null) {
                    DetailRow("Duración", formatVideoDuration(metadata.durationMs))
                }
                DetailRow("Tamaño", formatBytes(metadata.sizeBytes))
                if (metadata.pageCount != null && metadata.currentPage != null) {
                    DetailRow("Página", "${metadata.currentPage} de ${metadata.pageCount}")
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = VistraColors.BorderSubtle,
                )
                Text(
                    text = "Ruta real",
                    style = MaterialTheme.typography.bodySmall,
                    color = VistraColors.TextMuted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatDisplayPath(metadata.path),
                    style = MaterialTheme.typography.bodySmall,
                    color = VistraColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = VistraColors.TextMuted,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = VistraColors.TextPrimary,
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.2f MB", mb)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageJumpBottomSheet(
    currentIndex: Int,
    totalCount: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sliderValue by remember(currentIndex) { mutableFloatStateOf((currentIndex + 1).toFloat()) }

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
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ir a página",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "${sliderValue.toInt()} / $totalCount",
                    style = MaterialTheme.typography.bodyLarge,
                    color = VistraColors.AccentPrimary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                valueRange = 1f..totalCount.toFloat(),
                steps = (totalCount - 2).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = VistraColors.AccentPrimary,
                    activeTrackColor = VistraColors.AccentPrimary,
                    inactiveTrackColor = VistraColors.SurfaceMuted,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onJump((sliderValue.toInt() - 1).coerceIn(0, totalCount - 1)) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VistraColors.AccentPrimary,
                    contentColor = VistraColors.TextOnAccent,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Ir a la página ${sliderValue.toInt()}")
            }
        }
    }
}

@Composable
private fun ViewerBarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(20.dp)
            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f)),
    )
}
