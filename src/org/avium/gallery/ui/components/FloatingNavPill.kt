package org.avium.gallery.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import kotlin.math.exp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.avium.gallery.R
import org.avium.gallery.ui.BottomTab

/**
 * Responsive layout metrics derived from current window configuration so every
 * AviumGallery surface adapts smoothly from 320dp narrow phones and large
 * accessibility font scales up to foldables, tablets, and landscape cutouts.
 */
@Immutable
data class GalleryAdaptiveMetrics(
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val fontScale: Float,
) {
    val isNarrowPhone: Boolean get() = screenWidthDp < 360
    val isShortScreen: Boolean get() = screenHeightDp < 580
    val isLargeFont: Boolean get() = fontScale >= 1.25f
    val isCompactControls: Boolean get() = isNarrowPhone || isLargeFont
    val isTabletOrWide: Boolean get() = screenWidthDp >= 600

    val horizontalPadding: Dp
        get() = when {
            screenWidthDp < 360 -> 12.dp
            screenWidthDp >= 600 -> 24.dp
            else -> 16.dp
        }

    val gridHorizontalPadding: Dp
        get() = when {
            screenWidthDp < 360 -> 8.dp
            screenWidthDp >= 600 -> 16.dp
            else -> 10.dp
        }

    fun adaptivePhotoColumns(availableWidthDp: Float = screenWidthDp.toFloat()): Int = when {
        availableWidthDp < 420f -> 3
        availableWidthDp < 600f -> 4
        availableWidthDp < 840f -> 5
        else -> 6
    }
}

@Composable
fun rememberGalleryAdaptiveMetrics(): GalleryAdaptiveMetrics {
    val config = LocalConfiguration.current
    return remember(config.screenWidthDp, config.screenHeightDp, config.fontScale) {
        GalleryAdaptiveMetrics(
            screenWidthDp = config.screenWidthDp,
            screenHeightDp = config.screenHeightDp,
            fontScale = config.fontScale,
        )
    }
}

/**
 * Material 3 Expressive segmented list item corner geometry.
 * Outer ends of a section use generous 24dp corners; adjacent items inside a group
 * share tight 6dp inner corners separated by a 2dp gap.
 */
fun md3eSegmentedShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp,
): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius,
        )
        count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
            bottomEnd = outerRadius,
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

/**
 * Material 3 Expressive segmented list item surface with dynamic press corner morphing,
 * subtle spring scale feedback, bounded ripple, and crisp haptic response.
 */
@Composable
fun ExpressiveSegmentedItemSurface(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    hapticEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val isTop = count <= 1 || index == 0
    val isBottom = count <= 1 || index == count - 1

    val topRadius by animateDpAsState(
        targetValue = when {
            isTop -> if (isPressed && enabled) (outerRadius - 4.dp).coerceAtLeast(12.dp) else outerRadius
            isPressed && enabled -> 14.dp
            else -> innerRadius
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "md3e_seg_top_r",
    )
    val bottomRadius by animateDpAsState(
        targetValue = when {
            isBottom -> if (isPressed && enabled) (outerRadius - 4.dp).coerceAtLeast(12.dp) else outerRadius
            isPressed && enabled -> 14.dp
            else -> innerRadius
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "md3e_seg_bot_r",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "md3e_seg_scale",
    )

    val safeTop = topRadius.coerceAtLeast(0.dp)
    val safeBottom = bottomRadius.coerceAtLeast(0.dp)
    val shape = RoundedCornerShape(
        topStart = safeTop,
        topEnd = safeTop,
        bottomStart = safeBottom,
        bottomEnd = safeBottom,
    )

    Surface(
        onClick = {
            if (hapticEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        content = content,
    )
}

/**
 * Reusable MD3E tactile surface with spring press scale, bounded ripple, and crisp haptic feedback.
 */
@Composable
fun ExpressivePressSurface(
    onClick: () -> Unit,
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    hapticType: HapticFeedbackType? = HapticFeedbackType.TextHandleMove,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "expressive_press_scale",
    )

    Surface(
        onClick = {
            if (hapticType != null) {
                haptic.performHapticFeedback(hapticType)
            }
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = color,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        content = content,
    )
}

/**
 * Tactile MD3E icon button with spring press scale, subtle squircle corner morph,
 * bounded Material 3 ripple, and crisp haptic feedback.
 */
@Composable
fun ExpressiveIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
    pressedScale: Float = 0.88f,
    hapticType: HapticFeedbackType? = HapticFeedbackType.TextHandleMove,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 580f),
        label = "expressive_icon_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (isPressed && enabled) 13.dp else (size / 2),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 560f,
        ),
        label = "expressive_icon_corner",
    )
    val resolvedContentColor = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                onClick = {
                    if (hapticType != null) {
                        haptic.performHapticFeedback(hapticType)
                    }
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavPill(
    selectedTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val compact = metrics.isCompactControls
    val safeBottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)

    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
        contentPadding = PaddingValues(
            horizontal = if (compact) 6.dp else 8.dp,
            vertical = if (compact) 6.dp else 8.dp,
        ),
        modifier = modifier
            .windowInsetsPadding(safeBottomInsets)
            .padding(
                horizontal = if (metrics.isNarrowPhone) 12.dp else 20.dp,
                vertical = if (metrics.isShortScreen) 8.dp else 14.dp,
            )
            .widthIn(max = 520.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavPillItem(
                selected = selectedTab == BottomTab.PHOTOS,
                icon = Icons.Rounded.PhotoLibrary,
                label = stringResource(R.string.nav_photos),
                compact = compact,
                onClick = { onSelectTab(BottomTab.PHOTOS) },
            )
            NavPillItem(
                selected = selectedTab == BottomTab.ALBUMS,
                icon = Icons.Rounded.Collections,
                label = stringResource(R.string.nav_albums),
                compact = compact,
                onClick = { onSelectTab(BottomTab.ALBUMS) },
            )
            NavPillItem(
                selected = selectedTab == BottomTab.FAVORITES,
                icon = if (selectedTab == BottomTab.FAVORITES) {
                    Icons.Rounded.Favorite
                } else {
                    Icons.Rounded.FavoriteBorder
                },
                label = stringResource(R.string.nav_favorites),
                compact = compact,
                onClick = { onSelectTab(BottomTab.FAVORITES) },
            )
        }
    }
}

@Composable
private fun NavPillItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "navPillBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "navPillFg",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "navPillPressScale",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 480f),
        label = "navPillIconScale",
    )
    val horizontalPadding by animateDpAsState(
        targetValue = when {
            selected && compact -> 13.dp
            selected -> 18.dp
            compact -> 11.dp
            else -> 15.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 480f,
        ),
        label = "navPillPadH",
    )

    Box(
        modifier = Modifier
            .height(if (compact) 44.dp else 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = horizontalPadding.coerceAtLeast(0.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier
                    .size(if (compact) 20.dp else 22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 460f,
                    ),
                ) + fadeIn(tween(170)),
                exit = shrinkHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 520f,
                    ),
                ) + fadeOut(tween(110)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(if (compact) 5.dp else 8.dp))
                    Text(
                        text = label,
                        style = if (compact) {
                            MaterialTheme.typography.labelMedium
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (compact) 116.dp else 180.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SelectionActionPill(
    isTrashMode: Boolean,
    allFavorites: Boolean,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTrashOrDelete: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
    canRename: Boolean = false,
    onRename: (() -> Unit)? = null,
    onMoveToAlbum: (() -> Unit)? = null,
    onCopyToAlbum: (() -> Unit)? = null,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val haptic = LocalHapticFeedback.current
    val buttonSize = if (metrics.isNarrowPhone) 42.dp else 46.dp
    val safeBottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    val favIconScale by animateFloatAsState(
        targetValue = if (allFavorites) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "selectionFavScale",
    )

    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        contentPadding = PaddingValues(
            horizontal = if (metrics.isNarrowPhone) 10.dp else 14.dp,
            vertical = 6.dp,
        ),
        modifier = modifier
            .windowInsetsPadding(safeBottomInsets)
            .padding(
                horizontal = if (metrics.isNarrowPhone) 12.dp else 24.dp,
                vertical = if (metrics.isShortScreen) 8.dp else 14.dp,
            )
            .widthIn(max = 520.dp),
    ) {
        val toolbarContentColor = LocalContentColor.current
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (metrics.isNarrowPhone) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isTrashMode) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRestore()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarContentColor),
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = stringResource(R.string.action_restore),
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTrashOrDelete()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = stringResource(R.string.action_delete_forever),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShare()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarContentColor),
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.action_share),
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarContentColor),
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        imageVector = if (allFavorites) {
                            Icons.Rounded.Favorite
                        } else {
                            Icons.Rounded.FavoriteBorder
                        },
                        contentDescription = stringResource(
                            if (allFavorites) R.string.action_unfavorite else R.string.action_favorite,
                        ),
                        modifier = Modifier.graphicsLayer {
                            scaleX = favIconScale
                            scaleY = favIconScale
                        },
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTrashOrDelete()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarContentColor),
                    modifier = Modifier.size(buttonSize),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_trash),
                    )
                }
                if (onMoveToAlbum != null || onCopyToAlbum != null || (canRename && onRename != null)) {
                    var showOverflow by remember { mutableStateOf(false) }
                    Box {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showOverflow = true
                            },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarContentColor),
                            modifier = Modifier.size(buttonSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more),
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false },
                        ) {
                            if (canRename && onRename != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_rename)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DriveFileRenameOutline,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflow = false
                                        onRename()
                                    },
                                )
                            }
                            if (onMoveToAlbum != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_move_to_album)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DriveFileMove,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflow = false
                                        onMoveToAlbum()
                                    },
                                )
                            }
                            if (onCopyToAlbum != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_copy_to_album)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflow = false
                                        onCopyToAlbum()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PickerConfirmPill(
    selectedCount: Int,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val haptic = LocalHapticFeedback.current
    val safeBottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    val enabled = selectedCount > 0

    Box(
        modifier = modifier
            .windowInsetsPadding(safeBottomInsets)
            .padding(
                horizontal = if (metrics.isNarrowPhone) 12.dp else 20.dp,
                vertical = if (metrics.isShortScreen) 8.dp else 14.dp,
            )
            .widthIn(max = 440.dp),
    ) {
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfirm()
            },
            shapes = ButtonDefaults.shapes(),
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = if (enabled) 6.dp else 1.dp,
            ),
            contentPadding = PaddingValues(
                horizontal = if (metrics.isNarrowPhone) 18.dp else 24.dp,
                vertical = 0.dp,
            ),
            modifier = Modifier.height(if (metrics.isShortScreen) 48.dp else 54.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.picker_confirm, selectedCount),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private enum class AviumPtrPhase {
    IDLE,
    PULLING,
    READY,
    REFRESHING,
    DONE,
}

/**
 * Custom MD3E elastic pull-to-refresh container with rubber-band resistance,
 * content displacement, threshold haptic detent, official ContainedLoadingIndicator
 * morphing, and brief completion confirmation before spring-back.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AviumPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val motionScheme = MaterialTheme.motionScheme

    val triggerPx = with(density) { 74.dp.toPx() }
    val maxPullPx = with(density) { 124.dp.toPx() }
    val restingPx = with(density) { 64.dp.toPx() }

    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnRefresh by rememberUpdatedState(onRefresh)
    val latestIsRefreshing by rememberUpdatedState(isRefreshing)

    val offsetAnim = remember { Animatable(0f) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var phase by remember { mutableStateOf(AviumPtrPhase.IDLE) }

    fun rubberBand(raw: Float): Float {
        if (raw <= 0f) return 0f
        return (maxPullPx * (1.0 - exp((-raw / (maxPullPx * 1.35f)).toDouble()))).toFloat()
    }

    LaunchedEffect(phase) {
        when (phase) {
            AviumPtrPhase.REFRESHING -> {
                val startedAt = SystemClock.uptimeMillis()
                val minVisualMs = 460L
                // Give ViewModel a short grace window to flip isRefreshing -> true, then wait for completion.
                delay(140L)
                if (latestIsRefreshing) {
                    withTimeoutOrNull(3500L) {
                        snapshotFlow { latestIsRefreshing }.first { !it }
                    }
                }
                val remaining = (minVisualMs - (SystemClock.uptimeMillis() - startedAt)).coerceAtLeast(0L)
                if (remaining > 0L) delay(remaining)
                phase = AviumPtrPhase.DONE
            }
            AviumPtrPhase.DONE -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay(420L)
                rawPullPx = 0f
                offsetAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = motionScheme.defaultSpatialSpec(),
                )
                phase = AviumPtrPhase.IDLE
            }
            else -> Unit
        }
    }

    val nestedScrollConnection = remember(triggerPx, maxPullPx, restingPx, motionScheme) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!latestEnabled || source != NestedScrollSource.UserInput) return Offset.Zero
                if ((phase == AviumPtrPhase.PULLING || phase == AviumPtrPhase.READY) && available.y < 0f && rawPullPx > 0f) {
                    val prevVisual = offsetAnim.value
                    rawPullPx = (rawPullPx + available.y).coerceAtLeast(0f)
                    val newVisual = rubberBand(rawPullPx)
                    scope.launch { offsetAnim.snapTo(newVisual) }
                    if (newVisual <= 0.5f) {
                        phase = AviumPtrPhase.IDLE
                    } else if (newVisual < triggerPx && phase == AviumPtrPhase.READY) {
                        phase = AviumPtrPhase.PULLING
                    }
                    return Offset(0f, (newVisual - prevVisual).coerceAtLeast(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!latestEnabled || source != NestedScrollSource.UserInput) return Offset.Zero
                if (phase == AviumPtrPhase.REFRESHING || phase == AviumPtrPhase.DONE) return Offset.Zero
                if (available.y > 0f) {
                    rawPullPx = (rawPullPx + available.y).coerceAtMost(maxPullPx * 5f)
                    val newVisual = rubberBand(rawPullPx)
                    scope.launch { offsetAnim.snapTo(newVisual) }
                    if (newVisual >= triggerPx) {
                        if (phase != AviumPtrPhase.READY) {
                            phase = AviumPtrPhase.READY
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    } else if (newVisual > 1f) {
                        phase = AviumPtrPhase.PULLING
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!latestEnabled) return Velocity.Zero
                return when (phase) {
                    AviumPtrPhase.READY -> {
                        phase = AviumPtrPhase.REFRESHING
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnRefresh()
                        scope.launch {
                            offsetAnim.animateTo(
                                targetValue = restingPx,
                                animationSpec = motionScheme.fastSpatialSpec(),
                            )
                        }
                        Velocity(0f, available.y)
                    }
                    AviumPtrPhase.PULLING -> {
                        rawPullPx = 0f
                        phase = AviumPtrPhase.IDLE
                        scope.launch {
                            offsetAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                            )
                        }
                        Velocity(0f, available.y)
                    }
                    else -> Velocity.Zero
                }
            }
        }
    }

    val currentOffset = offsetAnim.value
    val pullProgress = (currentOffset / triggerPx).coerceIn(0f, 1f)
    val pillScale by animateFloatAsState(
        targetValue = when (phase) {
            AviumPtrPhase.READY -> 1.06f
            AviumPtrPhase.DONE -> 1.03f
            else -> 1f
        },
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "avium_ptr_pill_scale",
    )
    val pillBg by animateColorAsState(
        targetValue = when (phase) {
            AviumPtrPhase.READY -> MaterialTheme.colorScheme.primaryContainer
            AviumPtrPhase.REFRESHING -> MaterialTheme.colorScheme.secondaryContainer
            AviumPtrPhase.DONE -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "avium_ptr_pill_bg",
    )
    val pillFg by animateColorAsState(
        targetValue = when (phase) {
            AviumPtrPhase.READY -> MaterialTheme.colorScheme.onPrimaryContainer
            AviumPtrPhase.REFRESHING -> MaterialTheme.colorScheme.onSecondaryContainer
            AviumPtrPhase.DONE -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "avium_ptr_pill_fg",
    )

    Box(
        modifier = modifier
            .clipToBounds()
            .nestedScroll(nestedScrollConnection),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = currentOffset
                },
            content = content,
        )

        if (currentOffset > 2f || phase == AviumPtrPhase.REFRESHING || phase == AviumPtrPhase.DONE) {
            val revealAlpha = (currentOffset / (triggerPx * 0.42f)).coerceIn(0f, 1f)
            val revealScale = (0.72f + 0.28f * revealAlpha) * pillScale
            Surface(
                shape = CircleShape,
                color = pillBg,
                contentColor = pillFg,
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        val centerY = (currentOffset - size.height) * 0.5f
                        translationY = centerY.coerceAtLeast(with(density) { 6.dp.toPx() })
                        alpha = revealAlpha
                        scaleX = revealScale
                        scaleY = revealScale
                    },
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (phase) {
                        AviumPtrPhase.REFRESHING -> {
                            ContainedLoadingIndicator(
                                modifier = Modifier.size(28.dp),
                                containerColor = pillFg.copy(alpha = 0.14f),
                                indicatorColor = pillFg,
                            )
                        }
                        AviumPtrPhase.DONE -> {
                            Box(
                                modifier = Modifier.size(28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = pillFg,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        else -> {
                            ContainedLoadingIndicator(
                                progress = { pullProgress },
                                modifier = Modifier.size(28.dp),
                                containerColor = pillFg.copy(alpha = 0.12f),
                                indicatorColor = pillFg,
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = phase,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.94f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 0.94f))
                        },
                        label = "avium_ptr_label",
                    ) { curPhase ->
                        val labelRes = when (curPhase) {
                            AviumPtrPhase.READY -> org.avium.gallery.R.string.avium_ptr_release
                            AviumPtrPhase.REFRESHING -> org.avium.gallery.R.string.avium_ptr_refreshing
                            AviumPtrPhase.DONE -> org.avium.gallery.R.string.avium_ptr_done
                            else -> org.avium.gallery.R.string.avium_ptr_pull
                        }
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (curPhase == AviumPtrPhase.READY || curPhase == AviumPtrPhase.DONE) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Medium
                                },
                            ),
                            color = pillFg,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
