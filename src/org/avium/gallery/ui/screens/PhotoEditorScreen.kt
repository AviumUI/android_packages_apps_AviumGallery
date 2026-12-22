package org.avium.gallery.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.avium.gallery.R
import org.avium.gallery.data.AspectRatioPreset
import org.avium.gallery.data.EditState
import org.avium.gallery.data.FilterPreset
import org.avium.gallery.data.ImageEditorEngine
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.NormalizedCropRect
import org.avium.gallery.data.ThumbnailCache
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTab {
    TRANSFORM,
    ADJUST,
    FILTERS,
}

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
    MOVE,
}

@Composable
fun PhotoEditorScreen(
    item: MediaItem,
    thumbnailCache: ThumbnailCache,
    onCancel: () -> Unit,
    onSaved: (Uri) -> Unit,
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

    var editState by remember(item.id, item.contentUri) { mutableStateOf(EditState()) }
    var activeTab by remember { mutableStateOf(EditorTab.TRANSFORM) }
    var activeAdjust by remember { mutableStateOf(AdjustProperty.BRIGHTNESS) }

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

    val liveColorFilter = remember(
        editState.brightness,
        editState.contrast,
        editState.saturation,
        editState.warmth,
        editState.filter,
    ) {
        ColorFilter.colorMatrix(ColorMatrix(ImageEditorEngine.buildColorMatrixValues(editState)))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        // Editor Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = ::handleExitAttempt,
                enabled = !isSaving,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cancel),
                )
            }
            Text(
                text = stringResource(R.string.editor_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (editState.hasChanges) {
                TextButton(
                    onClick = { editState = EditState() },
                    enabled = !isSaving,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.reset))
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(
                onClick = {
                    val src = sourceBitmap ?: return@Button
                    if (isSaving) return@Button
                    isSaving = true
                    scope.launch {
                        val savedUri = ImageEditorEngine.saveEditedCopy(
                            context = context,
                            sourceItem = item,
                            sourceBitmap = src,
                            state = editState,
                        )
                        isSaving = false
                        if (savedUri != null) {
                            onSaved(savedUri)
                        } else {
                            onSaveFailed()
                        }
                    }
                },
                enabled = sourceBitmap != null && !isSaving,
                shape = CircleShape,
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.saving))
                } else {
                    Text(stringResource(R.string.save_copy))
                }
            }
        }

        // Main Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val preview = transformedPreview
            if (preview != null && !preview.isRecycled) {
                EditorPreviewStage(
                    bitmap = preview,
                    colorFilter = liveColorFilter,
                    showCropOverlay = activeTab == EditorTab.TRANSFORM,
                    cropRect = editState.cropRect,
                    aspectRatioPreset = editState.aspectRatio,
                    onCropRectChange = { updated ->
                        editState = editState.copy(cropRect = updated)
                    },
                )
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 16.dp, bottom = 14.dp),
            ) {
                // Active tool controls area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (activeTab) {
                        EditorTab.TRANSFORM -> {
                            val bmp = transformedPreview
                            val imgAspect = if (bmp != null && bmp.height > 0) {
                                bmp.width.toFloat() / bmp.height.toFloat()
                            } else {
                                1f
                            }
                            TransformControls(
                                selectedRatio = editState.aspectRatio,
                                onRotateLeft = {
                                    editState = editState.copy(
                                        rotationDegrees = (editState.rotationDegrees - 90 + 360) % 360,
                                        flipHorizontal = editState.flipVertical,
                                        flipVertical = editState.flipHorizontal,
                                        cropRect = NormalizedCropRect(),
                                        aspectRatio = AspectRatioPreset.FREE,
                                    )
                                },
                                onRotateRight = {
                                    editState = editState.copy(
                                        rotationDegrees = (editState.rotationDegrees + 90) % 360,
                                        flipHorizontal = editState.flipVertical,
                                        flipVertical = editState.flipHorizontal,
                                        cropRect = NormalizedCropRect(),
                                        aspectRatio = AspectRatioPreset.FREE,
                                    )
                                },
                                onFlipHorizontal = {
                                    editState = editState.copy(flipHorizontal = !editState.flipHorizontal)
                                },
                                onFlipVertical = {
                                    editState = editState.copy(flipVertical = !editState.flipVertical)
                                },
                                onSelectAspectRatio = { preset ->
                                    val newRect = computeCenteredCropRect(imgAspect, preset.ratio)
                                    editState = editState.copy(
                                        aspectRatio = preset,
                                        cropRect = newRect,
                                    )
                                },
                            )
                        }

                        EditorTab.ADJUST -> {
                            AdjustControls(
                                editState = editState,
                                activeProperty = activeAdjust,
                                onSelectProperty = { activeAdjust = it },
                                onEditStateChange = { editState = it },
                            )
                        }

                        EditorTab.FILTERS -> {
                            FiltersStrip(
                                thumbnail = filterThumbBitmap,
                                selectedFilter = editState.filter,
                                onSelectFilter = { preset ->
                                    editState = editState.copy(filter = preset)
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Expressive 3-Tab Pill Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EditorTabPill(
                        selected = activeTab == EditorTab.TRANSFORM,
                        icon = Icons.Rounded.Crop,
                        label = stringResource(R.string.editor_tab_transform),
                        onClick = { activeTab = EditorTab.TRANSFORM },
                        modifier = Modifier.weight(1f),
                    )
                    EditorTabPill(
                        selected = activeTab == EditorTab.ADJUST,
                        icon = Icons.Rounded.Tune,
                        label = stringResource(R.string.editor_tab_adjust),
                        onClick = { activeTab = EditorTab.ADJUST },
                        modifier = Modifier.weight(1f),
                    )
                    EditorTabPill(
                        selected = activeTab == EditorTab.FILTERS,
                        icon = Icons.Rounded.AutoAwesome,
                        label = stringResource(R.string.editor_tab_filters),
                        onClick = { activeTab = EditorTab.FILTERS },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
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
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.editor_keep_editing))
                }
            },
        )
    }
}

@Composable
private fun EditorPreviewStage(
    bitmap: Bitmap,
    colorFilter: ColorFilter,
    showCropOverlay: Boolean,
    cropRect: NormalizedCropRect,
    aspectRatioPreset: AspectRatioPreset,
    onCropRectChange: (NormalizedCropRect) -> Unit,
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    val currentCropState = remember { mutableStateOf(cropRect) }
    LaunchedEffect(cropRect) {
        currentCropState.value = cropRect
    }
    val latestOnCropRectChange by rememberUpdatedState(onCropRectChange)

    val imageBounds = remember(boxSize, bitmap.width, bitmap.height) {
        computeFitImageRect(
            containerW = boxSize.width.toFloat(),
            containerH = boxSize.height.toFloat(),
            bitmapW = bitmap.width.toFloat(),
            bitmapH = bitmap.height.toFloat(),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center,
    ) {
        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize(),
        )

        if (showCropOverlay && imageBounds.width > 10f && imageBounds.height > 10f) {
            val primaryColor = MaterialTheme.colorScheme.primary
            val currentCrop = currentCropState.value
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(imageBounds, aspectRatioPreset) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activeHandle = detectCropHandle(start, imageBounds, currentCropState.value)
                            },
                            onDragEnd = { activeHandle = CropDragHandle.NONE },
                            onDragCancel = { activeHandle = CropDragHandle.NONE },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                                val dx = dragAmount.x / imageBounds.width
                                val dy = dragAmount.y / imageBounds.height
                                val imgAspect = imageBounds.width / imageBounds.height
                                val updated = applyCropDrag(
                                    rect = currentCropState.value,
                                    handle = activeHandle,
                                    dx = dx,
                                    dy = dy,
                                    imgAspect = imgAspect,
                                    lockedRatio = aspectRatioPreset.ratio,
                                )
                                currentCropState.value = updated
                                latestOnCropRectChange(updated)
                            },
                        )
                    },
            ) {
                val cropLeft = imageBounds.left + currentCrop.left * imageBounds.width
                val cropTop = imageBounds.top + currentCrop.top * imageBounds.height
                val cropRight = imageBounds.left + currentCrop.right * imageBounds.width
                val cropBottom = imageBounds.top + currentCrop.bottom * imageBounds.height
                val cropW = (cropRight - cropLeft).coerceAtLeast(1f)
                val cropH = (cropBottom - cropTop).coerceAtLeast(1f)

                val scrim = Color.Black.copy(alpha = 0.54f)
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

                // Rule of thirds lines
                val gridColor = Color.White.copy(alpha = 0.45f)
                for (i in 1..2) {
                    val x = cropLeft + cropW * (i / 3f)
                    val y = cropTop + cropH * (i / 3f)
                    drawLine(gridColor, Offset(x, cropTop), Offset(x, cropBottom), strokeWidth = 1.5f)
                    drawLine(gridColor, Offset(cropLeft, y), Offset(cropRight, y), strokeWidth = 1.5f)
                }

                // Crop border
                drawRect(
                    color = Color.White,
                    topLeft = Offset(cropLeft, cropTop),
                    size = Size(cropW, cropH),
                    style = Stroke(width = 3f),
                )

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
            }
        }
    }
}

@Composable
private fun TransformControls(
    selectedRatio: AspectRatioPreset,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onSelectAspectRatio: (AspectRatioPreset) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TransformActionButton(
                icon = Icons.Rounded.RotateLeft,
                label = stringResource(R.string.editor_rotate_left),
                onClick = onRotateLeft,
            )
            TransformActionButton(
                icon = Icons.Rounded.RotateRight,
                label = stringResource(R.string.editor_rotate_right),
                onClick = onRotateRight,
            )
            TransformActionButton(
                icon = Icons.Rounded.Flip,
                label = stringResource(R.string.editor_flip_h),
                onClick = onFlipHorizontal,
            )
            TransformActionButton(
                icon = Icons.Rounded.Flip,
                label = stringResource(R.string.editor_flip_v),
                iconRotation = 90f,
                onClick = onFlipVertical,
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AspectRatioPreset.entries) { preset ->
                FilterChip(
                    selected = selectedRatio == preset,
                    onClick = { onSelectAspectRatio(preset) },
                    label = { Text(stringResource(preset.labelRes)) },
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
private fun TransformActionButton(
    icon: ImageVector,
    label: String,
    iconRotation: Float = 0f,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(iconRotation),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AdjustControls(
    editState: EditState,
    activeProperty: AdjustProperty,
    onSelectProperty: (AdjustProperty) -> Unit,
    onEditStateChange: (EditState) -> Unit,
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
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                valueRange = range,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (displayPercent > 0) "+$displayPercent" else "$displayPercent",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(42.dp),
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = activeProperty == AdjustProperty.BRIGHTNESS,
                    onClick = { onSelectProperty(AdjustProperty.BRIGHTNESS) },
                    leadingIcon = { Icon(Icons.Rounded.Brightness6, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.editor_brightness)) },
                    shape = CircleShape,
                )
            }
            item {
                FilterChip(
                    selected = activeProperty == AdjustProperty.CONTRAST,
                    onClick = { onSelectProperty(AdjustProperty.CONTRAST) },
                    leadingIcon = { Icon(Icons.Rounded.Contrast, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.editor_contrast)) },
                    shape = CircleShape,
                )
            }
            item {
                FilterChip(
                    selected = activeProperty == AdjustProperty.SATURATION,
                    onClick = { onSelectProperty(AdjustProperty.SATURATION) },
                    leadingIcon = { Icon(Icons.Rounded.Palette, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.editor_saturation)) },
                    shape = CircleShape,
                )
            }
            item {
                FilterChip(
                    selected = activeProperty == AdjustProperty.WARMTH,
                    onClick = { onSelectProperty(AdjustProperty.WARMTH) },
                    leadingIcon = { Icon(Icons.Rounded.WbSunny, null, Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.editor_warmth)) },
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
private fun FiltersStrip(
    thumbnail: Bitmap?,
    selectedFilter: FilterPreset,
    onSelectFilter: (FilterPreset) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(FilterPreset.entries) { preset ->
            val isSelected = selectedFilter == preset
            val matrix = remember(preset) {
                ColorFilter.colorMatrix(ColorMatrix(ImageEditorEngine.filterMatrixValues(preset)))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectFilter(preset) }
                    .padding(2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 3.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(16.dp),
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (thumbnail != null && !thumbnail.isRecycled) {
                        Image(
                            bitmap = thumbnail.asImageBitmap(),
                            contentDescription = stringResource(preset.labelRes),
                            contentScale = ContentScale.Crop,
                            colorFilter = matrix,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(preset.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier.height(44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
            )
        }
    }
}

private fun scaleForPreview(source: Bitmap, maxDim: Int): Bitmap {
    val longest = maxOf(source.width, source.height)
    if (longest <= maxDim) return source
    val ratio = maxDim.toFloat() / longest.toFloat()
    return Bitmap.createScaledBitmap(
        source,
        (source.width * ratio).roundToInt().coerceAtLeast(1),
        (source.height * ratio).roundToInt().coerceAtLeast(1),
        true,
    )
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
): CropDragHandle {
    val left = bounds.left + crop.left * bounds.width
    val top = bounds.top + crop.top * bounds.height
    val right = bounds.left + crop.right * bounds.width
    val bottom = bounds.top + crop.bottom * bounds.height
    val threshold = 68f

    if (hypot(touch.x - left, touch.y - top) <= threshold) return CropDragHandle.TOP_LEFT
    if (hypot(touch.x - right, touch.y - top) <= threshold) return CropDragHandle.TOP_RIGHT
    if (hypot(touch.x - left, touch.y - bottom) <= threshold) return CropDragHandle.BOTTOM_LEFT
    if (hypot(touch.x - right, touch.y - bottom) <= threshold) return CropDragHandle.BOTTOM_RIGHT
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
