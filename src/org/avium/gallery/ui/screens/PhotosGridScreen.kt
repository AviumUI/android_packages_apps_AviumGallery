package org.avium.gallery.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.avium.gallery.R
import org.avium.gallery.data.MediaDateGroup
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.components.MediaGridTile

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
) {
    if (isLoading && allItems.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (allItems.isEmpty()) {
        EmptyStateView(
            icon = emptyIcon,
            title = emptyTitle,
            subtitle = emptySubtitle,
            modifier = modifier,
        )
        return
    }

    val indexLookup = remember(allItems) {
        allItems.withIndex().associate { (idx, item) -> item.id to idx }
    }
    val spacing = if (columns >= 4) 3.dp else 5.dp
    val corner = if (columns >= 4) 10.dp else 14.dp

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 10.dp,
            end = 10.dp,
            top = 6.dp,
            bottom = 112.dp,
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
                key = { _, item -> "media_${item.id}" },
            ) { _, item ->
                val globalIndex = indexLookup[item.id] ?: 0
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

    val spacing = if (columns >= 4) 3.dp else 5.dp
    val corner = if (columns >= 4) 10.dp else 14.dp

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 10.dp,
            end = 10.dp,
            top = 8.dp,
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> "flat_${item.id}" },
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
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onManage) {
                Text(
                    text = stringResource(R.string.permission_manage),
                    style = MaterialTheme.typography.labelLarge,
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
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
