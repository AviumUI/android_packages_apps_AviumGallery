package org.avium.gallery.ui.screens

import android.app.Activity
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.avium.gallery.R
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.MediaRepository
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.ViewerSession
import org.avium.gallery.ui.components.ExifInfoSheet
import org.avium.gallery.ui.components.formatDuration
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.min

@Composable
fun MediaViewerScreen(
    session: ViewerSession,
    repository: MediaRepository,
    thumbnailCache: ThumbnailCache,
    onPageChanged: (Int) -> Unit,
    onBack: () -> Unit,
    onShare: (MediaItem) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onTrash: (MediaItem) -> Unit,
    onRestore: (MediaItem) -> Unit,
    onDeleteForever: (MediaItem) -> Unit,
    onSetWallpaper: (MediaItem) -> Unit,
) {
    val items = session.items
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = session.initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size },
    )

    var chromeVisible by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    // Immersive system bar control
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    val isDarkTheme = isSystemInDarkTheme()
    DisposableEffect(chromeVisible, activity, view, isDarkTheme) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (chromeVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        onDispose {
            val w = activity?.window
            if (w != null) {
                val controller = WindowCompat.getInsetsController(w, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
            }
        }
    }

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 16.dp,
            key = { idx ->
                val it = items.getOrNull(idx)
                if (it != null) "${it.id}_${it.contentUri}" else "page_$idx"
            },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isCurrent = page == pagerState.currentPage
            if (item.isVideo) {
                VideoViewerPage(
                    item = item,
                    isCurrentPage = isCurrent,
                    chromeVisible = chromeVisible,
                    thumbnailCache = thumbnailCache,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                )
            } else {
                ZoomablePhotoPage(
                    item = item,
                    isCurrentPage = isCurrent,
                    thumbnailCache = thumbnailCache,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                )
            }
        }

        // Top floating MD3E overlay bar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ViewerTopBar(
                item = currentItem,
                onBack = onBack,
                onInfo = { showInfoSheet = true },
                onSetWallpaper = { onSetWallpaper(currentItem) },
            )
        }

        // Bottom floating MD3E pill action bar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ViewerBottomActionPill(
                item = currentItem,
                isTrashViewer = session.isTrashViewer,
                onShare = { onShare(currentItem) },
                onEdit = { onEdit(currentItem) },
                onToggleFavorite = { onToggleFavorite(currentItem) },
                onTrash = { onTrash(currentItem) },
                onRestore = { onRestore(currentItem) },
                onDeleteForever = { onDeleteForever(currentItem) },
            )
        }
    }

    if (showInfoSheet) {
        ExifInfoSheet(
            item = currentItem,
            repository = repository,
            onDismiss = { showInfoSheet = false },
        )
    }
}

@Composable
private fun ViewerTopBar(
    item: MediaItem,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    onSetWallpaper: () -> Unit,
) {
    val dateLabel = remember(item.dateTakenMillis) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.dateTakenMillis))
    }
    val timeLabel = remember(item.dateTakenMillis) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(item.dateTakenMillis))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Transparent,
                    ),
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = Color.White,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }

            if (!item.isVideo) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f),
                ) {
                    IconButton(onClick = onSetWallpaper) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = stringResource(R.string.action_set_wallpaper),
                            tint = Color.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
            ) {
                IconButton(onClick = onInfo) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.action_info),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerBottomActionPill(
    item: MediaItem,
    isTrashViewer: Boolean,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    val heartScale by animateFloatAsState(
        targetValue = if (item.isFavorite) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "favScale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF1D2226).copy(alpha = 0.90f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrashViewer) {
                    IconButton(onClick = onRestore) {
                        Icon(
                            imageVector = Icons.Rounded.RestoreFromTrash,
                            contentDescription = stringResource(R.string.action_restore),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = onDeleteForever) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = stringResource(R.string.action_delete_forever),
                            tint = Color(0xFFFF8A80),
                        )
                    }
                } else {
                    if (item.contentUri.scheme != ContentResolver.SCHEME_FILE) {
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share),
                                tint = Color.White,
                            )
                        }
                    }
                    if (!item.isVideo) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = Color.White,
                            )
                        }
                    }
                    if (!item.isExternalOnly) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (item.isFavorite) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                contentDescription = stringResource(
                                    if (item.isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                                ),
                                tint = if (item.isFavorite) Color(0xFFFF6B8B) else Color.White,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = heartScale
                                    scaleY = heartScale
                                },
                            )
                        }
                        IconButton(onClick = onTrash) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_trash),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    isCurrentPage: Boolean,
    thumbnailCache: ThumbnailCache,
    onToggleChrome: () -> Unit,
) {
    var bitmap by remember(item.id, item.contentUri) {
        mutableStateOf<Bitmap?>(
            thumbnailCache.getCachedFullBitmap(item) ?: thumbnailCache.getCachedThumbnail(item),
        )
    }
    var isLoadingFull by remember(item.id, item.contentUri) {
        mutableStateOf(thumbnailCache.getCachedFullBitmap(item) == null)
    }

    LaunchedEffect(item.id, item.contentUri) {
        val full = thumbnailCache.loadFullBitmap(item)
        if (full != null) {
            bitmap = full
        }
        isLoadingFull = false
    }

    val coroutineScope = rememberCoroutineScope()
    var scale by remember(item.id, item.contentUri) { mutableFloatStateOf(1f) }
    var offset by remember(item.id, item.contentUri) { mutableStateOf(Offset.Zero) }
    var animJob by remember(item.id, item.contentUri) { mutableStateOf<Job?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && (scale != 1f || offset != Offset.Zero)) {
            animJob?.cancel()
            scale = 1f
            offset = Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.id, item.contentUri) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tapOffset ->
                        animJob?.cancel()
                        val startScale = scale
                        val startOffset = offset
                        val targetScale: Float
                        val targetOffset: Offset
                        if (startScale > 1.2f) {
                            targetScale = 1f
                            targetOffset = Offset.Zero
                        } else {
                            targetScale = 2.5f
                            val fitted = computeFittedImageSize(containerSize, bitmap)
                            val centerX = containerSize.width / 2f
                            val centerY = containerSize.height / 2f
                            val maxX = ((fitted.width * targetScale - containerSize.width) / 2f).coerceAtLeast(0f)
                            val maxY = ((fitted.height * targetScale - containerSize.height) / 2f).coerceAtLeast(0f)
                            targetOffset = Offset(
                                x = ((centerX - tapOffset.x) * (targetScale - 1f)).coerceIn(-maxX, maxX),
                                y = ((centerY - tapOffset.y) * (targetScale - 1f)).coerceIn(-maxY, maxY),
                            )
                        }
                        animJob = coroutineScope.launch {
                            animate(
                                initialValue = 0f,
                                targetValue = 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            ) { fraction, _ ->
                                scale = startScale + (targetScale - startScale) * fraction
                                offset = Offset(
                                    x = startOffset.x + (targetOffset.x - startOffset.x) * fraction,
                                    y = startOffset.y + (targetOffset.y - startOffset.y) * fraction,
                                )
                            }
                            scale = targetScale
                            offset = targetOffset
                        }
                    },
                )
            }
            .pointerInput(item.id, item.contentUri) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    animJob?.cancel()
                    var panAccum = Offset.Zero
                    var pastTouchSlop = false
                    val touchSlop = viewConfiguration.touchSlop
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val currentScale = scale

                        if (pressedCount >= 2 || currentScale > 1.01f) {
                            if (!pastTouchSlop) {
                                panAccum += panChange
                                if (pressedCount >= 2 ||
                                    panAccum.getDistance() > touchSlop ||
                                    abs(zoomChange - 1f) > 0.02f
                                ) {
                                    pastTouchSlop = true
                                }
                            }
                            if (pastTouchSlop) {
                                val newScale = (currentScale * zoomChange).coerceIn(1f, 5f)
                                val fitted = computeFittedImageSize(containerSize, bitmap)
                                val maxX = ((fitted.width * newScale - containerSize.width) / 2f).coerceAtLeast(0f)
                                val maxY = ((fitted.height * newScale - containerSize.height) / 2f).coerceAtLeast(0f)

                                if (pressedCount == 1 && newScale > 1.01f) {
                                    val atLeftEdge = offset.x >= maxX - 2f && panChange.x > 0f
                                    val atRightEdge = offset.x <= -maxX + 2f && panChange.x < 0f
                                    if ((atLeftEdge || atRightEdge) && abs(panChange.x) > abs(panChange.y)) {
                                        // Allow HorizontalPager to take over cleanly at horizontal zoom bounds
                                        continue
                                    }
                                }

                                scale = newScale
                                offset = if (newScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                    )
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (scale < 1.02f && (scale != 1f || offset != Offset.Zero)) {
                        val startScale = scale
                        val startOffset = offset
                        animJob?.cancel()
                        animJob = coroutineScope.launch {
                            animate(
                                initialValue = 0f,
                                targetValue = 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            ) { fraction, _ ->
                                scale = startScale + (1f - startScale) * fraction
                                offset = Offset(
                                    x = startOffset.x * (1f - fraction),
                                    y = startOffset.y * (1f - fraction),
                                )
                            }
                            scale = 1f
                            offset = Offset.Zero
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            val imageBitmap = remember(currentBitmap) { currentBitmap.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        } else if (isLoadingFull) {
            CircularProgressIndicator(color = Color.White)
        } else {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp),
            )
        }
    }
}

private fun computeFittedImageSize(container: IntSize, bitmap: Bitmap?): Size {
    val cw = container.width.toFloat()
    val ch = container.height.toFloat()
    if (cw <= 0f || ch <= 0f) return Size.Zero
    if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
        return Size(cw, ch)
    }
    val fitScale = min(cw / bitmap.width.toFloat(), ch / bitmap.height.toFloat())
    return Size(bitmap.width * fitScale, bitmap.height * fitScale)
}

private fun updateVideoTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val vw = viewWidth.toFloat()
    val vh = viewHeight.toFloat()
    val fitScale = min(vw / videoWidth.toFloat(), vh / videoHeight.toFloat())
    val scaledW = videoWidth.toFloat() * fitScale
    val scaledH = videoHeight.toFloat() * fitScale
    val matrix = Matrix().apply {
        setScale(scaledW / vw, scaledH / vh, vw / 2f, vh / 2f)
    }
    textureView.setTransform(matrix)
}

private fun releaseMediaPlayer(player: MediaPlayer?) {
    if (player == null) return
    runCatching { player.setOnPreparedListener(null) }
    runCatching { player.setOnVideoSizeChangedListener(null) }
    runCatching { player.setOnCompletionListener(null) }
    runCatching { player.setOnSeekCompleteListener(null) }
    runCatching { player.setOnErrorListener(null) }
    runCatching { if (player.isPlaying) player.stop() }
    runCatching { player.reset() }
    runCatching { player.release() }
}

@Composable
private fun VideoViewerPage(
    item: MediaItem,
    isCurrentPage: Boolean,
    chromeVisible: Boolean,
    thumbnailCache: ThumbnailCache,
    onToggleChrome: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var mediaPlayer by remember(item.id, item.contentUri) { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember(item.id, item.contentUri) { mutableStateOf<Surface?>(null) }
    var isPrepared by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var hasError by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isPlaying by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isMuted by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var durationMs by remember(item.id, item.contentUri) {
        mutableIntStateOf(item.durationMillis.toInt().coerceAtLeast(0))
    }
    var positionMs by remember(item.id, item.contentUri) { mutableIntStateOf(0) }
    var isScrubbing by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isSeeking by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var scrubValue by remember(item.id, item.contentUri) { mutableFloatStateOf(0f) }

    var posterBitmap by remember(item.id, item.contentUri) {
        mutableStateOf(thumbnailCache.getCachedThumbnail(item))
    }
    LaunchedEffect(item.id, item.contentUri) {
        if (posterBitmap == null) {
            posterBitmap = thumbnailCache.loadThumbnail(item, 720)
        }
    }

    // Pause automatically when swiped off page
    LaunchedEffect(isCurrentPage) {
        val player = mediaPlayer
        if (!isCurrentPage && player != null && isPrepared) {
            runCatching {
                if (player.isPlaying) {
                    player.pause()
                }
            }
            isPlaying = false
        }
    }

    // Pause on Activity ON_PAUSE
    DisposableEffect(lifecycleOwner, mediaPlayer, isPrepared) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                val player = mediaPlayer
                if (player != null && isPrepared) {
                    runCatching {
                        if (player.isPlaying) {
                            player.pause()
                        }
                    }
                    isPlaying = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Release MediaPlayer & Surface on page disposal
    DisposableEffect(item.id, item.contentUri) {
        onDispose {
            releaseMediaPlayer(mediaPlayer)
            mediaPlayer = null
            runCatching { activeSurface?.release() }
            activeSurface = null
        }
    }

    // Fallback timeout if seekComplete does not fire
    LaunchedEffect(isSeeking) {
        if (isSeeking) {
            delay(400L)
            isSeeking = false
        }
    }

    // Poll current playback position
    LaunchedEffect(isPlaying, isPrepared) {
        while (isPlaying && isPrepared) {
            val player = mediaPlayer
            if (player != null && !isScrubbing && !isSeeking) {
                val pos = runCatching { player.currentPosition }.getOrDefault(positionMs)
                positionMs = pos.coerceIn(0, durationMs.coerceAtLeast(1))
            }
            delay(150L)
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (!isPrepared || hasError) return
        runCatching {
            if (player.isPlaying) {
                player.pause()
                isPlaying = false
            } else {
                player.start()
                isPlaying = true
            }
        }
    }

    fun toggleMute() {
        val next = !isMuted
        isMuted = next
        val vol = if (next) 0f else 1f
        runCatching { mediaPlayer?.setVolume(vol, vol) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id, item.contentUri) {
                detectTapGestures(onTap = { onToggleChrome() })
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    var viewW = 0
                    var viewH = 0
                    var videoW = item.width
                    var videoH = item.height
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            viewW = width
                            viewH = height
                            if (videoW > 0 && videoH > 0) {
                                updateVideoTransform(this@apply, viewW, viewH, videoW, videoH)
                            }
                            val surface = Surface(surfaceTexture)
                            activeSurface = surface
                            val player = MediaPlayer()
                            mediaPlayer = player
                            try {
                                player.setDataSource(context, item.contentUri)
                                player.setSurface(surface)
                                player.setOnVideoSizeChangedListener { _, vw, vh ->
                                    if (vw > 0 && vh > 0) {
                                        videoW = vw
                                        videoH = vh
                                        post {
                                            updateVideoTransform(this@apply, viewW, viewH, videoW, videoH)
                                        }
                                    }
                                }
                                player.setOnPreparedListener { mp ->
                                    if (mediaPlayer !== mp) return@setOnPreparedListener
                                    isPrepared = true
                                    hasError = false
                                    durationMs = mp.duration.coerceAtLeast(1)
                                    if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                        videoW = mp.videoWidth
                                        videoH = mp.videoHeight
                                        post {
                                            updateVideoTransform(this@apply, viewW, viewH, videoW, videoH)
                                        }
                                    }
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    runCatching { mp.seekTo(1) }
                                }
                                player.setOnSeekCompleteListener {
                                    isSeeking = false
                                }
                                player.setOnCompletionListener { mp ->
                                    if (mediaPlayer !== mp) return@setOnCompletionListener
                                    isPlaying = false
                                    positionMs = 0
                                    runCatching { mp.seekTo(0) }
                                }
                                player.setOnErrorListener { mp, _, _ ->
                                    hasError = true
                                    isPrepared = false
                                    isPlaying = false
                                    releaseMediaPlayer(mp)
                                    if (mediaPlayer === mp) {
                                        mediaPlayer = null
                                    }
                                    true
                                }
                                player.prepareAsync()
                            } catch (_: Exception) {
                                hasError = true
                                isPrepared = false
                                releaseMediaPlayer(player)
                                if (mediaPlayer === player) {
                                    mediaPlayer = null
                                }
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            viewW = width
                            viewH = height
                            updateVideoTransform(this@apply, viewW, viewH, videoW, videoH)
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            releaseMediaPlayer(mediaPlayer)
                            mediaPlayer = null
                            isPrepared = false
                            isPlaying = false
                            runCatching { activeSurface?.release() }
                            activeSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                        }
                    }
                }
            },
        )

        // Poster frame before video prepares
        val poster = posterBitmap
        if (!isPrepared && !hasError && poster != null && !poster.isRecycled) {
            val posterImage = remember(poster) { poster.asImageBitmap() }
            Image(
                bitmap = posterImage,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = stringResource(R.string.msg_load_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }

        // Center expressive Play/Pause button
        AnimatedVisibility(
            visible = !hasError && (chromeVisible || !isPlaying),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                onClick = { togglePlayPause() },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.action_pause else R.string.action_play,
                        ),
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
        }

        // Video timeline pill positioned cleanly above the viewer bottom action pill
        AnimatedVisibility(
            visible = chromeVisible && isPrepared && !hasError,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 86.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF1D2226).copy(alpha = 0.86f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val safeDuration = durationMs.coerceAtLeast(1)
                val sliderValue = (if (isScrubbing) scrubValue else positionMs.toFloat())
                    .coerceIn(0f, safeDuration.toFloat())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDuration(sliderValue.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Slider(
                        value = sliderValue,
                        onValueChange = { value ->
                            isScrubbing = true
                            scrubValue = value.coerceIn(0f, safeDuration.toFloat())
                        },
                        onValueChangeFinished = {
                            val target = scrubValue.toInt().coerceIn(0, safeDuration)
                            positionMs = target
                            isSeeking = true
                            runCatching {
                                mediaPlayer?.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST)
                            }.onFailure {
                                runCatching { mediaPlayer?.seekTo(target) }
                            }
                            isScrubbing = false
                        },
                        valueRange = 0f..safeDuration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDuration(durationMs.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    IconButton(
                        onClick = { toggleMute() },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isMuted) R.string.action_unmute else R.string.action_mute,
                            ),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
