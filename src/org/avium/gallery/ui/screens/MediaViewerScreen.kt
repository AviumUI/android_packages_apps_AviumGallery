package org.avium.gallery.ui.screens

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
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
import org.avium.gallery.ui.components.ExpressiveIconButton
import org.avium.gallery.ui.components.ExpressivePressSurface
import org.avium.gallery.ui.components.formatDuration
import org.avium.gallery.ui.components.rememberGalleryAdaptiveMetrics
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
    onRename: (MediaItem) -> Unit = {},
    onMoveToAlbum: (MediaItem) -> Unit = {},
    onCopyToAlbum: (MediaItem) -> Unit = {},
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
    val viewerScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 120.dp.toPx() } }
    val infoSwipeThresholdPx = remember(density) { with(density) { 80.dp.toPx() } }

    var chromeVisible by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var isVideoScrubbing by remember { mutableStateOf(false) }
    var isVerticalDragging by remember { mutableStateOf(false) }
    var dismissOffsetY by remember { mutableFloatStateOf(0f) }
    var dismissAnimJob by remember { mutableStateOf<Job?>(null) }

    fun handleVerticalDragStart() {
        dismissAnimJob?.cancel()
        isVerticalDragging = true
    }

    fun handleVerticalDragDelta(dy: Float) {
        dismissAnimJob?.cancel()
        val next = dismissOffsetY + dy
        dismissOffsetY = next.coerceIn(-infoSwipeThresholdPx * 1.4f, 1200f)
    }

    fun handleVerticalDragEnd() {
        isVerticalDragging = false
        val currentOffset = dismissOffsetY
        if (currentOffset >= dismissThresholdPx) {
            onBack()
            return
        }
        if (currentOffset <= -infoSwipeThresholdPx) {
            showInfoSheet = true
        }
        dismissAnimJob?.cancel()
        dismissAnimJob = viewerScope.launch {
            val start = dismissOffsetY
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) { value, _ ->
                dismissOffsetY = value
            }
            dismissOffsetY = 0f
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
        isVideoScrubbing = false
    }

    // Configure dark status/nav icons for viewer; restore orientation and bars when leaving viewer
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    val isDarkTheme = isSystemInDarkTheme()
    DisposableEffect(activity, view, isDarkTheme) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val w = activity?.window
            if (w != null) {
                val controller = WindowCompat.getInsetsController(w, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
            }
        }
    }

    // Show/hide system bars smoothly without resetting icon appearance
    LaunchedEffect(chromeVisible, activity, view) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    val positiveDrag = dismissOffsetY.coerceAtLeast(0f)
    val bgAlpha = if (session.isSecureMode) {
        1f
    } else {
        (1f - (positiveDrag / 700f)).coerceIn(0.18f, 1f)
    }
    val dragScale = (1f - (positiveDrag / 2200f)).coerceIn(0.84f, 1f)
    val effectiveChromeVisible = chromeVisible && positiveDrag < 12f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = bgAlpha)),
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 16.dp,
            userScrollEnabled = !isVideoScrubbing && !isVerticalDragging,
            key = { idx ->
                val it = items.getOrNull(idx)
                if (it != null) "${it.id}_${it.contentUri}" else "page_$idx"
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = if (dismissOffsetY > 0f) dismissOffsetY else dismissOffsetY * 0.35f
                    scaleX = dragScale
                    scaleY = dragScale
                },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isCurrent = page == pagerState.currentPage
            if (item.isVideo) {
                VideoViewerPage(
                    item = item,
                    isCurrentPage = isCurrent,
                    chromeVisible = effectiveChromeVisible,
                    thumbnailCache = thumbnailCache,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                    onAutoHideChrome = { chromeVisible = false },
                    onScrubbingChange = { scrubbing -> isVideoScrubbing = scrubbing },
                    onVerticalDragStart = ::handleVerticalDragStart,
                    onVerticalDragDelta = ::handleVerticalDragDelta,
                    onVerticalDragEnd = ::handleVerticalDragEnd,
                )
            } else {
                ZoomablePhotoPage(
                    item = item,
                    isCurrentPage = isCurrent,
                    thumbnailCache = thumbnailCache,
                    onToggleChrome = { chromeVisible = !chromeVisible },
                    onVerticalDragStart = ::handleVerticalDragStart,
                    onVerticalDragDelta = ::handleVerticalDragDelta,
                    onVerticalDragEnd = ::handleVerticalDragEnd,
                )
            }
        }

        // Top floating MD3E overlay bar
        AnimatedVisibility(
            visible = effectiveChromeVisible,
            enter = fadeIn(tween(190)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f),
                initialOffsetY = { -it / 2 },
            ),
            exit = fadeOut(tween(150)) + slideOutVertically(
                animationSpec = tween(160),
                targetOffsetY = { -it / 2 },
            ),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ViewerTopBar(
                item = currentItem,
                showSetWallpaper = !currentItem.isVideo && !session.isTrashViewer && !session.isSecureMode,
                showOverflowActions = !session.isTrashViewer && !session.isSecureMode && !currentItem.isExternalOnly,
                isTrashViewer = session.isTrashViewer,
                onBack = onBack,
                onInfo = { showInfoSheet = true },
                onSetWallpaper = { onSetWallpaper(currentItem) },
                onRename = { onRename(currentItem) },
                onMoveToAlbum = { onMoveToAlbum(currentItem) },
                onCopyToAlbum = { onCopyToAlbum(currentItem) },
            )
        }

        // Bottom floating MD3E pill action bar (strictly hidden in REVIEW_SECURE lockscreen mode)
        if (!session.isSecureMode) {
            AnimatedVisibility(
                visible = effectiveChromeVisible,
                enter = fadeIn(tween(190)) + slideInVertically(
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
                    initialOffsetY = { it / 2 },
                ) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f),
                ),
                exit = fadeOut(tween(140)) + slideOutVertically(
                    animationSpec = tween(150),
                    targetOffsetY = { it / 2 },
                ) + scaleOut(targetScale = 0.94f, animationSpec = tween(140)),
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
    }

    if (showInfoSheet) {
        ExifInfoSheet(
            item = currentItem,
            repository = repository,
            onDismiss = { showInfoSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ViewerTopBar(
    item: MediaItem,
    showSetWallpaper: Boolean,
    showOverflowActions: Boolean,
    isTrashViewer: Boolean,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    onSetWallpaper: () -> Unit,
    onRename: () -> Unit,
    onMoveToAlbum: () -> Unit,
    onCopyToAlbum: () -> Unit,
) {
    val hasValidDate = item.dateTakenMillis > 0L
    val dateLabel = remember(item.dateTakenMillis, item.displayName) {
        if (hasValidDate) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.dateTakenMillis))
        } else {
            item.displayName
        }
    }
    val timeLabel = remember(item.dateTakenMillis) {
        if (hasValidDate) {
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(item.dateTakenMillis))
        } else {
            ""
        }
    }
    val trashDays = if (isTrashViewer) item.remainingTrashDays else null
    val subtitle = if (trashDays != null) {
        val daysText = stringResource(R.string.trash_days_remaining, trashDays)
        if (timeLabel.isNotEmpty()) "$timeLabel • $daysText" else daysText
    } else {
        timeLabel
    }

    val metrics = rememberGalleryAdaptiveMetrics()
    val safeTopInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val buttonSize = if (metrics.isNarrowPhone) 40.dp else 44.dp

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
            .pointerInput(Unit) { detectTapGestures {} }
            .windowInsetsPadding(safeTopInsets)
            .padding(
                horizontal = if (metrics.isNarrowPhone) 10.dp else 14.dp,
                vertical = if (metrics.isShortScreen) 6.dp else 10.dp,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = onBack,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.44f),
                    contentColor = Color.White,
                ),
                modifier = Modifier.size(buttonSize),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }

            Spacer(modifier = Modifier.width(if (metrics.isNarrowPhone) 8.dp else 12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (showSetWallpaper) {
                FilledIconButton(
                    onClick = onSetWallpaper,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.44f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = stringResource(R.string.action_set_wallpaper),
                    )
                }
                Spacer(modifier = Modifier.width(if (metrics.isNarrowPhone) 6.dp else 8.dp))
            }

            FilledIconButton(
                onClick = onInfo,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.44f),
                    contentColor = Color.White,
                ),
                modifier = Modifier.size(buttonSize),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.action_info),
                )
            }

            if (showOverflowActions) {
                Spacer(modifier = Modifier.width(if (metrics.isNarrowPhone) 6.dp else 8.dp))
                var showMoreMenu by remember(item.id) { mutableStateOf(false) }
                Box {
                    FilledIconButton(
                        onClick = { showMoreMenu = true },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.44f),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_rename)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DriveFileRenameOutline,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_move_to_album)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DriveFileMove,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onMoveToAlbum()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_copy_to_album)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onCopyToAlbum()
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val haptic = LocalHapticFeedback.current
    val heartScale by animateFloatAsState(
        targetValue = if (item.isFavorite) 1.16f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "favScale",
    )
    val favTint by animateColorAsState(
        targetValue = if (item.isFavorite) Color(0xFFFF6B8B) else Color.White,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 440f),
        label = "favTint",
    )
    val favBg by animateColorAsState(
        targetValue = if (item.isFavorite) Color(0xFFFF6B8B).copy(alpha = 0.18f) else Color.Transparent,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 440f),
        label = "favBg",
    )

    val metrics = rememberGalleryAdaptiveMetrics()
    val safeBottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    val actionSize = if (metrics.isNarrowPhone) 42.dp else 46.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeBottomInsets)
            .padding(
                horizontal = if (metrics.isNarrowPhone) 12.dp else 20.dp,
                vertical = if (metrics.isShortScreen) 10.dp else 18.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF1D2226).copy(alpha = 0.90f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .pointerInput(Unit) { detectTapGestures {} },
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (metrics.isNarrowPhone) 10.dp else 14.dp,
                        vertical = 6.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(if (metrics.isNarrowPhone) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrashViewer) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRestore()
                        },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                        modifier = Modifier.size(actionSize),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestoreFromTrash,
                            contentDescription = stringResource(R.string.action_restore),
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDeleteForever()
                        },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.iconButtonColors(contentColor = Color(0xFFFF8A80)),
                        modifier = Modifier.size(actionSize),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = stringResource(R.string.action_delete_forever),
                        )
                    }
                } else {
                    if (item.contentUri.scheme != ContentResolver.SCHEME_FILE) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onShare()
                            },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                            modifier = Modifier.size(actionSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share),
                            )
                        }
                    }
                    if (!item.isVideo) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEdit()
                            },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                            modifier = Modifier.size(actionSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                            )
                        }
                    }
                    if (!item.isExternalOnly) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite()
                            },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = favBg,
                                contentColor = favTint,
                            ),
                            modifier = Modifier.size(actionSize),
                        ) {
                            Icon(
                                imageVector = if (item.isFavorite) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                contentDescription = stringResource(
                                    if (item.isFavorite) R.string.action_unfavorite else R.string.action_favorite,
                                ),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = heartScale
                                    scaleY = heartScale
                                },
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTrash()
                            },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                            modifier = Modifier.size(actionSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_trash),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    isCurrentPage: Boolean,
    thumbnailCache: ThumbnailCache,
    onToggleChrome: () -> Unit,
    onVerticalDragStart: () -> Unit,
    onVerticalDragDelta: (Float) -> Unit,
    onVerticalDragEnd: () -> Unit,
) {
    val isAnimCandidate = remember(item.id, item.mimeType, item.displayName) {
        thumbnailCache.isAnimatedCandidate(item)
    }
    val isLongScreenshot = remember(item.id, item.width, item.height, item.mimeType) {
        thumbnailCache.isVerticalLongImage(item)
    }

    var animatedDrawable by remember(item.id, item.contentUri, item.dateTakenMillis, item.sizeBytes) {
        mutableStateOf<AnimatedImageDrawable?>(null)
    }
    var longTiles by remember(item.id, item.contentUri, item.dateTakenMillis, item.sizeBytes) {
        mutableStateOf<List<Bitmap>?>(null)
    }
    var bitmap by remember(item.id, item.contentUri, item.dateTakenMillis, item.sizeBytes) {
        mutableStateOf<Bitmap?>(
            thumbnailCache.getCachedFullBitmap(item) ?: thumbnailCache.getCachedThumbnail(item),
        )
    }
    var isLoadingFull by remember(item.id, item.contentUri, item.dateTakenMillis, item.sizeBytes) {
        mutableStateOf(thumbnailCache.getCachedFullBitmap(item) == null)
    }

    LaunchedEffect(item.id, item.contentUri, item.dateTakenMillis, item.sizeBytes) {
        if (isAnimCandidate) {
            val anim = thumbnailCache.loadAnimatedDrawable(item)
            if (anim != null) {
                animatedDrawable = anim
                isLoadingFull = false
                return@LaunchedEffect
            }
        }
        if (isLongScreenshot) {
            val tiles = thumbnailCache.loadLongImageTiles(item)
            if (!tiles.isNullOrEmpty()) {
                longTiles = tiles
                isLoadingFull = false
                return@LaunchedEffect
            }
        }
        val full = thumbnailCache.loadFullBitmap(item)
        if (full != null) {
            bitmap = full
        }
        isLoadingFull = false
    }

    // Start/stop animated GIF/WebP cleanly with current page visibility
    DisposableEffect(animatedDrawable, isCurrentPage) {
        val drawable = animatedDrawable
        if (drawable != null) {
            if (isCurrentPage) {
                drawable.start()
            } else {
                drawable.stop()
            }
        }
        onDispose {
            drawable?.stop()
        }
    }

    // Recycle dedicated region tiles when leaving this photo
    DisposableEffect(item.id, item.contentUri, item.dateTakenMillis, item.sizeBytes) {
        onDispose {
            longTiles?.forEach { tile ->
                if (!tile.isRecycled) tile.recycle()
            }
            longTiles = null
        }
    }

    // Render crisp BitmapRegionDecoder tiled vertical viewer for long screenshots
    val activeTiles = longTiles
    if (!activeTiles.isNullOrEmpty()) {
        LongScreenshotViewer(
            tiles = activeTiles,
            displayName = item.displayName,
            isCurrentPage = isCurrentPage,
            onToggleChrome = onToggleChrome,
            onVerticalDragStart = onVerticalDragStart,
            onVerticalDragDelta = onVerticalDragDelta,
            onVerticalDragEnd = onVerticalDragEnd,
        )
        return
    }

    val coroutineScope = rememberCoroutineScope()
    var scale by remember(item.id, item.contentUri) { mutableFloatStateOf(1f) }
    var offset by remember(item.id, item.contentUri) { mutableStateOf(Offset.Zero) }
    var animJob by remember(item.id, item.contentUri) { mutableStateOf<Job?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val latestOnVerticalDragStart by rememberUpdatedState(onVerticalDragStart)
    val latestOnVerticalDragDelta by rememberUpdatedState(onVerticalDragDelta)
    val latestOnVerticalDragEnd by rememberUpdatedState(onVerticalDragEnd)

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
                            val fitted = computeFittedMediaSize(
                                container = containerSize,
                                bitmap = bitmap,
                                fallbackW = animatedDrawable?.intrinsicWidth ?: item.width,
                                fallbackH = animatedDrawable?.intrinsicHeight ?: item.height,
                            )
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
                    var wasMultiTouch = false
                    var verticalDragLocked = false
                    var horizontalDragLocked = false
                    val touchSlop = viewConfiguration.touchSlop
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val currentScale = scale

                        if (pressedCount >= 2) {
                            if (verticalDragLocked) {
                                verticalDragLocked = false
                                latestOnVerticalDragEnd()
                            }
                            wasMultiTouch = true
                            pastTouchSlop = true
                            val newScale = (currentScale * zoomChange).coerceIn(1f, 5f)
                            val fitted = computeFittedMediaSize(
                                container = containerSize,
                                bitmap = bitmap,
                                fallbackW = animatedDrawable?.intrinsicWidth ?: item.width,
                                fallbackH = animatedDrawable?.intrinsicHeight ?: item.height,
                            )
                            val maxX = ((fitted.width * newScale - containerSize.width) / 2f).coerceAtLeast(0f)
                            val maxY = ((fitted.height * newScale - containerSize.height) / 2f).coerceAtLeast(0f)

                            val centroid = event.calculateCentroid(useCurrent = true)
                            val rawOffset = if (
                                centroid != Offset.Unspecified &&
                                currentScale > 0f &&
                                containerSize.width > 0 &&
                                containerSize.height > 0
                            ) {
                                val c = Offset(
                                    x = centroid.x - containerSize.width / 2f,
                                    y = centroid.y - containerSize.height / 2f,
                                )
                                val zoomFactor = newScale / currentScale
                                Offset(
                                    x = (offset.x - c.x) * zoomFactor + c.x + panChange.x,
                                    y = (offset.y - c.y) * zoomFactor + c.y + panChange.y,
                                )
                            } else {
                                offset + panChange
                            }

                            scale = newScale
                            offset = if (newScale <= 1.01f) {
                                Offset.Zero
                            } else {
                                Offset(
                                    x = rawOffset.x.coerceIn(-maxX, maxX),
                                    y = rawOffset.y.coerceIn(-maxY, maxY),
                                )
                            }
                            event.changes.forEach { it.consume() }
                        } else if (wasMultiTouch) {
                            event.changes.forEach { it.consume() }
                        } else if (pressedCount == 1 && currentScale > 1.01f) {
                            if (!pastTouchSlop) {
                                panAccum += panChange
                                if (panAccum.getDistance() > touchSlop) {
                                    pastTouchSlop = true
                                }
                            }
                            if (pastTouchSlop) {
                                val fitted = computeFittedMediaSize(
                                    container = containerSize,
                                    bitmap = bitmap,
                                    fallbackW = animatedDrawable?.intrinsicWidth ?: item.width,
                                    fallbackH = animatedDrawable?.intrinsicHeight ?: item.height,
                                )
                                val maxX = ((fitted.width * currentScale - containerSize.width) / 2f).coerceAtLeast(0f)
                                val maxY = ((fitted.height * currentScale - containerSize.height) / 2f).coerceAtLeast(0f)

                                val atLeftEdge = offset.x >= maxX - 2f && panChange.x > 0f
                                val atRightEdge = offset.x <= -maxX + 2f && panChange.x < 0f
                                if ((atLeftEdge || atRightEdge) && abs(panChange.x) > abs(panChange.y)) {
                                    continue
                                }

                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            }
                        } else if (pressedCount == 1 && currentScale <= 1.01f) {
                            // Unzoomed single-finger vertical swipe: down to dismiss, up for EXIF info
                            if (!verticalDragLocked && !horizontalDragLocked) {
                                panAccum += panChange
                                if (panAccum.getDistance() > touchSlop) {
                                    if (abs(panAccum.y) > abs(panAccum.x) * 1.25f) {
                                        verticalDragLocked = true
                                        latestOnVerticalDragStart()
                                        latestOnVerticalDragDelta(panAccum.y)
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else {
                                        horizontalDragLocked = true
                                    }
                                }
                            } else if (verticalDragLocked) {
                                latestOnVerticalDragDelta(panChange.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (verticalDragLocked) {
                        latestOnVerticalDragEnd()
                    }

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
        val currentAnim = animatedDrawable
        val currentBitmap = bitmap
        if (currentAnim != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageDrawable(currentAnim)
                    }
                },
                update = { iv ->
                    if (iv.drawable !== currentAnim) {
                        iv.setImageDrawable(currentAnim)
                    }
                },
            )
        } else if (currentBitmap != null && !currentBitmap.isRecycled) {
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
            ContainedLoadingIndicator()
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

@Composable
private fun LongScreenshotViewer(
    tiles: List<Bitmap>,
    displayName: String,
    isCurrentPage: Boolean,
    onToggleChrome: () -> Unit,
    onVerticalDragStart: () -> Unit,
    onVerticalDragDelta: (Float) -> Unit,
    onVerticalDragEnd: () -> Unit,
) {
    val listState = rememberLazyListState()
    var zoomScale by remember(tiles) { mutableFloatStateOf(1f) }
    var horizontalPan by remember(tiles) { mutableFloatStateOf(0f) }
    var boxWidth by remember { mutableFloatStateOf(0f) }
    var pullingToDismiss by remember { mutableStateOf(false) }

    val latestStart by rememberUpdatedState(onVerticalDragStart)
    val latestDelta by rememberUpdatedState(onVerticalDragDelta)
    val latestEnd by rememberUpdatedState(onVerticalDragEnd)

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && zoomScale != 1f) {
            zoomScale = 1f
            horizontalPan = 0f
        }
    }

    val pullDismissConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pullingToDismiss && source == NestedScrollSource.UserInput) {
                    latestDelta(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                ) {
                    if (!pullingToDismiss) {
                        pullingToDismiss = true
                        latestStart()
                    }
                    latestDelta(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullingToDismiss) {
                    pullingToDismiss = false
                    latestEnd()
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { boxWidth = it.width.toFloat() }
            .nestedScroll(pullDismissConnection)
            .pointerInput(tiles) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tap ->
                        if (zoomScale > 1.1f) {
                            zoomScale = 1f
                            horizontalPan = 0f
                        } else {
                            zoomScale = 2.0f
                            val maxPan = (boxWidth * (zoomScale - 1f) / 2f).coerceAtLeast(0f)
                            horizontalPan = ((boxWidth / 2f - tap.x) * (zoomScale - 1f)).coerceIn(-maxPan, maxPan)
                        }
                    },
                )
            },
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = horizontalPan
                },
        ) {
            itemsIndexed(
                items = tiles,
                key = { idx, _ -> "long_tile_$idx" },
            ) { _, tile ->
                if (!tile.isRecycled && tile.width > 0 && tile.height > 0) {
                    val imageBitmap = remember(tile) { tile.asImageBitmap() }
                    val ratio = (tile.width.toFloat() / tile.height.toFloat()).coerceAtLeast(0.05f)
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = displayName,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio),
                    )
                }
            }
        }
    }
}

private fun computeFittedMediaSize(
    container: IntSize,
    bitmap: Bitmap?,
    fallbackW: Int = 0,
    fallbackH: Int = 0,
): Size {
    val cw = container.width.toFloat()
    val ch = container.height.toFloat()
    if (cw <= 0f || ch <= 0f) return Size.Zero
    val mediaW = if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0) bitmap.width else fallbackW
    val mediaH = if (bitmap != null && !bitmap.isRecycled && bitmap.height > 0) bitmap.height else fallbackH
    if (mediaW <= 0 || mediaH <= 0) {
        return Size(cw, ch)
    }
    val fitScale = min(cw / mediaW.toFloat(), ch / mediaH.toFloat())
    return Size(mediaW * fitScale, mediaH * fitScale)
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
    runCatching { player.setOnInfoListener(null) }
    runCatching { player.setOnCompletionListener(null) }
    runCatching { player.setOnSeekCompleteListener(null) }
    runCatching { player.setOnErrorListener(null) }
    runCatching { if (player.isPlaying) player.stop() }
    runCatching { player.setSurface(null) }
    runCatching { player.reset() }
    runCatching { player.release() }
}

private fun formatSpeedLabel(speed: Float): String {
    return when {
        abs(speed - 1.5f) < 0.05f -> "1.5x"
        abs(speed - 2.0f) < 0.05f -> "2x"
        else -> "1x"
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VideoViewerPage(
    item: MediaItem,
    isCurrentPage: Boolean,
    chromeVisible: Boolean,
    thumbnailCache: ThumbnailCache,
    onToggleChrome: () -> Unit,
    onAutoHideChrome: () -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    onVerticalDragStart: () -> Unit,
    onVerticalDragDelta: (Float) -> Unit,
    onVerticalDragEnd: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var textureViewRef by remember(item.id, item.contentUri) { mutableStateOf<TextureView?>(null) }
    var availableSurfaceTexture by remember(item.id, item.contentUri) { mutableStateOf<SurfaceTexture?>(null) }
    var surfaceSize by remember(item.id, item.contentUri) { mutableStateOf(IntSize.Zero) }
    var videoSize by remember(item.id, item.contentUri) {
        mutableStateOf(IntSize(item.width, item.height))
    }

    var mediaPlayer by remember(item.id, item.contentUri) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var hasError by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isPlaying by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isCompleted by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isMuted by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var playbackSpeed by remember(item.id, item.contentUri) { mutableFloatStateOf(1.0f) }
    var isLandscapeLocked by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var durationMs by remember(item.id, item.contentUri) {
        mutableIntStateOf(item.durationMillis.toInt().coerceAtLeast(1))
    }
    var positionMs by remember(item.id, item.contentUri) { mutableIntStateOf(0) }
    var resumePositionMs by remember(item.id, item.contentUri) { mutableIntStateOf(0) }
    var isScrubbing by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isSeeking by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var scrubValue by remember(item.id, item.contentUri) { mutableFloatStateOf(0f) }
    var lastLiveSeekAtMs by remember(item.id, item.contentUri) { mutableLongStateOf(0L) }
    var videoContainerWidth by remember { mutableIntStateOf(0) }
    var seekOverlayDirection by remember(item.id, item.contentUri) { mutableIntStateOf(0) }
    var seekOverlaySeconds by remember(item.id, item.contentUri) { mutableIntStateOf(0) }
    var seekOverlayToken by remember(item.id, item.contentUri) { mutableIntStateOf(0) }

    LaunchedEffect(seekOverlayToken) {
        if (seekOverlayDirection != 0) {
            delay(800L)
            seekOverlayDirection = 0
            seekOverlaySeconds = 0
        }
    }

    val latestIsPrepared by rememberUpdatedState(isPrepared)
    val latestIsMuted by rememberUpdatedState(isMuted)
    val latestOnAutoHideChrome by rememberUpdatedState(onAutoHideChrome)
    val latestOnScrubbingChange by rememberUpdatedState(onScrubbingChange)
    val latestOnVerticalDragStart by rememberUpdatedState(onVerticalDragStart)
    val latestOnVerticalDragDelta by rememberUpdatedState(onVerticalDragDelta)
    val latestOnVerticalDragEnd by rememberUpdatedState(onVerticalDragEnd)

    var audioFocusRequest by remember(item.id, item.contentUri) { mutableStateOf<AudioFocusRequest?>(null) }

    fun abandonAudioFocus() {
        val req = audioFocusRequest ?: return
        runCatching { audioManager?.abandonAudioFocusRequest(req) }
        audioFocusRequest = null
    }

    fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        // Never request audio focus when muted so gallery browsing doesn't pause background music
        if (latestIsMuted) return true
        abandonAudioFocus()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
        val mainHandler = Handler(Looper.getMainLooper())
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(
                { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS ||
                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    ) {
                        val player = mediaPlayer
                        if (player != null && latestIsPrepared) {
                            runCatching { if (player.isPlaying) player.pause() }
                        }
                        isPlaying = false
                        if (change == AudioManager.AUDIOFOCUS_LOSS) {
                            abandonAudioFocus()
                        }
                    }
                },
                mainHandler,
            )
            .build()
        val result = runCatching { am.requestAudioFocus(req) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        return if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            audioFocusRequest = req
            true
        } else {
            false
        }
    }

    fun applySpeedIfPlaying(player: MediaPlayer?, speed: Float) {
        if (player == null || !isPrepared) return
        runCatching {
            if (player.isPlaying) {
                player.playbackParams = player.playbackParams.setSpeed(speed)
            }
        }
    }

    // Ensure scrubbing lock and landscape lock reset cleanly when leaving this page
    DisposableEffect(item.id, item.contentUri, isCurrentPage) {
        onDispose {
            latestOnScrubbingChange(false)
            if (isLandscapeLocked) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                isLandscapeLocked = false
            }
        }
    }

    // Auto-hide video play/pause controls & chrome 2.5 seconds after playback starts
    LaunchedEffect(isCurrentPage, isPlaying, chromeVisible, isScrubbing) {
        if (isCurrentPage && isPlaying && chromeVisible && !isScrubbing) {
            delay(2500L)
            if (isCurrentPage && isPlaying && !isScrubbing) {
                latestOnAutoHideChrome()
            }
        }
    }

    var posterBitmap by remember(item.id, item.contentUri) {
        mutableStateOf(thumbnailCache.getCachedThumbnail(item))
    }
    LaunchedEffect(item.id, item.contentUri) {
        if (posterBitmap == null) {
            posterBitmap = thumbnailCache.loadThumbnail(item, 720)
        }
    }

    // Keep TextureView aspect-ratio transform synced on any video-size or layout-size change
    LaunchedEffect(textureViewRef, surfaceSize, videoSize) {
        val tv = textureViewRef ?: return@LaunchedEffect
        updateVideoTransform(tv, surfaceSize.width, surfaceSize.height, videoSize.width, videoSize.height)
    }

    // Keep screen awake while actively playing video
    LaunchedEffect(textureViewRef, isPlaying) {
        textureViewRef?.keepScreenOn = isPlaying
    }

    // Manage MediaPlayer strictly for the active page + available SurfaceTexture (prevents decoder exhaustion & leaks)
    DisposableEffect(isCurrentPage, availableSurfaceTexture, item.id, item.contentUri) {
        val st = availableSurfaceTexture
        if (!isCurrentPage || st == null) {
            isPrepared = false
            hasRenderedFirstFrame = false
            isPlaying = false
            onDispose {}
        } else {
            val surface = Surface(st)
            val player = MediaPlayer()
            var disposed = false
            mediaPlayer = player
            isPrepared = false
            hasRenderedFirstFrame = false
            hasError = false
            isPlaying = false
            isCompleted = false

            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build(),
                )
                player.setDataSource(context, item.contentUri)
                player.setSurface(surface)
                player.setOnVideoSizeChangedListener { _, vw, vh ->
                    if (!disposed && vw > 0 && vh > 0) {
                        videoSize = IntSize(vw, vh)
                    }
                }
                player.setOnInfoListener { _, what, _ ->
                    if (!disposed && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        hasRenderedFirstFrame = true
                    }
                    false
                }
                player.setOnPreparedListener { mp ->
                    if (disposed || mediaPlayer !== mp) return@setOnPreparedListener
                    isPrepared = true
                    hasError = false
                    durationMs = mp.duration.coerceAtLeast(1)
                    if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                        videoSize = IntSize(mp.videoWidth, mp.videoHeight)
                    }
                    val vol = if (latestIsMuted) 0f else 1f
                    mp.setVolume(vol, vol)
                    val targetPos = resumePositionMs.coerceIn(1, durationMs)
                    runCatching { mp.seekTo(targetPos) }
                }
                player.setOnSeekCompleteListener {
                    if (!disposed) {
                        isSeeking = false
                    }
                }
                player.setOnCompletionListener { mp ->
                    if (disposed || mediaPlayer !== mp) return@setOnCompletionListener
                    isPlaying = false
                    isCompleted = true
                    positionMs = 0
                    resumePositionMs = 0
                    abandonAudioFocus()
                }
                player.setOnErrorListener { mp, _, _ ->
                    if (!disposed) {
                        hasError = true
                        isPrepared = false
                        isPlaying = false
                        abandonAudioFocus()
                        if (mediaPlayer === mp) {
                            mediaPlayer = null
                        }
                    }
                    releaseMediaPlayer(mp)
                    true
                }
                player.prepareAsync()
            } catch (_: Exception) {
                hasError = true
                isPrepared = false
                if (mediaPlayer === player) {
                    mediaPlayer = null
                }
                releaseMediaPlayer(player)
            }

            onDispose {
                disposed = true
                if (isPrepared) {
                    resumePositionMs = runCatching { player.currentPosition }.getOrDefault(positionMs)
                }
                abandonAudioFocus()
                releaseMediaPlayer(player)
                if (mediaPlayer === player) {
                    mediaPlayer = null
                }
                isPrepared = false
                hasRenderedFirstFrame = false
                isPlaying = false
                runCatching { surface.release() }
            }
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
                    abandonAudioFocus()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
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
                abandonAudioFocus()
            } else {
                if (!isMuted && !requestAudioFocus()) {
                    return@runCatching
                }
                if (isCompleted) {
                    runCatching { player.seekTo(0) }
                    isCompleted = false
                    positionMs = 0
                }
                val vol = if (isMuted) 0f else 1f
                player.setVolume(vol, vol)
                player.start()
                if (playbackSpeed != 1.0f) {
                    runCatching {
                        player.playbackParams = player.playbackParams.setSpeed(playbackSpeed)
                    }
                }
                isPlaying = true
            }
        }
    }

    fun toggleMute() {
        val next = !isMuted
        if (!next && isPlaying) {
            // Unmuting during playback requires audio focus
            isMuted = false
            val granted = requestAudioFocus()
            if (!granted) {
                isMuted = true
                return
            }
            runCatching { mediaPlayer?.setVolume(1f, 1f) }
        } else {
            isMuted = next
            val vol = if (next) 0f else 1f
            runCatching { mediaPlayer?.setVolume(vol, vol) }
            if (next) {
                abandonAudioFocus()
            }
        }
    }

    fun cyclePlaybackSpeed() {
        val next = when {
            playbackSpeed < 1.25f -> 1.5f
            playbackSpeed < 1.75f -> 2.0f
            else -> 1.0f
        }
        playbackSpeed = next
        applySpeedIfPlaying(mediaPlayer, next)
    }

    fun toggleLandscapeRotation() {
        val act = activity ?: return
        val next = !isLandscapeLocked
        isLandscapeLocked = next
        act.requestedOrientation = if (next) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun performRelativeSeek(deltaMs: Int) {
        val player = mediaPlayer ?: return
        if (!latestIsPrepared || hasError) return
        val currentPos = runCatching { player.currentPosition }.getOrDefault(positionMs)
        val safeDuration = durationMs.coerceAtLeast(1)
        val target = (currentPos + deltaMs).coerceIn(0, safeDuration)
        positionMs = target
        isCompleted = false
        isSeeking = true
        runCatching {
            player.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST)
        }.onFailure {
            runCatching { player.seekTo(target) }
        }
        val dir = if (deltaMs < 0) -1 else 1
        seekOverlaySeconds = if (seekOverlayDirection == dir) {
            (seekOverlaySeconds + 10).coerceAtMost(90)
        } else {
            10
        }
        seekOverlayDirection = dir
        seekOverlayToken += 1
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { videoContainerWidth = it.width }
            .pointerInput(item.id, item.contentUri) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tapOffset ->
                        val w = videoContainerWidth.toFloat()
                        if (w <= 0f || !latestIsPrepared || hasError) return@detectTapGestures
                        when {
                            tapOffset.x < w / 3f -> performRelativeSeek(-10_000)
                            tapOffset.x > w * 2f / 3f -> performRelativeSeek(10_000)
                            else -> togglePlayPause()
                        }
                    },
                )
            }
            .pointerInput(item.id, item.contentUri) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var panAccum = Offset.Zero
                    var verticalLocked = false
                    var horizontalLocked = false
                    val touchSlop = viewConfiguration.touchSlop
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 1 && !isScrubbing) {
                            val pan = event.calculatePan()
                            if (!verticalLocked && !horizontalLocked) {
                                panAccum += pan
                                if (panAccum.getDistance() > touchSlop) {
                                    if (abs(panAccum.y) > abs(panAccum.x) * 1.25f) {
                                        verticalLocked = true
                                        latestOnVerticalDragStart()
                                        latestOnVerticalDragDelta(panAccum.y)
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else {
                                        horizontalLocked = true
                                    }
                                }
                            } else if (verticalLocked) {
                                latestOnVerticalDragDelta(pan.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (verticalLocked) {
                        latestOnVerticalDragEnd()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    textureViewRef = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            surfaceSize = IntSize(width, height)
                            availableSurfaceTexture = surfaceTexture
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            surfaceSize = IntSize(width, height)
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            if (availableSurfaceTexture === surface) {
                                availableSurfaceTexture = null
                            }
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                            if (latestIsPrepared && !hasRenderedFirstFrame) {
                                hasRenderedFirstFrame = true
                            }
                        }
                    }
                    val existing = surfaceTexture
                    if (isAvailable && existing != null) {
                        surfaceSize = IntSize(width, height)
                        availableSurfaceTexture = existing
                    }
                }
            },
            update = { tv ->
                textureViewRef = tv
                val existing = tv.surfaceTexture
                if (tv.isAvailable && existing != null && availableSurfaceTexture !== existing) {
                    surfaceSize = IntSize(tv.width, tv.height)
                    availableSurfaceTexture = existing
                }
            },
        )

        // Poster frame remains visible until the first real video frame is rendered to TextureView
        val poster = posterBitmap
        if (!hasRenderedFirstFrame && !hasError && poster != null && !poster.isRecycled) {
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
                val openWithTitle = stringResource(R.string.action_open_with)
                FilledTonalButton(
                    onClick = {
                        runCatching {
                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(item.contentUri, item.mimeType.ifBlank { "video/*" })
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(viewIntent, openWithTitle))
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = openWithTitle,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        val metrics = rememberGalleryAdaptiveMetrics()
        val safeVideoBottomInsets = WindowInsets.navigationBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

        // Double-tap -10s / +10s translucent seek feedback pill
        androidx.compose.animation.AnimatedVisibility(
            visible = seekOverlayDirection != 0 && seekOverlaySeconds > 0,
            enter = fadeIn(tween(110)) + scaleIn(
                initialScale = 0.82f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.88f, animationSpec = tween(160)),
            modifier = Modifier
                .align(if (seekOverlayDirection < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 28.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.64f),
                contentColor = Color.White,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    if (seekOverlayDirection < 0) {
                        Icon(
                            imageVector = Icons.Rounded.FastRewind,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.video_seek_backward, seekOverlaySeconds),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.video_seek_forward, seekOverlaySeconds),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Center expressive Play/Pause button (auto-hides with chrome when playing)
        AnimatedVisibility(
            visible = !hasError && (chromeVisible || !isPlaying),
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = 0.84f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
            ),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.86f, animationSpec = tween(130)),
        ) {
            FilledIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    togglePlayPause()
                },
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.58f),
                    contentColor = Color.White,
                ),
                modifier = Modifier.size(if (metrics.isShortScreen) 58.dp else 72.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(if (metrics.isShortScreen) 30.dp else 38.dp),
                )
            }
        }

        // Video timeline pill positioned cleanly above the viewer bottom action pill
        AnimatedVisibility(
            visible = chromeVisible && isPrepared && !hasError,
            enter = fadeIn(tween(190)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f),
                initialOffsetY = { it / 2 },
            ),
            exit = fadeOut(tween(140)) + slideOutVertically(
                animationSpec = tween(140),
                targetOffsetY = { it / 2 },
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(safeVideoBottomInsets)
                .padding(horizontal = if (metrics.isNarrowPhone) 12.dp else 20.dp)
                .padding(bottom = if (metrics.isShortScreen) 72.dp else 88.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF1D2226).copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .pointerInput(Unit) { detectTapGestures {} },
            ) {
                val safeDuration = durationMs.coerceAtLeast(1)
                val sliderValue = (if (isScrubbing) scrubValue else positionMs.toFloat())
                    .coerceIn(0f, safeDuration.toFloat())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (metrics.isNarrowPhone) 10.dp else 14.dp,
                            vertical = 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDuration(sliderValue.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.width(if (metrics.isNarrowPhone) 4.dp else 8.dp))
                    Slider(
                        value = sliderValue,
                        onValueChange = { value ->
                            if (!isScrubbing) {
                                isScrubbing = true
                                latestOnScrubbingChange(true)
                            }
                            val clamped = value.coerceIn(0f, safeDuration.toFloat())
                            scrubValue = clamped
                            val now = SystemClock.uptimeMillis()
                            if (now - lastLiveSeekAtMs >= 120L) {
                                lastLiveSeekAtMs = now
                                val target = clamped.toLong()
                                runCatching {
                                    mediaPlayer?.seekTo(target, MediaPlayer.SEEK_PREVIOUS_SYNC)
                                }
                            }
                        },
                        onValueChangeFinished = {
                            val target = scrubValue.toInt().coerceIn(0, safeDuration)
                            positionMs = target
                            isCompleted = false
                            isSeeking = true
                            runCatching {
                                mediaPlayer?.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST)
                            }.onFailure {
                                runCatching { mediaPlayer?.seekTo(target) }
                            }
                            isScrubbing = false
                            latestOnScrubbingChange(false)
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
                    Spacer(modifier = Modifier.width(if (metrics.isNarrowPhone) 4.dp else 8.dp))
                    Text(
                        text = formatDuration(durationMs.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    ExpressivePressSurface(
                        onClick = { cyclePlaybackSpeed() },
                        shape = CircleShape,
                        color = if (playbackSpeed != 1.0f) {
                            Color.White.copy(alpha = 0.22f)
                        } else {
                            Color.Transparent
                        },
                        contentColor = Color.White,
                        pressedScale = 0.88f,
                    ) {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        )
                    }
                    ExpressiveIconButton(
                        onClick = { toggleMute() },
                        contentColor = Color.White,
                        size = 34.dp,
                        pressedScale = 0.86f,
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isMuted) R.string.action_unmute else R.string.action_mute,
                            ),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    ExpressiveIconButton(
                        onClick = { toggleLandscapeRotation() },
                        containerColor = if (isLandscapeLocked) Color.White.copy(alpha = 0.2f) else Color.Transparent,
                        contentColor = Color.White,
                        size = 34.dp,
                        pressedScale = 0.86f,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = stringResource(R.string.action_rotate_screen),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
