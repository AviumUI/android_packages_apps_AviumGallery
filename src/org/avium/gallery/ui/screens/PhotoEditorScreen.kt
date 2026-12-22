package org.avium.gallery.ui.screens

import android.app.Activity
import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.avium.gallery.R
import org.avium.gallery.data.AspectRatioPreset
import org.avium.gallery.data.BrushMode
import org.avium.gallery.data.EditSaveResult
import org.avium.gallery.data.EditState
import org.avium.gallery.data.EditStroke
import org.avium.gallery.data.FilterPreset
import org.avium.gallery.data.ImageEditorEngine
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.NormalizedCropRect
import org.avium.gallery.data.NormalizedPoint
import org.avium.gallery.data.ThumbnailCache
import org.avium.gallery.ui.components.ExpressiveIconButton
import org.avium.gallery.ui.components.ExpressivePressSurface
import org.avium.gallery.ui.components.rememberGalleryAdaptiveMetrics
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTab {
    TRANSFORM,
    ADJUST,
    FILTERS,
    BRUSH,
}

private val DOODLE_COLORS = listOf(
    0xFFFF3B30.toInt(),
    0xFFFFCC00.toInt(),
    0xFF34C759.toInt(),
    0xFF007AFF.toInt(),
    0xFFFFFFFF.toInt(),
)

private enum class AdjustProperty {
    BRIGHTNESS,
    CONTRAST,
    SATURATION,
    WARMTH,
}

private enum class CropDragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
    MOVE,
}

@Composable
fun PhotoEditorScreen(
    item: MediaItem,
    thumbnailCache: ThumbnailCache,
    onCancel: () -> Unit,
    onSaved: (Uri, Boolean) -> Unit,
    onSaveFailed: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember(item.id, item.contentUri) { mutableStateOf<Bitmap?>(null) }
    var filterThumbBitmap by remember(item.id, item.contentUri) { mutableStateOf<Bitmap?>(null) }
    var transformedPreview by remember(item.id, item.contentUri) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(item.id, item.contentUri) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showSaveChoiceDialog by remember { mutableStateOf(false) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    var editState by remember(item.id, item.contentUri) { mutableStateOf(EditState()) }
    var undoStack by remember(item.id, item.contentUri) { mutableStateOf<List<EditState>>(emptyList()) }
    var redoStack by remember(item.id, item.contentUri) { mutableStateOf<List<EditState>>(emptyList()) }
    var gestureSnapshot by remember(item.id, item.contentUri) { mutableStateOf<EditState?>(null) }
    var activeTab by remember { mutableStateOf(EditorTab.TRANSFORM) }
    var activeAdjust by remember { mutableStateOf(AdjustProperty.BRIGHTNESS) }
    var activeBrushMode by remember { mutableStateOf(BrushMode.MOSAIC) }
    var activeDoodleColor by remember { mutableIntStateOf(DOODLE_COLORS.first()) }
    var activeBrushWidth by remember { mutableFloatStateOf(0.038f) }
    var mosaicPreviewBitmap by remember(item.id, item.contentUri) { mutableStateOf<Bitmap?>(null) }

    val canOverwriteOriginal = remember(item.id, item.contentUri, item.isExternalOnly) {
        !item.isExternalOnly &&
            item.contentUri.scheme == ContentResolver.SCHEME_CONTENT &&
            runCatching { MediaStore.canManageMedia(context) }.getOrDefault(false)
    }

    fun commitEditState(next: EditState) {
        if (next == editState) return
        undoStack = (undoStack + editState).takeLast(30)
        redoStack = emptyList()
        editState = next
    }

    fun performUndo() {
        if (undoStack.isEmpty() || isSaving) return
        val previous = undoStack.last()
        undoStack = undoStack.dropLast(1)
        redoStack = (redoStack + editState).takeLast(30)
        editState = previous
    }

    fun performRedo() {
        if (redoStack.isEmpty() || isSaving) return
        val next = redoStack.last()
        redoStack = redoStack.dropLast(1)
        undoStack = (undoStack + editState).takeLast(30)
        editState = next
    }

    fun beginGestureEdit() {
        if (gestureSnapshot == null) {
            gestureSnapshot = editState
        }
    }

    fun finishGestureEdit() {
        val snap = gestureSnapshot
        gestureSnapshot = null
        if (snap != null && snap != editState) {
            undoStack = (undoStack + snap).takeLast(30)
            redoStack = emptyList()
        }
    }

    var pendingOverwriteRetry by remember { mutableStateOf(false) }
    val overwritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingOverwriteRetry) {
            pendingOverwriteRetry = false
            isSaving = true
            scope.launch {
                val saveRes = ImageEditorEngine.saveEditedImage(
                    context = context,
                    sourceItem = item,
                    fallbackBitmap = sourceBitmap,
                    state = editState,
                    overwriteOriginal = true,
                )
                isSaving = false
                when (saveRes) {
                    is EditSaveResult.Success -> onSaved(saveRes.uri, saveRes.overwritten)
                    else -> onSaveFailed()
                }
            }
        } else {
            pendingOverwriteRetry = false
            isSaving = false
        }
    }

    fun executeSave(overwrite: Boolean) {
        if (isSaving || !editState.hasChanges) return
        isSaving = true
        scope.launch {
            val saveRes = ImageEditorEngine.saveEditedImage(
                context = context,
                sourceItem = item,
                fallbackBitmap = sourceBitmap,
                state = editState,
                overwriteOriginal = overwrite,
            )
            when (saveRes) {
                is EditSaveResult.Success -> {
                    isSaving = false
                    onSaved(saveRes.uri, saveRes.overwritten)
                }
                is EditSaveResult.NeedsPermission -> {
                    pendingOverwriteRetry = overwrite
                    runCatching {
                        overwritePermissionLauncher.launch(
                            IntentSenderRequest.Builder(saveRes.intentSender).build(),
                        )
                    }.onFailure {
                        pendingOverwriteRetry = false
                        isSaving = false
                        onSaveFailed()
                    }
                }
                EditSaveResult.Failed -> {
                    isSaving = false
                    onSaveFailed()
                }
            }
        }
    }

    fun handleExitAttempt() {
        if (isSaving) return
        if (editState.hasChanges) {
            showDiscardDialog = true
        } else {
            onCancel()
        }
    }

    BackHandler(enabled = true) {
        handleExitAttempt()
    }

    LaunchedEffect(item.id, item.contentUri) {
        val loaded = thumbnailCache.loadFullBitmap(item, ThumbnailCache.DEFAULT_FULL_MAX_DIM)
        if (loaded == null) {
            loadFailed = true
            return@LaunchedEffect
        }
        sourceBitmap = loaded
        transformedPreview = loaded
        filterThumbBitmap = thumbnailCache.loadThumbnail(item, 220) ?: loaded
    }

    // Recompute transformed preview when rotate/flip changes
    LaunchedEffect(sourceBitmap, editState.rotationDegrees, editState.flipHorizontal, editState.flipVertical) {
        val src = sourceBitmap ?: return@LaunchedEffect
        val rotated = withContext(Dispatchers.Default) {
            val base = scaleForPreview(src, 1440)
            val out = ImageEditorEngine.renderTransformedPreview(base, editState)
            if (base !== src && base !== out) {
                base.recycle()
            }
            out
        }
        transformedPreview = rotated
    }

    // Build lightweight pixelated mosaic preview bitmap whenever needed
    val needsMosaicLayer = activeTab == EditorTab.BRUSH ||
        editState.brushStrokes.any { it.mode == BrushMode.MOSAIC }
    LaunchedEffect(
        transformedPreview,
        editState.straightenDegrees,
        editState.brightness,
        editState.contrast,
        editState.saturation,
        editState.warmth,
        editState.filter,
        needsMosaicLayer,
    ) {
        val base = transformedPreview
        if (!needsMosaicLayer || base == null || base.isRecycled) return@LaunchedEffect
        val nextMosaic = withContext(Dispatchers.Default) {
            val smallBase = scaleForPreview(base, 480)
            val straightened = ImageEditorEngine.renderStraightenedBitmap(smallBase, editState.straightenDegrees)
            if (smallBase !== base && smallBase !== straightened && !smallBase.isRecycled) {
                smallBase.recycle()
            }
            val tinted = Bitmap.createBitmap(straightened.width, straightened.height, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(tinted)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(
                    android.graphics.ColorMatrix(ImageEditorEngine.buildColorMatrixValues(editState)),
                )
            }
            c.drawBitmap(straightened, 0f, 0f, p)
            if (straightened !== base && !straightened.isRecycled) {
                straightened.recycle()
            }
            val pixelated = ImageEditorEngine.createMosaicBitmap(tinted, blockDivisor = 34)
            if (!tinted.isRecycled) tinted.recycle()
            pixelated
        }
        mosaicPreviewBitmap = nextMosaic
    }

    DisposableEffect(item.id, item.contentUri) {
        onDispose {
            mosaicPreviewBitmap = null
        }
    }

    val liveColorFilter = remember(
        editState.brightness,
        editState.contrast,
        editState.saturation,
        editState.warmth,
        editState.filter,
    ) {
        ColorFilter.colorMatrix(ColorMatrix(ImageEditorEngine.buildColorMatrixValues(editState)))
    }

    val metrics = rememberGalleryAdaptiveMetrics()
    val safeTopInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val safeBottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    val topButtonSize = if (metrics.isNarrowPhone) 40.dp else 44.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(safeTopInsets),
    ) {
        // Editor Top Bar
        val saveEnabled = sourceBitmap != null && !isSaving && editState.hasChanges
        val saveContainerColor by animateColorAsState(
            targetValue = if (saveEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f),
            label = "editorSaveBg",
        )
        val saveContentColor by animateColorAsState(
            targetValue = if (saveEnabled) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            },
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f),
            label = "editorSaveFg",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (metrics.isNarrowPhone) 10.dp else 12.dp,
                    vertical = if (metrics.isShortScreen) 6.dp else 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveIconButton(
                onClick = ::handleExitAttempt,
                enabled = !isSaving,
                contentColor = MaterialTheme.colorScheme.onSurface,
                size = topButtonSize,
                pressedScale = 0.88f,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cancel),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.editor_title),
                style = if (metrics.isCompactControls) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.titleLarge
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(4.dp))
            ExpressiveIconButton(
                onClick = ::performUndo,
                enabled = undoStack.isNotEmpty() && !isSaving,
                contentColor = MaterialTheme.colorScheme.onSurface,
                size = 38.dp,
                pressedScale = 0.88f,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Undo,
                    contentDescription = stringResource(R.string.editor_undo),
                    modifier = Modifier.size(20.dp),
                )
            }
            ExpressiveIconButton(
                onClick = ::performRedo,
                enabled = redoStack.isNotEmpty() && !isSaving,
                contentColor = MaterialTheme.colorScheme.onSurface,
                size = 38.dp,
                pressedScale = 0.88f,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Redo,
                    contentDescription = stringResource(R.string.editor_redo),
                    modifier = Modifier.size(20.dp),
                )
            }
            AnimatedVisibility(
                visible = editState.hasChanges,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.86f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
                ),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.86f, animationSpec = tween(120)),
            ) {
                ExpressiveIconButton(
                    onClick = { commitEditState(EditState()) },
                    enabled = !isSaving,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    size = 38.dp,
                    pressedScale = 0.88f,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.reset),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(if (metrics.isNarrowPhone) 6.dp else 8.dp))
            ExpressivePressSurface(
                onClick = {
                    if (!saveEnabled) return@ExpressivePressSurface
                    if (canOverwriteOriginal) {
                        showSaveChoiceDialog = true
                    } else {
                        executeSave(overwrite = false)
                    }
                },
                enabled = saveEnabled,
                shape = CircleShape,
                color = saveContainerColor,
                contentColor = saveContentColor,
                pressedScale = 0.93f,
                modifier = Modifier.height(40.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(
                        horizontal = if (metrics.isCompactControls) 13.dp else 18.dp,
                    ),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = saveContentColor,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.saving),
                            style = if (metrics.isCompactControls) {
                                MaterialTheme.typography.labelMedium
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (canOverwriteOriginal) R.string.editor_save else R.string.save_copy,
                            ),
                            style = if (metrics.isCompactControls) {
                                MaterialTheme.typography.labelMedium
                            } else {
                                MaterialTheme.typography.labelLarge
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Main Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(
                    horizontal = metrics.horizontalPadding,
                    vertical = if (metrics.isShortScreen) 4.dp else 8.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val preview = transformedPreview
            if (preview != null && !preview.isRecycled) {
                val displayBitmap = if (isComparingOriginal && sourceBitmap != null && !sourceBitmap!!.isRecycled) {
                    sourceBitmap!!
                } else {
                    preview
                }
                EditorPreviewStage(
                    bitmap = displayBitmap,
                    mosaicBitmap = if (isComparingOriginal) null else mosaicPreviewBitmap,
                    straightenDegrees = if (isComparingOriginal) 0f else editState.straightenDegrees,
                    colorFilter = if (isComparingOriginal) null else liveColorFilter,
                    interactiveCrop = activeTab == EditorTab.TRANSFORM && !isComparingOriginal,
                    interactiveBrush = activeTab == EditorTab.BRUSH && !isComparingOriginal,
                    showCropOverlay = !isComparingOriginal,
                    cropRect = editState.cropRect,
                    aspectRatioPreset = editState.aspectRatio,
                    brushStrokes = if (isComparingOriginal) emptyList() else editState.brushStrokes,
                    activeBrushMode = activeBrushMode,
                    activeDoodleColor = activeDoodleColor,
                    activeBrushWidth = activeBrushWidth,
                    onCropDragStart = ::beginGestureEdit,
                    onCropDragEnd = ::finishGestureEdit,
                    onCropRectChange = { updated ->
                        editState = editState.copy(cropRect = updated)
                    },
                    onStrokeCommit = { stroke ->
                        commitEditState(editState.copy(brushStrokes = editState.brushStrokes + stroke))
                    },
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = isComparingOriginal,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_original_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = editState.hasChanges && !isSaving,
                    enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.88f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isComparingOriginal) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Black.copy(alpha = 0.62f)
                        },
                        contentColor = if (isComparingOriginal) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color.White
                        },
                        modifier = Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isComparingOriginal = true
                                try {
                                    waitForUpOrCancellation()
                                } finally {
                                    isComparingOriginal = false
                                }
                            }
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Compare,
                                contentDescription = stringResource(R.string.editor_compare),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.editor_compare),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            } else if (loadFailed) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = stringResource(R.string.msg_load_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                CircularProgressIndicator()
            }
        }

        // Expressive Bottom Tool Deck
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(safeBottomInsets),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(
                            top = if (metrics.isShortScreen) 10.dp else 16.dp,
                            bottom = if (metrics.isShortScreen) 8.dp else 14.dp,
                        ),
                ) {
                    // Active tool controls area with directional MD3E spring transitions
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f),
                                initialOffsetX = { (it * 0.14f * direction).roundToInt() },
                            ) + fadeIn(tween(190)) + scaleIn(
                                initialScale = 0.975f,
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f),
                            )) togetherWith (slideOutHorizontally(
                                animationSpec = tween(140),
                                targetOffsetX = { (-it * 0.10f * direction).roundToInt() },
                            ) + fadeOut(tween(110)))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (metrics.isShortScreen) 130.dp else 160.dp),
                        contentAlignment = Alignment.Center,
                        label = "editorToolDeck",
                    ) { currentTab ->
                        when (currentTab) {
                            EditorTab.TRANSFORM -> {
                                val bmp = transformedPreview
                                val imgAspect = if (bmp != null && bmp.height > 0) {
                                    bmp.width.toFloat() / bmp.height.toFloat()
                                } else {
                                    1f
                                }
                                TransformControls(
                                    selectedRatio = editState.aspectRatio,
                                    straightenDegrees = editState.straightenDegrees,
                                    compactVertical = metrics.isShortScreen,
                                    narrowWidth = metrics.isNarrowPhone,
                                    onRotateLeft = {
                                        commitEditState(
                                            editState.copy(
                                                rotationDegrees = (editState.rotationDegrees - 90 + 360) % 360,
                                                flipHorizontal = editState.flipVertical,
                                                flipVertical = editState.flipHorizontal,
                                                cropRect = NormalizedCropRect(),
                                                aspectRatio = AspectRatioPreset.FREE,
                                                brushStrokes = transformStrokesRotateCcw(editState.brushStrokes),
                                            ),
                                        )
                                    },
                                    onRotateRight = {
                                        commitEditState(
                                            editState.copy(
                                                rotationDegrees = (editState.rotationDegrees + 90) % 360,
                                                flipHorizontal = editState.flipVertical,
                                                flipVertical = editState.flipHorizontal,
                                                cropRect = NormalizedCropRect(),
                                                aspectRatio = AspectRatioPreset.FREE,
                                                brushStrokes = transformStrokesRotateCw(editState.brushStrokes),
                                            ),
                                        )
                                    },
                                    onFlipHorizontal = {
                                        val c = editState.cropRect
                                        commitEditState(
                                            editState.copy(
                                                flipHorizontal = !editState.flipHorizontal,
                                                cropRect = NormalizedCropRect(
                                                    left = (1f - c.right).coerceIn(0f, 1f),
                                                    top = c.top,
                                                    right = (1f - c.left).coerceIn(0f, 1f),
                                                    bottom = c.bottom,
                                                ),
                                                brushStrokes = transformStrokesFlipH(editState.brushStrokes),
                                            ),
                                        )
                                    },
                                    onFlipVertical = {
                                        val c = editState.cropRect
                                        commitEditState(
                                            editState.copy(
                                                flipVertical = !editState.flipVertical,
                                                cropRect = NormalizedCropRect(
                                                    left = c.left,
                                                    top = (1f - c.bottom).coerceIn(0f, 1f),
                                                    right = c.right,
                                                    bottom = (1f - c.top).coerceIn(0f, 1f),
                                                ),
                                                brushStrokes = transformStrokesFlipV(editState.brushStrokes),
                                            ),
                                        )
                                    },
                                    onStraightenChange = { deg ->
                                        beginGestureEdit()
                                        editState = editState.copy(straightenDegrees = deg)
                                    },
                                    onStraightenChangeFinished = ::finishGestureEdit,
                                    onResetStraighten = {
                                        commitEditState(editState.copy(straightenDegrees = 0f))
                                    },
                                    onSelectAspectRatio = { preset ->
                                        val targetRatio = if (preset == AspectRatioPreset.ORIGINAL) imgAspect else preset.ratio
                                        val newRect = computeCenteredCropRect(imgAspect, targetRatio)
                                        commitEditState(
                                            editState.copy(
                                                aspectRatio = preset,
                                                cropRect = newRect,
                                            ),
                                        )
                                    },
                                )
                            }

                            EditorTab.ADJUST -> {
                                AdjustControls(
                                    editState = editState,
                                    activeProperty = activeAdjust,
                                    compactVertical = metrics.isShortScreen,
                                    narrowWidth = metrics.isNarrowPhone,
                                    onSelectProperty = { activeAdjust = it },
                                    onEditStateChange = {
                                        beginGestureEdit()
                                        editState = it
                                    },
                                    onEditStateChangeFinished = ::finishGestureEdit,
                                )
                            }

                            EditorTab.FILTERS -> {
                                FiltersStrip(
                                    thumbnail = filterThumbBitmap,
                                    selectedFilter = editState.filter,
                                    compactVertical = metrics.isShortScreen,
                                    onSelectFilter = { preset ->
                                        commitEditState(editState.copy(filter = preset))
                                    },
                                )
                            }

                            EditorTab.BRUSH -> {
                                BrushControls(
                                    brushMode = activeBrushMode,
                                    selectedColorArgb = activeDoodleColor,
                                    widthFraction = activeBrushWidth,
                                    hasStrokes = editState.brushStrokes.isNotEmpty(),
                                    compactVertical = metrics.isShortScreen,
                                    narrowWidth = metrics.isNarrowPhone,
                                    onSelectMode = { activeBrushMode = it },
                                    onSelectColor = { activeDoodleColor = it },
                                    onWidthChange = { activeBrushWidth = it },
                                    onClearStrokes = {
                                        if (editState.brushStrokes.isNotEmpty()) {
                                            commitEditState(editState.copy(brushStrokes = emptyList()))
                                        }
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (metrics.isShortScreen) 6.dp else 8.dp))

                    // Expressive 4-Tab Pill Switcher (scrollable so zero labels truncate on narrow phones)
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = if (metrics.isNarrowPhone) 12.dp else 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (metrics.isNarrowPhone) 6.dp else 8.dp),
                        ) {
                            EditorTabPill(
                                selected = activeTab == EditorTab.TRANSFORM,
                                icon = Icons.Rounded.Crop,
                                label = stringResource(R.string.editor_tab_transform),
                                compact = metrics.isCompactControls,
                                compactVertical = metrics.isShortScreen,
                                onClick = { activeTab = EditorTab.TRANSFORM },
                            )
                            EditorTabPill(
                                selected = activeTab == EditorTab.ADJUST,
                                icon = Icons.Rounded.Tune,
                                label = stringResource(R.string.editor_tab_adjust),
                                compact = metrics.isCompactControls,
                                compactVertical = metrics.isShortScreen,
                                onClick = { activeTab = EditorTab.ADJUST },
                            )
                            EditorTabPill(
                                selected = activeTab == EditorTab.FILTERS,
                                icon = Icons.Rounded.AutoAwesome,
                                label = stringResource(R.string.editor_tab_filters),
                                compact = metrics.isCompactControls,
                                compactVertical = metrics.isShortScreen,
                                onClick = { activeTab = EditorTab.FILTERS },
                            )
                            EditorTabPill(
                                selected = activeTab == EditorTab.BRUSH,
                                icon = Icons.Rounded.Brush,
                                label = stringResource(R.string.editor_tab_brush),
                                compact = metrics.isCompactControls,
                                compactVertical = metrics.isShortScreen,
                                onClick = { activeTab = EditorTab.BRUSH },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveChoiceDialog) {
        val dialogHaptic = LocalHapticFeedback.current
        AlertDialog(
            onDismissRequest = { showSaveChoiceDialog = false },
            modifier = Modifier.widthIn(max = 560.dp),
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.editor_save_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressivePressSurface(
                        onClick = {
                            dialogHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSaveChoiceDialog = false
                            executeSave(overwrite = false)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_save_copy),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                    ExpressivePressSurface(
                        onClick = {
                            dialogHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSaveChoiceDialog = false
                            executeSave(overwrite = true)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_save_overwrite),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSaveChoiceDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showDiscardDialog) {
        val dialogHaptic = LocalHapticFeedback.current
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            modifier = Modifier.widthIn(max = 560.dp),
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDiscardDialog = false
                        onCancel()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.editor_discard_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dialogHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDiscardDialog = false
                    },
                ) {
                    Text(stringResource(R.string.editor_keep_editing))
                }
            },
        )
    }
}

@Composable
private fun EditorPreviewStage(
    bitmap: Bitmap,
    mosaicBitmap: Bitmap?,
    straightenDegrees: Float,
    colorFilter: ColorFilter?,
    interactiveCrop: Boolean,
    interactiveBrush: Boolean,
    showCropOverlay: Boolean,
    cropRect: NormalizedCropRect,
    aspectRatioPreset: AspectRatioPreset,
    brushStrokes: List<EditStroke>,
    activeBrushMode: BrushMode,
    activeDoodleColor: Int,
    activeBrushWidth: Float,
    onCropDragStart: () -> Unit,
    onCropDragEnd: () -> Unit,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    onStrokeCommit: (EditStroke) -> Unit,
) {
    val density = LocalDensity.current
    val handleThresholdPx = remember(density) { with(density) { 32.dp.toPx() } }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    val currentCropState = remember { mutableStateOf(cropRect) }
    if (activeHandle == CropDragHandle.NONE && currentCropState.value != cropRect) {
        currentCropState.value = cropRect
    }
    var inProgressStroke by remember { mutableStateOf<EditStroke?>(null) }

    val latestOnCropRectChange by rememberUpdatedState(onCropRectChange)
    val latestOnCropDragStart by rememberUpdatedState(onCropDragStart)
    val latestOnCropDragEnd by rememberUpdatedState(onCropDragEnd)
    val latestOnStrokeCommit by rememberUpdatedState(onStrokeCommit)
    val latestBrushMode by rememberUpdatedState(activeBrushMode)
    val latestDoodleColor by rememberUpdatedState(activeDoodleColor)
    val latestBrushWidth by rememberUpdatedState(activeBrushWidth)

    val imageBounds = remember(boxSize, bitmap.width, bitmap.height) {
        computeFitImageRect(
            containerW = boxSize.width.toFloat(),
            containerH = boxSize.height.toFloat(),
            bitmapW = bitmap.width.toFloat(),
            bitmapH = bitmap.height.toFloat(),
        )
    }
    val straightenScale = remember(bitmap.width, bitmap.height, straightenDegrees) {
        ImageEditorEngine.computeStraightenScale(bitmap.width, bitmap.height, straightenDegrees)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center,
    ) {
        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        val fittedW = with(density) { imageBounds.width.toDp() }
        val fittedH = with(density) { imageBounds.height.toDp() }
        val imgModifier = if (imageBounds.width > 1f && imageBounds.height > 1f) {
            Modifier
                .size(fittedW, fittedH)
                .graphicsLayer { clip = true }
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            modifier = imgModifier,
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = straightenDegrees
                        scaleX = straightenScale
                        scaleY = straightenScale
                    },
            )
        }

        // Live Mosaic & Doodle strokes overlay
        val allVisibleStrokes = if (inProgressStroke != null) {
            brushStrokes + inProgressStroke!!
        } else {
            brushStrokes
        }
        if ((allVisibleStrokes.isNotEmpty() || interactiveBrush) &&
            imageBounds.width > 10f &&
            imageBounds.height > 10f
        ) {
            val brushCanvasModifier = if (interactiveBrush) {
                Modifier
                    .fillMaxSize()
                    .pointerInput(imageBounds) {
                        detectDragGestures(
                            onDragStart = { start ->
                                if (start.x !in imageBounds.left..imageBounds.right ||
                                    start.y !in imageBounds.top..imageBounds.bottom
                                ) {
                                    inProgressStroke = null
                                    return@detectDragGestures
                                }
                                val nx = ((start.x - imageBounds.left) / imageBounds.width).coerceIn(0f, 1f)
                                val ny = ((start.y - imageBounds.top) / imageBounds.height).coerceIn(0f, 1f)
                                inProgressStroke = EditStroke(
                                    mode = latestBrushMode,
                                    points = listOf(NormalizedPoint(nx, ny)),
                                    colorArgb = latestDoodleColor,
                                    widthFraction = latestBrushWidth,
                                )
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val current = inProgressStroke ?: return@detectDragGestures
                                val pos = change.position
                                val nx = ((pos.x - imageBounds.left) / imageBounds.width).coerceIn(0f, 1f)
                                val ny = ((pos.y - imageBounds.top) / imageBounds.height).coerceIn(0f, 1f)
                                val last = current.points.lastOrNull()
                                if (last == null || hypot(nx - last.x, ny - last.y) >= 0.004f) {
                                    inProgressStroke = current.copy(
                                        points = current.points + NormalizedPoint(nx, ny),
                                    )
                                }
                            },
                            onDragEnd = {
                                val done = inProgressStroke
                                inProgressStroke = null
                                if (done != null && done.points.isNotEmpty()) {
                                    latestOnStrokeCommit(done)
                                }
                            },
                            onDragCancel = {
                                val done = inProgressStroke
                                inProgressStroke = null
                                if (done != null && done.points.isNotEmpty()) {
                                    latestOnStrokeCommit(done)
                                }
                            },
                        )
                    }
            } else {
                Modifier.fillMaxSize()
            }

            Canvas(modifier = brushCanvasModifier) {
                if (allVisibleStrokes.isEmpty()) return@Canvas
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    val saveCount = nc.save()
                    nc.clipRect(imageBounds.left, imageBounds.top, imageBounds.right, imageBounds.bottom)
                    nc.translate(imageBounds.left, imageBounds.top)
                    val scaleX = imageBounds.width / bitmap.width.toFloat().coerceAtLeast(1f)
                    val scaleY = imageBounds.height / bitmap.height.toFloat().coerceAtLeast(1f)
                    nc.scale(scaleX, scaleY)
                    ImageEditorEngine.drawBrushStrokes(
                        canvas = nc,
                        baseBitmap = bitmap,
                        strokes = allVisibleStrokes,
                        cachedMosaic = mosaicBitmap,
                    )
                    nc.restoreToCount(saveCount)
                }
            }
        }

        val showAnyCropMask = showCropOverlay &&
            (interactiveCrop || !cropRect.isFull) &&
            imageBounds.width > 10f &&
            imageBounds.height > 10f
        if (showAnyCropMask) {
            val primaryColor = MaterialTheme.colorScheme.primary
            val currentCrop = currentCropState.value
            val canvasModifier = if (interactiveCrop) {
                Modifier
                    .fillMaxSize()
                    .pointerInput(imageBounds, aspectRatioPreset, handleThresholdPx) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activeHandle = detectCropHandle(
                                    touch = start,
                                    bounds = imageBounds,
                                    crop = currentCropState.value,
                                    threshold = handleThresholdPx,
                                    allowEdgeHandles = aspectRatioPreset == AspectRatioPreset.FREE,
                                )
                                if (activeHandle != CropDragHandle.NONE) {
                                    latestOnCropDragStart()
                                }
                            },
                            onDragEnd = {
                                if (activeHandle != CropDragHandle.NONE) {
                                    latestOnCropDragEnd()
                                }
                                activeHandle = CropDragHandle.NONE
                            },
                            onDragCancel = {
                                if (activeHandle != CropDragHandle.NONE) {
                                    latestOnCropDragEnd()
                                }
                                activeHandle = CropDragHandle.NONE
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                                val dx = dragAmount.x / imageBounds.width
                                val dy = dragAmount.y / imageBounds.height
                                val imgAspect = imageBounds.width / imageBounds.height
                                val effectiveLockedRatio = if (aspectRatioPreset == AspectRatioPreset.ORIGINAL) {
                                    imgAspect
                                } else {
                                    aspectRatioPreset.ratio
                                }
                                val updated = applyCropDrag(
                                    rect = currentCropState.value,
                                    handle = activeHandle,
                                    dx = dx,
                                    dy = dy,
                                    imgAspect = imgAspect,
                                    lockedRatio = effectiveLockedRatio,
                                )
                                currentCropState.value = updated
                                latestOnCropRectChange(updated)
                            },
                        )
                    }
            } else {
                Modifier.fillMaxSize()
            }

            Canvas(modifier = canvasModifier) {
                val cropLeft = imageBounds.left + currentCrop.left * imageBounds.width
                val cropTop = imageBounds.top + currentCrop.top * imageBounds.height
                val cropRight = imageBounds.left + currentCrop.right * imageBounds.width
                val cropBottom = imageBounds.top + currentCrop.bottom * imageBounds.height
                val cropW = (cropRight - cropLeft).coerceAtLeast(1f)
                val cropH = (cropBottom - cropTop).coerceAtLeast(1f)

                val scrim = Color.Black.copy(alpha = if (interactiveCrop) 0.54f else 0.72f)
                // Outside dim scrim (4 rectangles around crop window)
                drawRect(
                    color = scrim,
                    topLeft = Offset(imageBounds.left, imageBounds.top),
                    size = Size(imageBounds.width, (cropTop - imageBounds.top).coerceAtLeast(0f)),
                )
                drawRect(
                    color = scrim,
                    topLeft = Offset(imageBounds.left, cropBottom),
                    size = Size(imageBounds.width, (imageBounds.bottom - cropBottom).coerceAtLeast(0f)),
                )
                drawRect(
                    color = scrim,
                    topLeft = Offset(imageBounds.left, cropTop),
                    size = Size((cropLeft - imageBounds.left).coerceAtLeast(0f), cropH),
                )
                drawRect(
                    color = scrim,
                    topLeft = Offset(cropRight, cropTop),
                    size = Size((imageBounds.right - cropRight).coerceAtLeast(0f), cropH),
                )

                // Crop border
                drawRect(
                    color = Color.White.copy(alpha = if (interactiveCrop) 1f else 0.6f),
                    topLeft = Offset(cropLeft, cropTop),
                    size = Size(cropW, cropH),
                    style = Stroke(width = if (interactiveCrop) 3f else 2f),
                )

                if (interactiveCrop) {
                    // Rule of thirds lines
                    val gridColor = Color.White.copy(alpha = 0.45f)
                    for (i in 1..2) {
                        val x = cropLeft + cropW * (i / 3f)
                        val y = cropTop + cropH * (i / 3f)
                        drawLine(gridColor, Offset(x, cropTop), Offset(x, cropBottom), strokeWidth = 1.5f)
                        drawLine(gridColor, Offset(cropLeft, y), Offset(cropRight, y), strokeWidth = 1.5f)
                    }

                    // Expressive corner handles
                    val arm = min(38f, min(cropW, cropH) / 3f)
                    val stroke = 9f
                    // Top-Left
                    drawLine(primaryColor, Offset(cropLeft, cropTop), Offset(cropLeft + arm, cropTop), stroke)
                    drawLine(primaryColor, Offset(cropLeft, cropTop), Offset(cropLeft, cropTop + arm), stroke)
                    // Top-Right
                    drawLine(primaryColor, Offset(cropRight, cropTop), Offset(cropRight - arm, cropTop), stroke)
                    drawLine(primaryColor, Offset(cropRight, cropTop), Offset(cropRight, cropTop + arm), stroke)
                    // Bottom-Left
                    drawLine(primaryColor, Offset(cropLeft, cropBottom), Offset(cropLeft + arm, cropBottom), stroke)
                    drawLine(primaryColor, Offset(cropLeft, cropBottom), Offset(cropLeft, cropBottom - arm), stroke)
                    // Bottom-Right
                    drawLine(primaryColor, Offset(cropRight, cropBottom), Offset(cropRight - arm, cropBottom), stroke)
                    drawLine(primaryColor, Offset(cropRight, cropBottom), Offset(cropRight, cropBottom - arm), stroke)

                    // Edge midpoint handles when in Free aspect mode
                    if (aspectRatioPreset == AspectRatioPreset.FREE) {
                        val edgeBar = min(32f, min(cropW, cropH) / 4f)
                        val midX = (cropLeft + cropRight) / 2f
                        val midY = (cropTop + cropBottom) / 2f
                        drawLine(primaryColor, Offset(midX - edgeBar / 2f, cropTop), Offset(midX + edgeBar / 2f, cropTop), 7f)
                        drawLine(primaryColor, Offset(midX - edgeBar / 2f, cropBottom), Offset(midX + edgeBar / 2f, cropBottom), 7f)
                        drawLine(primaryColor, Offset(cropLeft, midY - edgeBar / 2f), Offset(cropLeft, midY + edgeBar / 2f), 7f)
                        drawLine(primaryColor, Offset(cropRight, midY - edgeBar / 2f), Offset(cropRight, midY + edgeBar / 2f), 7f)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransformControls(
    selectedRatio: AspectRatioPreset,
    straightenDegrees: Float,
    compactVertical: Boolean,
    narrowWidth: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onStraightenChangeFinished: () -> Unit,
    onResetStraighten: () -> Unit,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit,
) {
    val horizPad = if (narrowWidth) 12.dp else 20.dp
    val haptic = LocalHapticFeedback.current
    var wasSnappedZero by remember { mutableStateOf(abs(straightenDegrees) < 0.1f) }
    val roundedDeg = straightenDegrees.roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compactVertical) 4.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizPad),
            horizontalArrangement = Arrangement.spacedBy(if (narrowWidth) 2.dp else 6.dp),
        ) {
            TransformActionButton(
                icon = Icons.Rounded.RotateLeft,
                label = stringResource(R.string.editor_rotate_left),
                compactVertical = true,
                onClick = onRotateLeft,
                modifier = Modifier.weight(1f),
            )
            TransformActionButton(
                icon = Icons.Rounded.RotateRight,
                label = stringResource(R.string.editor_rotate_right),
                compactVertical = true,
                onClick = onRotateRight,
                modifier = Modifier.weight(1f),
            )
            TransformActionButton(
                icon = Icons.Rounded.Flip,
                label = stringResource(R.string.editor_flip_h),
                compactVertical = true,
                onClick = onFlipHorizontal,
                modifier = Modifier.weight(1f),
            )
            TransformActionButton(
                icon = Icons.Rounded.Flip,
                label = stringResource(R.string.editor_flip_v),
                iconRotation = 90f,
                compactVertical = true,
                onClick = onFlipVertical,
                modifier = Modifier.weight(1f),
            )
        }

        // Straighten dial (-45..+45 deg)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Straighten,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.editor_straighten),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = straightenDegrees,
                onValueChange = { raw ->
                    val snapped = if (abs(raw) < 0.9f) 0f else raw
                    val isZero = snapped == 0f
                    if (isZero && !wasSnappedZero) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    wasSnappedZero = isZero
                    onStraightenChange(snapped)
                },
                onValueChangeFinished = onStraightenChangeFinished,
                valueRange = -45f..45f,
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            ExpressivePressSurface(
                onClick = { if (abs(straightenDegrees) > 0.05f) onResetStraighten() },
                shape = CircleShape,
                color = if (abs(straightenDegrees) > 0.05f) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (abs(straightenDegrees) > 0.05f) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                pressedScale = 0.92f,
            ) {
                Text(
                    text = if (roundedDeg > 0) "+${roundedDeg}°" else "${roundedDeg}°",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = horizPad),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AspectRatioPreset.entries) { preset ->
                ExpressiveEditorChip(
                    selected = selectedRatio == preset,
                    label = stringResource(preset.labelRes),
                    compactVertical = true,
                    onClick = { onSelectAspectRatio(preset) },
                )
            }
        }
    }
}

@Composable
private fun BrushControls(
    brushMode: BrushMode,
    selectedColorArgb: Int,
    widthFraction: Float,
    hasStrokes: Boolean,
    compactVertical: Boolean,
    narrowWidth: Boolean,
    onSelectMode: (BrushMode) -> Unit,
    onSelectColor: (Int) -> Unit,
    onWidthChange: (Float) -> Unit,
    onClearStrokes: () -> Unit,
) {
    val horizPad = if (narrowWidth) 12.dp else 20.dp
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizPad),
        verticalArrangement = Arrangement.spacedBy(if (compactVertical) 8.dp else 12.dp),
    ) {
        // Row 1: Mosaic / Doodle mode switcher + Clear button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressiveEditorChip(
                selected = brushMode == BrushMode.MOSAIC,
                leadingIcon = Icons.Rounded.BlurOn,
                label = stringResource(R.string.editor_brush_mosaic),
                compactVertical = compactVertical,
                onClick = { onSelectMode(BrushMode.MOSAIC) },
            )
            ExpressiveEditorChip(
                selected = brushMode == BrushMode.DOODLE,
                leadingIcon = Icons.Rounded.Brush,
                label = stringResource(R.string.editor_brush_doodle),
                compactVertical = compactVertical,
                onClick = { onSelectMode(BrushMode.DOODLE) },
            )
            Spacer(modifier = Modifier.weight(1f))
            ExpressivePressSurface(
                onClick = onClearStrokes,
                enabled = hasStrokes,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (hasStrokes) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                },
                pressedScale = 0.92f,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.editor_brush_clear),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Row 2: Stroke width slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.editor_brush_size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = widthFraction,
                onValueChange = onWidthChange,
                valueRange = 0.016f..0.090f,
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            val previewDotSize = (8f + ((widthFraction - 0.016f) / 0.074f) * 16f).dp
            Box(
                modifier = Modifier.size(26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (brushMode == BrushMode.DOODLE) {
                        Color(selectedColorArgb)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier
                        .size(previewDotSize)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        ),
                ) {}
            }
        }

        // Row 3: 5 crisp Doodle color swatches when in Doodle mode
        if (brushMode == BrushMode.DOODLE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DOODLE_COLORS.forEach { argb ->
                    val isSelected = selectedColorArgb == argb
                    val swatchScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.18f else 1f,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
                        label = "doodleColorScale",
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer {
                                scaleX = swatchScale
                                scaleY = swatchScale
                            }
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (isSelected) 3.dp else 1.5.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                },
                                shape = CircleShape,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectColor(argb)
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveEditorChip(
    selected: Boolean,
    label: String,
    compactVertical: Boolean = false,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
        label = "editorChipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
        label = "editorChipFg",
    )

    ExpressivePressSurface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        pressedScale = 0.93f,
        modifier = Modifier.height(if (compactVertical) 32.dp else 36.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (compactVertical) 12.dp else 14.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransformActionButton(
    icon: ImageVector,
    label: String,
    iconRotation: Float = 0f,
    compactVertical: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val circleSize = if (compactVertical) 38.dp else 44.dp

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 580f),
        label = "transformBtnScale",
    )
    val circleCorner by animateDpAsState(
        targetValue = if (isPressed) 12.dp else (circleSize / 2),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 560f,
        ),
        label = "transformBtnCorner",
    )
    val safeCorner = circleCorner.coerceAtLeast(0.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 4.dp, vertical = if (compactVertical) 2.dp else 4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(safeCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(circleSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(if (compactVertical) 20.dp else 22.dp)
                        .rotate(iconRotation),
                )
            }
        }
        Spacer(modifier = Modifier.height(if (compactVertical) 2.dp else 4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AdjustControls(
    editState: EditState,
    activeProperty: AdjustProperty,
    compactVertical: Boolean,
    narrowWidth: Boolean,
    onSelectProperty: (AdjustProperty) -> Unit,
    onEditStateChange: (EditState) -> Unit,
    onEditStateChangeFinished: () -> Unit,
) {
    val (value, range, displayPercent) = when (activeProperty) {
        AdjustProperty.BRIGHTNESS -> Triple(
            editState.brightness,
            -1f..1f,
            (editState.brightness * 100f).roundToInt(),
        )
        AdjustProperty.CONTRAST -> Triple(
            editState.contrast,
            0.5f..1.5f,
            ((editState.contrast - 1f) * 100f).roundToInt(),
        )
        AdjustProperty.SATURATION -> Triple(
            editState.saturation,
            0f..2f,
            ((editState.saturation - 1f) * 100f).roundToInt(),
        )
        AdjustProperty.WARMTH -> Triple(
            editState.warmth,
            -1f..1f,
            (editState.warmth * 100f).roundToInt(),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (narrowWidth) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactVertical) 4.dp else 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Slider(
                value = value,
                onValueChange = { v ->
                    onEditStateChange(
                        when (activeProperty) {
                            AdjustProperty.BRIGHTNESS -> editState.copy(brightness = v)
                            AdjustProperty.CONTRAST -> editState.copy(contrast = v)
                            AdjustProperty.SATURATION -> editState.copy(saturation = v)
                            AdjustProperty.WARMTH -> editState.copy(warmth = v)
                        },
                    )
                },
                onValueChangeFinished = onEditStateChangeFinished,
                valueRange = range,
                modifier = Modifier
                    .weight(1f)
                    .height(if (compactVertical) 36.dp else 44.dp),
            )
            Spacer(modifier = Modifier.width(if (narrowWidth) 8.dp else 12.dp))
            Text(
                text = if (displayPercent > 0) "+$displayPercent" else "$displayPercent",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(42.dp),
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ExpressiveEditorChip(
                    selected = activeProperty == AdjustProperty.BRIGHTNESS,
                    leadingIcon = Icons.Rounded.Brightness6,
                    label = stringResource(R.string.editor_brightness),
                    compactVertical = compactVertical,
                    onClick = { onSelectProperty(AdjustProperty.BRIGHTNESS) },
                )
            }
            item {
                ExpressiveEditorChip(
                    selected = activeProperty == AdjustProperty.CONTRAST,
                    leadingIcon = Icons.Rounded.Contrast,
                    label = stringResource(R.string.editor_contrast),
                    compactVertical = compactVertical,
                    onClick = { onSelectProperty(AdjustProperty.CONTRAST) },
                )
            }
            item {
                ExpressiveEditorChip(
                    selected = activeProperty == AdjustProperty.SATURATION,
                    leadingIcon = Icons.Rounded.Palette,
                    label = stringResource(R.string.editor_saturation),
                    compactVertical = compactVertical,
                    onClick = { onSelectProperty(AdjustProperty.SATURATION) },
                )
            }
            item {
                ExpressiveEditorChip(
                    selected = activeProperty == AdjustProperty.WARMTH,
                    leadingIcon = Icons.Rounded.WbSunny,
                    label = stringResource(R.string.editor_warmth),
                    compactVertical = compactVertical,
                    onClick = { onSelectProperty(AdjustProperty.WARMTH) },
                )
            }
        }
    }
}

@Composable
private fun FiltersStrip(
    thumbnail: Bitmap?,
    selectedFilter: FilterPreset,
    compactVertical: Boolean,
    onSelectFilter: (FilterPreset) -> Unit,
) {
    val thumbImage = remember(thumbnail) {
        thumbnail?.takeIf { !it.isRecycled }?.asImageBitmap()
    }
    val haptic = LocalHapticFeedback.current
    val thumbSize = if (compactVertical) 54.dp else 72.dp
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compactVertical) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(FilterPreset.entries) { preset ->
            val isSelected = selectedFilter == preset
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val cardScale by animateFloatAsState(
                targetValue = when {
                    isPressed -> 0.92f
                    isSelected -> 1.04f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 540f),
                label = "filterCardScale",
            )
            val borderAlpha by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                label = "filterBorderAlpha",
            )
            val labelColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
                label = "filterLabelColor",
            )
            val matrix = remember(preset) {
                ColorFilter.colorMatrix(ColorMatrix(ImageEditorEngine.filterMatrixValues(preset)))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectFilter(preset)
                        },
                    )
                    .padding(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(RoundedCornerShape(if (compactVertical) 14.dp else 16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .then(
                            if (borderAlpha > 0.01f) {
                                Modifier.border(
                                    width = 3.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha.coerceIn(0f, 1f)),
                                    shape = RoundedCornerShape(if (compactVertical) 14.dp else 16.dp),
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (thumbImage != null) {
                        Image(
                            bitmap = thumbImage,
                            contentDescription = stringResource(preset.labelRes),
                            contentScale = ContentScale.Crop,
                            colorFilter = matrix,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(if (compactVertical) 4.dp else 6.dp))
                Text(
                    text = stringResource(preset.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EditorTabPill(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    compact: Boolean,
    compactVertical: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
        label = "editorTabBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
        label = "editorTabFg",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "editorTabIconScale",
    )

    ExpressivePressSurface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        pressedScale = 0.93f,
        modifier = modifier.height(if (compactVertical) 38.dp else 44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (compact) 6.dp else 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier
                    .size(if (compact) 16.dp else 18.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun transformStrokesRotateCw(strokes: List<EditStroke>): List<EditStroke> {
    return strokes.map { s ->
        s.copy(points = s.points.map { p -> NormalizedPoint(x = (1f - p.y).coerceIn(0f, 1f), y = p.x.coerceIn(0f, 1f)) })
    }
}

private fun transformStrokesRotateCcw(strokes: List<EditStroke>): List<EditStroke> {
    return strokes.map { s ->
        s.copy(points = s.points.map { p -> NormalizedPoint(x = p.y.coerceIn(0f, 1f), y = (1f - p.x).coerceIn(0f, 1f)) })
    }
}

private fun transformStrokesFlipH(strokes: List<EditStroke>): List<EditStroke> {
    return strokes.map { s ->
        s.copy(points = s.points.map { p -> NormalizedPoint(x = (1f - p.x).coerceIn(0f, 1f), y = p.y) })
    }
}

private fun transformStrokesFlipV(strokes: List<EditStroke>): List<EditStroke> {
    return strokes.map { s ->
        s.copy(points = s.points.map { p -> NormalizedPoint(x = p.x, y = (1f - p.y).coerceIn(0f, 1f)) })
    }
}

private fun scaleForPreview(source: Bitmap, maxDim: Int): Bitmap {
    val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
        source.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        source
    }
    val longest = maxOf(safeSource.width, safeSource.height)
    if (longest <= maxDim) return safeSource
    val ratio = maxDim.toFloat() / longest.toFloat()
    val scaled = Bitmap.createScaledBitmap(
        safeSource,
        (safeSource.width * ratio).roundToInt().coerceAtLeast(1),
        (safeSource.height * ratio).roundToInt().coerceAtLeast(1),
        true,
    )
    if (safeSource !== source && safeSource !== scaled) {
        safeSource.recycle()
    }
    return scaled
}

private fun computeFitImageRect(
    containerW: Float,
    containerH: Float,
    bitmapW: Float,
    bitmapH: Float,
): Rect {
    if (containerW <= 0f || containerH <= 0f || bitmapW <= 0f || bitmapH <= 0f) {
        return Rect.Zero
    }
    val containerAspect = containerW / containerH
    val bitmapAspect = bitmapW / bitmapH
    val drawW: Float
    val drawH: Float
    if (bitmapAspect > containerAspect) {
        drawW = containerW
        drawH = containerW / bitmapAspect
    } else {
        drawH = containerH
        drawW = containerH * bitmapAspect
    }
    val left = (containerW - drawW) / 2f
    val top = (containerH - drawH) / 2f
    return Rect(left, top, left + drawW, top + drawH)
}

private fun computeCenteredCropRect(imgAspect: Float, targetRatio: Float?): NormalizedCropRect {
    if (targetRatio == null || imgAspect <= 0f) return NormalizedCropRect()
    val normRatio = targetRatio / imgAspect
    val w: Float
    val h: Float
    if (normRatio >= 1f) {
        w = 1f
        h = (1f / normRatio).coerceIn(0.15f, 1f)
    } else {
        h = 1f
        w = normRatio.coerceIn(0.15f, 1f)
    }
    val left = (1f - w) / 2f
    val top = (1f - h) / 2f
    return NormalizedCropRect(left, top, left + w, top + h)
}

private fun detectCropHandle(
    touch: Offset,
    bounds: Rect,
    crop: NormalizedCropRect,
    threshold: Float,
    allowEdgeHandles: Boolean,
): CropDragHandle {
    val left = bounds.left + crop.left * bounds.width
    val top = bounds.top + crop.top * bounds.height
    val right = bounds.left + crop.right * bounds.width
    val bottom = bounds.top + crop.bottom * bounds.height

    if (hypot(touch.x - left, touch.y - top) <= threshold) return CropDragHandle.TOP_LEFT
    if (hypot(touch.x - right, touch.y - top) <= threshold) return CropDragHandle.TOP_RIGHT
    if (hypot(touch.x - left, touch.y - bottom) <= threshold) return CropDragHandle.BOTTOM_LEFT
    if (hypot(touch.x - right, touch.y - bottom) <= threshold) return CropDragHandle.BOTTOM_RIGHT

    if (allowEdgeHandles) {
        val edgeThresh = threshold * 0.85f
        if (abs(touch.x - left) <= edgeThresh && touch.y in (top + edgeThresh)..(bottom - edgeThresh)) {
            return CropDragHandle.LEFT
        }
        if (abs(touch.x - right) <= edgeThresh && touch.y in (top + edgeThresh)..(bottom - edgeThresh)) {
            return CropDragHandle.RIGHT
        }
        if (abs(touch.y - top) <= edgeThresh && touch.x in (left + edgeThresh)..(right - edgeThresh)) {
            return CropDragHandle.TOP
        }
        if (abs(touch.y - bottom) <= edgeThresh && touch.x in (left + edgeThresh)..(right - edgeThresh)) {
            return CropDragHandle.BOTTOM
        }
    }

    if (touch.x in left..right && touch.y in top..bottom) return CropDragHandle.MOVE
    return CropDragHandle.NONE
}

private fun applyCropDrag(
    rect: NormalizedCropRect,
    handle: CropDragHandle,
    dx: Float,
    dy: Float,
    imgAspect: Float,
    lockedRatio: Float?,
): NormalizedCropRect {
    val minSize = 0.14f
    if (handle == CropDragHandle.MOVE) {
        val w = rect.right - rect.left
        val h = rect.bottom - rect.top
        val newLeft = (rect.left + dx).coerceIn(0f, 1f - w)
        val newTop = (rect.top + dy).coerceIn(0f, 1f - h)
        return NormalizedCropRect(newLeft, newTop, newLeft + w, newTop + h)
    }

    var l = rect.left
    var t = rect.top
    var r = rect.right
    var b = rect.bottom

    when (handle) {
        CropDragHandle.TOP_LEFT -> {
            l = (l + dx).coerceIn(0f, r - minSize)
            t = (t + dy).coerceIn(0f, b - minSize)
        }
        CropDragHandle.TOP_RIGHT -> {
            r = (r + dx).coerceIn(l + minSize, 1f)
            t = (t + dy).coerceIn(0f, b - minSize)
        }
        CropDragHandle.BOTTOM_LEFT -> {
            l = (l + dx).coerceIn(0f, r - minSize)
            b = (b + dy).coerceIn(t + minSize, 1f)
        }
        CropDragHandle.BOTTOM_RIGHT -> {
            r = (r + dx).coerceIn(l + minSize, 1f)
            b = (b + dy).coerceIn(t + minSize, 1f)
        }
        CropDragHandle.LEFT -> {
            l = (l + dx).coerceIn(0f, r - minSize)
        }
        CropDragHandle.RIGHT -> {
            r = (r + dx).coerceIn(l + minSize, 1f)
        }
        CropDragHandle.TOP -> {
            t = (t + dy).coerceIn(0f, b - minSize)
        }
        CropDragHandle.BOTTOM -> {
            b = (b + dy).coerceIn(t + minSize, 1f)
        }
        else -> return rect
    }

    if (lockedRatio != null && imgAspect > 0f) {
        val normRatio = lockedRatio / imgAspect
        val minW = maxOf(minSize, minSize * normRatio).coerceAtMost(1f)
        val minH = maxOf(minSize, minSize / normRatio).coerceAtMost(1f)

        val anchorX = if (handle == CropDragHandle.TOP_LEFT || handle == CropDragHandle.BOTTOM_LEFT) r else l
        val anchorY = if (handle == CropDragHandle.TOP_LEFT || handle == CropDragHandle.TOP_RIGHT) b else t

        val maxAvailW = if (handle == CropDragHandle.TOP_LEFT || handle == CropDragHandle.BOTTOM_LEFT) {
            anchorX
        } else {
            1f - anchorX
        }
        val maxAvailH = if (handle == CropDragHandle.TOP_LEFT || handle == CropDragHandle.TOP_RIGHT) {
            anchorY
        } else {
            1f - anchorY
        }
        val maxW = min(maxAvailW, maxAvailH * normRatio)

        var desiredW = if (abs(dx) >= abs(dy)) {
            (r - l)
        } else {
            (b - t) * normRatio
        }
        desiredW = desiredW.coerceIn(minW.coerceAtMost(maxW), maxW.coerceAtLeast(0.05f))
        val desiredH = (desiredW / normRatio).coerceIn(minH.coerceAtMost(maxAvailH), maxAvailH.coerceAtLeast(0.05f))
        val finalW = (desiredH * normRatio).coerceIn(0.05f, maxAvailW)

        when (handle) {
            CropDragHandle.TOP_LEFT -> {
                l = (anchorX - finalW).coerceAtLeast(0f)
                t = (anchorY - desiredH).coerceAtLeast(0f)
                r = anchorX
                b = anchorY
            }
            CropDragHandle.TOP_RIGHT -> {
                l = anchorX
                r = (anchorX + finalW).coerceAtMost(1f)
                t = (anchorY - desiredH).coerceAtLeast(0f)
                b = anchorY
            }
            CropDragHandle.BOTTOM_LEFT -> {
                l = (anchorX - finalW).coerceAtLeast(0f)
                r = anchorX
                t = anchorY
                b = (anchorY + desiredH).coerceAtMost(1f)
            }
            CropDragHandle.BOTTOM_RIGHT -> {
                l = anchorX
                r = (anchorX + finalW).coerceAtMost(1f)
                t = anchorY
                b = (anchorY + desiredH).coerceAtMost(1f)
            }
            else -> Unit
        }
        return NormalizedCropRect(l, t, r, b)
    }

    val safeL = l.coerceIn(0f, 1f - minSize)
    val safeT = t.coerceIn(0f, 1f - minSize)
    val safeR = r.coerceIn(safeL + minSize, 1f)
    val safeB = b.coerceIn(safeT + minSize, 1f)
    return NormalizedCropRect(
        left = safeL,
        top = safeT,
        right = safeR,
        bottom = safeB,
    )
}

