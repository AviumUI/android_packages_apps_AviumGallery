package org.avium.gallery.ui.screens

import android.text.format.DateFormat as AndroidDateFormat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.avium.gallery.R
import org.avium.gallery.data.MediaDateGroup
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.components.ExpressivePressSurface
import org.avium.gallery.ui.components.MediaGridTile
import org.avium.gallery.ui.components.rememberGalleryAdaptiveMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class ScrubberSection(
    val startGridIndex: Int,
    val endGridIndexExclusive: Int,
    val monthLabel: String,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupedPhotosGrid(
    groups: List<MediaDateGroup>,
    allItems: List<MediaItem>,
    thumbnailCache: ThumbnailCache,
    columns: Int,
    selectedIds: Set<Long>,
    isSelectionMode: Boolean,
    isLoading: Boolean,
    isPartialPermission: Boolean,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    onRequestMoreAccess: () -> Unit,
    onItemClick: (MediaItem, Int) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    onChangeColumns: ((Int) -> Unit)? = null,
    enableFastScrubber: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    emptyEmblemShape: Shape? = null,
) {
    if (isLoading && allItems.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ContainedLoadingIndicator()
        }
        return
    }

    if (allItems.isEmpty()) {
        Column(modifier = modifier.fillMaxSize()) {
            if (isPartialPermission) {
                PartialAccessBanner(
                    onManage = onRequestMoreAccess,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            EmptyStateView(
                icon = emptyIcon,
                title = emptyTitle,
                subtitle = emptySubtitle,
                emblemShape = emptyEmblemShape,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    val metrics = rememberGalleryAdaptiveMetrics()
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val indexLookup = remember(allItems) {
        allItems.withIndex().associate { (idx, item) -> item.contentUri to idx }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutoutPadding = WindowInsets.displayCutout
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()

    val effectiveColumns = columns.coerceIn(2, 5)
    val latestColumns by rememberUpdatedState(effectiveColumns)
    val latestOnChangeColumns by rememberUpdatedState(onChangeColumns)

    // Brief floating column-count pill when user pinches or toggles layout
    var previousColumns by remember { mutableIntStateOf(effectiveColumns) }
    var showColumnPill by remember { mutableStateOf(false) }
    var columnPillToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(effectiveColumns) {
        if (effectiveColumns != previousColumns) {
            previousColumns = effectiveColumns
            showColumnPill = true
            columnPillToken += 1
        }
    }
    LaunchedEffect(columnPillToken) {
        if (showColumnPill) {
            delay(1150L)
            showColumnPill = false
        }
    }

    val pinchModifier = if (onChangeColumns != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var cumulativeZoom = 1f
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                        val zoom = event.calculateZoom()
                        if (!zoom.isNaN() && zoom > 0f && zoom != 1f) {
                            cumulativeZoom *= zoom
                            if (cumulativeZoom >= 1.24f) {
                                val next = (latestColumns - 1).coerceIn(2, 5)
                                if (next != latestColumns) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnChangeColumns?.invoke(next)
                                }
                                cumulativeZoom = 1f
                            } else if (cumulativeZoom <= 0.80f) {
                                val next = (latestColumns + 1).coerceIn(2, 5)
                                if (next != latestColumns) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnChangeColumns?.invoke(next)
                                }
                                cumulativeZoom = 1f
                            }
                        }
                        event.changes.forEach { it.consume() }
                    } else {
                        cumulativeZoom = 1f
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    } else {
        Modifier
    }

    val scrubberData = remember(groups, isPartialPermission, enableFastScrubber) {
        if (!enableFastScrubber) {
            0 to emptyList<ScrubberSection>()
        } else {
            val locale = Locale.getDefault()
            val monthPattern = if (locale.language.equals("zh", ignoreCase = true)) {
                "yyyy年M月"
            } else {
                AndroidDateFormat.getBestDateTimePattern(locale, "yyyyMMM")
            }
            val fmt = SimpleDateFormat(monthPattern, locale)
            var cursor = if (isPartialPermission) 1 else 0
            val sections = ArrayList<ScrubberSection>(groups.size)
            for (group in groups) {
                val start = cursor
                val end = cursor + 1 + group.items.size
                val ts = group.items.firstOrNull()?.dateTakenMillis ?: 0L
                val label = if (ts > 0L) fmt.format(Date(ts)) else group.title
                sections.add(ScrubberSection(start, end, label))
                cursor = end
            }
            cursor to sections
        }
    }

    val pullToRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { onRefresh?.invoke() },
        state = pullToRefreshState,
        enabled = onRefresh != null,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        modifier = modifier.fillMaxSize(),
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(pinchModifier),
    ) {
        val spacing = when (effectiveColumns) {
            2 -> 6.dp
            3 -> 5.dp
            4 -> 3.dp
            else -> 2.dp
        }
        val corner = when (effectiveColumns) {
            2 -> 16.dp
            3 -> 14.dp
            4 -> 10.dp
            else -> 8.dp
        }
        val edgePad = metrics.gridHorizontalPadding

        LazyVerticalGrid(
            columns = GridCells.Fixed(effectiveColumns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = edgePad + cutoutPadding.calculateStartPadding(layoutDirection),
                end = edgePad + cutoutPadding.calculateEndPadding(layoutDirection),
                top = 6.dp,
                bottom = navBottom + if (metrics.isShortScreen) 92.dp else 112.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            if (isPartialPermission) {
                item(
                    key = "partial_permission_banner",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    PartialAccessBanner(
                        onManage = onRequestMoreAccess,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }

            groups.forEach { group ->
                item(
                    key = "header_${group.key}",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    DateSectionHeader(
                        title = group.title,
                        count = group.items.size,
                    )
                }

                itemsIndexed(
                    items = group.items,
                    key = { _, item -> "media_${item.id}_${item.contentUri}" },
                ) { _, item ->
                    val globalIndex = indexLookup[item.contentUri] ?: 0
                    MediaGridTile(
                        item = item,
                        thumbnailCache = thumbnailCache,
                        isSelectionMode = isSelectionMode,
                        isSelected = item.id in selectedIds,
                        cornerRadius = corner,
                        onClick = { onItemClick(item, globalIndex) },
                        onLongClick = { onItemLongClick(item) },
                    )
                }
            }
        }

        // Right-edge Fast Timeline Scrubber when >= 40 items
        if (enableFastScrubber && allItems.size >= 40 && scrubberData.first > 0) {
            FastTimelineScrubber(
                gridState = gridState,
                totalGridItems = scrubberData.first,
                sections = scrubberData.second,
                bottomInsetPadding = navBottom + if (metrics.isShortScreen) 84.dp else 104.dp,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        // Floating column-count indicator pill
        androidx.compose.animation.AnimatedVisibility(
            visible = showColumnPill,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.90f, animationSpec = tween(160)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.90f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = stringResource(R.string.grid_columns_badge, effectiveColumns),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
    }
    }
}

@Composable
private fun FastTimelineScrubber(
    gridState: LazyGridState,
    totalGridItems: Int,
    sections: List<ScrubberSection>,
    bottomInsetPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thumbHeightDp = 44.dp
    val thumbHeightPx = remember(density) { with(density) { thumbHeightDp.toPx() } }

    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    var lastHapticLabel by remember { mutableStateOf("") }

    val scrollFraction by remember(gridState, totalGridItems) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val visibleCount = layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            val maxIndex = (totalGridItems - visibleCount).coerceAtLeast(1)
            (gridState.firstVisibleItemIndex.toFloat() / maxIndex.toFloat()).coerceIn(0f, 1f)
        }
    }

    val activeFraction = if (isScrubbing) dragFraction else scrollFraction

    val activeDateLabel by remember(activeFraction, sections, totalGridItems, gridState, isScrubbing) {
        derivedStateOf {
            val targetIdx = if (isScrubbing) {
                (activeFraction * (totalGridItems - 1)).roundToInt().coerceIn(0, (totalGridItems - 1).coerceAtLeast(0))
            } else {
                gridState.firstVisibleItemIndex.coerceIn(0, (totalGridItems - 1).coerceAtLeast(0))
            }
            sections.firstOrNull { targetIdx >= it.startGridIndex && targetIdx < it.endGridIndexExclusive }?.monthLabel
                ?: sections.lastOrNull()?.monthLabel.orEmpty()
        }
    }

    LaunchedEffect(isScrubbing, gridState.isScrollInProgress) {
        if (isScrubbing || gridState.isScrollInProgress) {
            visible = true
        } else {
            delay(1300L)
            visible = false
        }
    }

    fun scrubToPointerY(pointerY: Float) {
        val usable = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val fraction = ((pointerY - thumbHeightPx / 2f) / usable).coerceIn(0f, 1f)
        dragFraction = fraction
        val targetIdx = (fraction * (totalGridItems - 1).coerceAtLeast(0)).roundToInt()
            .coerceIn(0, (totalGridItems - 1).coerceAtLeast(0))
        val newLabel = sections.firstOrNull {
            targetIdx >= it.startGridIndex && targetIdx < it.endGridIndexExclusive
        }?.monthLabel.orEmpty()
        if (newLabel.isNotEmpty() && newLabel != lastHapticLabel) {
            lastHapticLabel = newLabel
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        coroutineScope.launch {
            gridState.scrollToItem(targetIdx)
        }
    }

    val thumbWidth by animateDpAsState(
        targetValue = if (isScrubbing) 10.dp else 6.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "scrubberThumbW",
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 12.dp, bottom = bottomInsetPadding, end = 2.dp),
    ) {
        val usablePx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
        val thumbOffsetY = (activeFraction * usablePx).roundToInt()

        // Floating MD3E date pill aligned with finger Y-position while scrubbing
        androidx.compose.animation.AnimatedVisibility(
            visible = isScrubbing && activeDateLabel.isNotEmpty(),
            enter = fadeIn(tween(120)) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
            ),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.90f, animationSpec = tween(130)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 36.dp)
                .offset { IntOffset(0, thumbOffsetY) },
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = activeDateLabel,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // Right-edge gesture-excluded drag strip
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(32.dp)
                .systemGestureExclusion()
                .onSizeChanged { trackHeightPx = it.height.toFloat() }
                .pointerInput(totalGridItems, sections) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            visible = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scrubToPointerY(offset.y)
                        },
                        onDragEnd = { isScrubbing = false },
                        onDragCancel = { isScrubbing = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            scrubToPointerY(change.position.y)
                        },
                    )
                },
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = visible || isScrubbing,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(240)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp)
                    .offset { IntOffset(0, thumbOffsetY) },
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isScrubbing) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    shadowElevation = if (isScrubbing) 4.dp else 1.dp,
                    modifier = Modifier
                        .width(thumbWidth.coerceAtLeast(4.dp))
                        .height(thumbHeightDp),
                ) {}
            }
        }
    }
}

@Composable
fun FlatPhotosGrid(
    items: List<MediaItem>,
    thumbnailCache: ThumbnailCache,
    columns: Int,
    selectedIds: Set<Long>,
    isSelectionMode: Boolean,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    onItemClick: (MediaItem, Int) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    onChangeColumns: ((Int) -> Unit)? = null,
) {
    if (items.isEmpty()) {
        EmptyStateView(
            icon = emptyIcon,
            title = emptyTitle,
            subtitle = emptySubtitle,
            modifier = modifier,
        )
        return
    }

    val metrics = rememberGalleryAdaptiveMetrics()
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutoutPadding = WindowInsets.displayCutout
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()

    val effectiveColumns = columns.coerceIn(2, 5)
    val latestColumns by rememberUpdatedState(effectiveColumns)
    val latestOnChangeColumns by rememberUpdatedState(onChangeColumns)

    val pinchModifier = if (onChangeColumns != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var cumulativeZoom = 1f
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                        val zoom = event.calculateZoom()
                        if (!zoom.isNaN() && zoom > 0f && zoom != 1f) {
                            cumulativeZoom *= zoom
                            if (cumulativeZoom >= 1.24f) {
                                val next = (latestColumns - 1).coerceIn(2, 5)
                                if (next != latestColumns) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnChangeColumns?.invoke(next)
                                }
                                cumulativeZoom = 1f
                            } else if (cumulativeZoom <= 0.80f) {
                                val next = (latestColumns + 1).coerceIn(2, 5)
                                if (next != latestColumns) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnChangeColumns?.invoke(next)
                                }
                                cumulativeZoom = 1f
                            }
                        }
                        event.changes.forEach { it.consume() }
                    } else {
                        cumulativeZoom = 1f
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(pinchModifier),
    ) {
        val spacing = when (effectiveColumns) {
            2 -> 6.dp
            3 -> 5.dp
            4 -> 3.dp
            else -> 2.dp
        }
        val corner = when (effectiveColumns) {
            2 -> 16.dp
            3 -> 14.dp
            4 -> 10.dp
            else -> 8.dp
        }
        val edgePad = metrics.gridHorizontalPadding

        LazyVerticalGrid(
            columns = GridCells.Fixed(effectiveColumns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = edgePad + cutoutPadding.calculateStartPadding(layoutDirection),
                end = edgePad + cutoutPadding.calculateEndPadding(layoutDirection),
                top = 8.dp,
                bottom = navBottom + if (metrics.isShortScreen) 92.dp else 112.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            itemsIndexed(
                items = items,
                key = { _, item -> "flat_${item.id}_${item.contentUri}" },
            ) { index, item ->
                MediaGridTile(
                    item = item,
                    thumbnailCache = thumbnailCache,
                    isSelectionMode = isSelectionMode,
                    isSelected = item.id in selectedIds,
                    cornerRadius = corner,
                    onClick = { onItemClick(item, index) },
                    onLongClick = { onItemLongClick(item) },
                )
            }
        }
    }
}

@Composable
private fun DateSectionHeader(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun PartialAccessBanner(
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.PermMedia,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.permission_partial_banner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            ExpressivePressSurface(
                onClick = onManage,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                pressedScale = 0.93f,
            ) {
                Text(
                    text = stringResource(R.string.permission_manage),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    emblemShape: Shape? = null,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val resolvedShape = emblemShape ?: MaterialShapes.SoftBurst.toShape()
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = if (metrics.isNarrowPhone) 24.dp else 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = resolvedShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                modifier = Modifier.size(92.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
