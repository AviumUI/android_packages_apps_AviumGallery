package org.avium.gallery.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.avium.gallery.R
import org.avium.gallery.data.MediaDateGroup
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.components.ExpressivePressSurface
import org.avium.gallery.ui.components.MediaGridTile
import org.avium.gallery.ui.components.rememberGalleryAdaptiveMetrics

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
) {
    if (isLoading && allItems.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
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
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    val metrics = rememberGalleryAdaptiveMetrics()
    val layoutDirection = LocalLayoutDirection.current
    val indexLookup = remember(allItems) {
        allItems.withIndex().associate { (idx, item) -> item.contentUri to idx }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutoutPadding = WindowInsets.displayCutout
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptiveBase = metrics.adaptivePhotoColumns(maxWidth.value)
        val denseOffset = if (columns > 3) 1 else 0
        val effectiveColumns = (adaptiveBase + denseOffset).coerceIn(2, 8)
        val spacing = if (effectiveColumns >= 4) 3.dp else 5.dp
        val corner = if (effectiveColumns >= 4) 10.dp else 14.dp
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
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutoutPadding = WindowInsets.displayCutout
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptiveBase = metrics.adaptivePhotoColumns(maxWidth.value)
        val denseOffset = if (columns > 3) 1 else 0
        val effectiveColumns = (adaptiveBase + denseOffset).coerceIn(2, 8)
        val spacing = if (effectiveColumns >= 4) 3.dp else 5.dp
        val corner = if (effectiveColumns >= 4) 10.dp else 14.dp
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
            style = MaterialTheme.typography.titleMedium,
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

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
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
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(84.dp),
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
                style = MaterialTheme.typography.titleLarge,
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
