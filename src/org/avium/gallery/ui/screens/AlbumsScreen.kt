package org.avium.gallery.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.avium.gallery.R
import org.avium.gallery.data.Album
import org.avium.gallery.data.SmartAlbumType
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.components.AsyncMediaImage
import org.avium.gallery.ui.components.ExpressiveIconButton
import org.avium.gallery.ui.components.rememberGalleryAdaptiveMetrics

private data class SmartCollectionItem(
    val type: SmartAlbumType,
    val icon: ImageVector,
    val label: String,
    val count: Int,
    val badgeContainer: Color,
    val badgeContent: Color,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    gridState: LazyGridState = rememberLazyGridState(),
    onHideAlbum: ((Album) -> Unit)? = null,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val layoutDirection = LocalLayoutDirection.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutoutPadding = WindowInsets.displayCutout
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    val horizontalPad = metrics.horizontalPadding
    val gridSpacingH = if (metrics.isNarrowPhone) 10.dp else 14.dp
    val gridSpacingV = if (metrics.isNarrowPhone) 14.dp else 18.dp
    // 160dp min cell yields 2 cols on standard phones and 3-5 cols on foldables/tablets;
    // tighten slightly on <380dp phones so they still keep a clean 2-column album grid.
    val adaptiveMinCellSize = if (metrics.screenWidthDp < 380) 136.dp else 160.dp

    val videosLabel = stringResource(R.string.album_videos)
    val favoritesLabel = stringResource(R.string.album_favorites)
    val screenshotsLabel = stringResource(R.string.album_screenshots)
    val trashLabel = stringResource(R.string.album_trash)

    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val onTertiaryContainer = MaterialTheme.colorScheme.onTertiaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val surfaceHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurface = MaterialTheme.colorScheme.onSurface

    val smartCollections = remember(
        videosCount,
        favoritesCount,
        screenshotsCount,
        trashCount,
        showTrashShortcut,
        videosLabel,
        favoritesLabel,
        screenshotsLabel,
        trashLabel,
        primaryContainer,
        onPrimaryContainer,
        tertiaryContainer,
        onTertiaryContainer,
        secondaryContainer,
        onSecondaryContainer,
        surfaceHighest,
        onSurface,
    ) {
        buildList {
            add(
                SmartCollectionItem(
                    type = SmartAlbumType.VIDEOS,
                    icon = Icons.Rounded.Videocam,
                    label = videosLabel,
                    count = videosCount,
                    badgeContainer = primaryContainer,
                    badgeContent = onPrimaryContainer,
                ),
            )
            add(
                SmartCollectionItem(
                    type = SmartAlbumType.FAVORITES,
                    icon = Icons.Rounded.Favorite,
                    label = favoritesLabel,
                    count = favoritesCount,
                    badgeContainer = tertiaryContainer,
                    badgeContent = onTertiaryContainer,
                ),
            )
            add(
                SmartCollectionItem(
                    type = SmartAlbumType.SCREENSHOTS,
                    icon = Icons.Rounded.Smartphone,
                    label = screenshotsLabel,
                    count = screenshotsCount,
                    badgeContainer = secondaryContainer,
                    badgeContent = onSecondaryContainer,
                ),
            )
            if (showTrashShortcut) {
                add(
                    SmartCollectionItem(
                        type = SmartAlbumType.TRASH,
                        icon = Icons.Rounded.DeleteOutline,
                        label = trashLabel,
                        count = trashCount,
                        badgeContainer = surfaceHighest,
                        badgeContent = onSurface,
                    ),
                )
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = adaptiveMinCellSize),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalPad + cutoutPadding.calculateStartPadding(layoutDirection),
            end = horizontalPad + cutoutPadding.calculateEndPadding(layoutDirection),
            top = 8.dp,
            bottom = navBottom + if (metrics.isShortScreen) 92.dp else 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(gridSpacingH),
        verticalArrangement = Arrangement.spacedBy(gridSpacingV),
    ) {
        item(
            key = "smart_section_header",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Text(
                text = stringResource(R.string.album_smart_section),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }

        // Official MD3E SegmentedListItem Smart Collections Group
        item(
            key = "smart_segmented_list",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                smartCollections.forEachIndexed { index, entry ->
                    SegmentedListItem(
                        onClick = { onOpenSmartAlbum(entry.type) },
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = smartCollections.size,
                        ),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        contentPadding = PaddingValues(
                            horizontal = if (metrics.isNarrowPhone) 12.dp else 16.dp,
                            vertical = if (metrics.isShortScreen) 8.dp else 10.dp,
                        ),
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = entry.badgeContainer,
                                modifier = Modifier.size(if (metrics.isNarrowPhone) 36.dp else 40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = entry.icon,
                                        contentDescription = null,
                                        tint = entry.badgeContent,
                                        modifier = Modifier.size(if (metrics.isNarrowPhone) 18.dp else 20.dp),
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = entry.count.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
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
                        emblemShape = MaterialShapes.Cookie9Sided.toShape(),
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
                    onHide = onHideAlbum?.let { hideFn -> { hideFn(album) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCard(
    album: Album,
    thumbnailCache: ThumbnailCache,
    onClick: () -> Unit,
    onHide: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "albumCardScale",
    )
    val coverCorner by animateDpAsState(
        targetValue = if (isPressed) 18.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "albumCoverCorner",
    )
    val safeCorner = coverCorner.coerceAtLeast(0.dp)

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(RoundedCornerShape(safeCorner))
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                    onLongClick = if (onHide != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    } else {
                        null
                    },
                ),
        ) {
            Surface(
                shape = RoundedCornerShape(safeCorner),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncMediaImage(
                        item = album.coverItem,
                        thumbnailCache = thumbnailCache,
                        sizePx = 512,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (onHide != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                        ) {
                            ExpressiveIconButton(
                                onClick = { showMenu = true },
                                containerColor = Color.Black.copy(alpha = 0.42f),
                                contentColor = Color.White,
                                size = 32.dp,
                                pressedScale = 0.88f,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_hide_album)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        onHide()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMediumEmphasized,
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
        }
    }
}
