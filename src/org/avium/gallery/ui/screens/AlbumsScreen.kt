package org.avium.gallery.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.avium.gallery.R
import org.avium.gallery.data.Album
import org.avium.gallery.data.SmartAlbumType
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.components.AsyncMediaImage

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    videosCount: Int,
    favoritesCount: Int,
    screenshotsCount: Int,
    trashCount: Int,
    showTrashShortcut: Boolean,
    thumbnailCache: ThumbnailCache,
    onOpenAlbum: (Album) -> Unit,
    onOpenSmartAlbum: (SmartAlbumType) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(
            key = "smart_section_header",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Text(
                text = stringResource(R.string.album_smart_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item(
            key = "smart_pills_row",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                item("pill_videos") {
                    SmartAlbumPill(
                        icon = Icons.Rounded.Videocam,
                        label = stringResource(R.string.album_videos),
                        count = videosCount,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { onOpenSmartAlbum(SmartAlbumType.VIDEOS) },
                    )
                }
                item("pill_favorites") {
                    SmartAlbumPill(
                        icon = Icons.Rounded.Favorite,
                        label = stringResource(R.string.album_favorites),
                        count = favoritesCount,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = { onOpenSmartAlbum(SmartAlbumType.FAVORITES) },
                    )
                }
                item("pill_screenshots") {
                    SmartAlbumPill(
                        icon = Icons.Rounded.Smartphone,
                        label = stringResource(R.string.album_screenshots),
                        count = screenshotsCount,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = { onOpenSmartAlbum(SmartAlbumType.SCREENSHOTS) },
                    )
                }
                if (showTrashShortcut) {
                    item("pill_trash") {
                        SmartAlbumPill(
                            icon = Icons.Rounded.DeleteOutline,
                            label = stringResource(R.string.album_trash),
                            count = trashCount,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = { onOpenSmartAlbum(SmartAlbumType.TRASH) },
                        )
                    }
                }
            }
        }

        item(
            key = "device_folders_header",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Text(
                text = stringResource(R.string.album_all_folders),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        if (albums.isEmpty()) {
            item(
                key = "albums_empty",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.Folder,
                        title = stringResource(R.string.empty_albums_title),
                        subtitle = stringResource(R.string.empty_albums_subtitle),
                    )
                }
            }
        } else {
            items(
                items = albums,
                key = { album -> "album_${album.id}" },
            ) { album ->
                AlbumCard(
                    album = album,
                    thumbnailCache = thumbnailCache,
                    onClick = { onOpenAlbum(album) },
                )
            }
        }
    }
}

@Composable
private fun SmartAlbumPill(
    icon: ImageVector,
    label: String,
    count: Int,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    thumbnailCache: ThumbnailCache,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            AsyncMediaImage(
                item = album.coverItem,
                thumbnailCache = thumbnailCache,
                sizePx = 512,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Text(
            text = if (album.count == 1) {
                stringResource(R.string.items_count_one, album.count)
            } else {
                stringResource(R.string.items_count_other, album.count)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}
