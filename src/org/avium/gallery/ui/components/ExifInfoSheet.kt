package org.avium.gallery.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.avium.gallery.R
import org.avium.gallery.data.ExifDetails
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.MediaRepository
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private data class ExifRowSpec(
    val icon: ImageVector,
    val label: String,
    val value: String,
    val geoUri: Uri? = null,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExifInfoSheet(
    item: MediaItem,
    repository: MediaRepository,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var exif by remember(item.id, item.contentUri) { mutableStateOf<ExifDetails?>(null) }
    var copiedLabel by remember(item.id, item.contentUri) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.id, item.contentUri) {
        exif = repository.readExifDetails(item)
    }

    LaunchedEffect(copiedLabel) {
        if (copiedLabel != null) {
            delay(1400L)
            copiedLabel = null
        }
    }

    val unknownText = stringResource(R.string.info_unknown)
    val details = exif
    val formattedDate = remember(item.dateTakenMillis, details?.dateTimeOriginal, unknownText) {
        if (item.dateTakenMillis > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(item.dateTakenMillis))
        } else {
            details?.dateTimeOriginal?.takeIf { it.isNotBlank() } ?: unknownText
        }
    }

    val dateLabel = stringResource(R.string.info_date)
    val dimensionsLabel = stringResource(R.string.info_dimensions)
    val durationLabel = stringResource(R.string.info_duration)
    val frameRateLabel = stringResource(R.string.info_frame_rate)
    val bitrateLabel = stringResource(R.string.info_bitrate)
    val codecLabel = stringResource(R.string.info_codec)
    val sizeLabel = stringResource(R.string.info_size)
    val pathLabel = stringResource(R.string.info_path)
    val gpsLabel = stringResource(R.string.info_gps)

    val metadataRows = remember(
        item,
        details,
        formattedDate,
        unknownText,
        dateLabel,
        dimensionsLabel,
        durationLabel,
        frameRateLabel,
        bitrateLabel,
        codecLabel,
        sizeLabel,
        pathLabel,
        gpsLabel,
    ) {
        buildList {
            add(
                ExifRowSpec(
                    icon = Icons.Rounded.Schedule,
                    label = dateLabel,
                    value = formattedDate,
                ),
            )
            val w = details?.width?.takeIf { it > 0 } ?: item.width
            val h = details?.height?.takeIf { it > 0 } ?: item.height
            if (w > 0 && h > 0) {
                val mp = (w.toLong() * h.toLong()) / 1_000_000.0
                val dimText = if (!item.isVideo && mp >= 0.5) {
                    String.format(Locale.US, "%d \u00D7 %d (%.1f MP)", w, h, mp)
                } else {
                    "$w \u00D7 $h"
                }
                add(
                    ExifRowSpec(
                        icon = if (item.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                        label = dimensionsLabel,
                        value = dimText,
                    ),
                )
            }
            if (item.isVideo && item.durationMillis > 0L) {
                add(
                    ExifRowSpec(
                        icon = Icons.Rounded.Videocam,
                        label = durationLabel,
                        value = formatDuration(item.durationMillis),
                    ),
                )
            }
            if (item.isVideo) {
                details?.videoCodec?.takeIf { it.isNotBlank() }?.let { codec ->
                    add(
                        ExifRowSpec(
                            icon = Icons.Rounded.HighQuality,
                            label = codecLabel,
                            value = codec,
                        ),
                    )
                }
                details?.frameRate?.takeIf { it.isNotBlank() }?.let { fps ->
                    add(
                        ExifRowSpec(
                            icon = Icons.Rounded.Speed,
                            label = frameRateLabel,
                            value = fps,
                        ),
                    )
                }
                details?.bitrate?.takeIf { it.isNotBlank() }?.let { br ->
                    add(
                        ExifRowSpec(
                            icon = Icons.Rounded.HighQuality,
                            label = bitrateLabel,
                            value = br,
                        ),
                    )
                }
            }
            add(
                ExifRowSpec(
                    icon = Icons.Rounded.Storage,
                    label = sizeLabel,
                    value = "${formatFileSize(item.sizeBytes)} \u2022 ${item.mimeType}",
                ),
            )
            add(
                ExifRowSpec(
                    icon = Icons.Rounded.FolderOpen,
                    label = pathLabel,
                    value = buildString {
                        if (item.relativePath.isNotBlank()) {
                            append(item.relativePath.trimEnd('/'))
                            append('/')
                        }
                        append(item.displayName.ifBlank { unknownText })
                    },
                ),
            )
            if (details?.latitude != null && details.longitude != null) {
                val coordStr = String.format(
                    Locale.US,
                    "%.6f,%.6f",
                    details.latitude,
                    details.longitude,
                )
                add(
                    ExifRowSpec(
                        icon = Icons.Rounded.LocationOn,
                        label = gpsLabel,
                        value = String.format(
                            Locale.US,
                            "%.5f, %.5f",
                            details.latitude,
                            details.longitude,
                        ),
                        geoUri = Uri.parse("geo:$coordStr?q=$coordStr"),
                    ),
                )
            }
        }
    }

    val metrics = rememberGalleryAdaptiveMetrics()
    val sheetHorizontalPadding = when {
        metrics.isNarrowPhone -> 14.dp
        metrics.isTabletOrWide -> 24.dp
        else -> 20.dp
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sheetHorizontalPadding)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (metrics.isShortScreen) 12.dp else 16.dp),
        ) {
            Text(
                text = stringResource(R.string.info_sheet_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Camera / Video technical spec card
            val videoSpecsTitle = stringResource(R.string.info_video_specs)
            val specPills = buildList {
                if (item.isVideo) {
                    details?.videoCodec?.let { add(it) }
                    details?.frameRate?.let { add(it) }
                    details?.bitrate?.let { add(it) }
                } else {
                    details?.fNumber?.let { add(it) }
                    details?.exposureTime?.let { add(it) }
                    details?.iso?.let { add(it) }
                    details?.focalLength?.let { add(it) }
                }
            }
            val headerLabel = if (item.isVideo) {
                if (specPills.isNotEmpty()) videoSpecsTitle else null
            } else {
                details?.cameraLabel
            }
            AnimatedVisibility(
                visible = headerLabel != null || specPills.isNotEmpty(),
                enter = fadeIn(tween(200)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 460f,
                    ),
                ),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (headerLabel != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (item.isVideo) Icons.Rounded.Videocam else Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = headerLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (specPills.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                specPills.forEach { pill ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                    ) {
                                        Text(
                                            text = pill,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Official MD3E SegmentedListItem Metadata Group (tap to copy or open in Maps)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                metadataRows.forEachIndexed { index, row ->
                    val isCopied = copiedLabel == row.label
                    SegmentedListItem(
                        onClick = {
                            val targetGeo = row.geoUri
                            val openedMaps = if (targetGeo != null) {
                                runCatching {
                                    val mapIntent = Intent(Intent.ACTION_VIEW, targetGeo).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(mapIntent)
                                }.isSuccess
                            } else {
                                false
                            }
                            if (!openedMaps) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(row.label, row.value))
                                copiedLabel = row.label
                            }
                        },
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = metadataRows.size,
                        ),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        contentPadding = PaddingValues(
                            horizontal = if (metrics.isNarrowPhone) 12.dp else 16.dp,
                            vertical = if (metrics.isShortScreen) 10.dp else 12.dp,
                        ),
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.size(if (metrics.isNarrowPhone) 34.dp else 38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = row.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        overlineContent = {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingContent = {
                            AnimatedContent(
                                targetState = isCopied,
                                transitionSpec = {
                                    (fadeIn(tween(150)) + scaleIn(
                                        initialScale = 0.78f,
                                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
                                    )) togetherWith fadeOut(tween(110))
                                },
                                label = "exifCopyIndicator",
                            ) { copied ->
                                Icon(
                                    imageVector = when {
                                        copied -> Icons.Rounded.Check
                                        row.geoUri != null -> Icons.Rounded.OpenInNew
                                        else -> Icons.Rounded.ContentCopy
                                    },
                                    contentDescription = if (row.geoUri != null) {
                                        stringResource(R.string.action_open_in_maps)
                                    } else {
                                        null
                                    },
                                    tint = if (copied) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.48f)
                                    },
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        },
                    ) {
                        Text(
                            text = row.value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
        }
    }
}
