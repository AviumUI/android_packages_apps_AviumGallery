package org.avium.gallery.data

import android.net.Uri
import org.avium.gallery.R
import kotlin.math.abs

data class MediaItem(
    val id: Long,
    val contentUri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateTakenMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val bucketId: Long,
    val bucketName: String,
    val isFavorite: Boolean,
    val isTrashed: Boolean = false,
    val dateExpiresSeconds: Long = 0L,
    val relativePath: String = "",
    val orientation: Int = 0,
    val isExternalOnly: Boolean = false,
) {
    val remainingTrashDays: Int?
        get() {
            if (!isTrashed || dateExpiresSeconds <= 0L) return null
            val nowSec = System.currentTimeMillis() / 1000L
            val diffSec = (dateExpiresSeconds - nowSec).coerceAtLeast(0L)
            return ((diffSec + 86399L) / 86400L).toInt().coerceAtLeast(1)
        }
}

enum class SmartAlbumType {
    VIDEOS,
    FAVORITES,
    SCREENSHOTS,
    TRASH,
}

data class Album(
    val id: Long,
    val name: String,
    val coverItem: MediaItem,
    val count: Int,
    val items: List<MediaItem>,
    val smartType: SmartAlbumType? = null,
)

data class MediaDateGroup(
    val key: String,
    val title: String,
    val items: List<MediaItem>,
)

data class ExifDetails(
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val fNumber: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val dateTimeOriginal: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: String? = null,
    val bitrate: String? = null,
    val videoCodec: String? = null,
) {
    val cameraLabel: String?
        get() {
            val make = cameraMake?.trim().orEmpty()
            val model = cameraModel?.trim().orEmpty()
            return when {
                model.isEmpty() && make.isEmpty() -> null
                model.isEmpty() -> make
                make.isEmpty() -> model
                model.startsWith(make, ignoreCase = true) -> model
                else -> "$make $model"
            }
        }
}

enum class FilterPreset(val labelRes: Int) {
    ORIGINAL(R.string.filter_original),
    VIVID(R.string.filter_vivid),
    WARM(R.string.filter_warm),
    COOL(R.string.filter_cool),
    MONO(R.string.filter_mono),
    NOIR(R.string.filter_noir),
    VINTAGE(R.string.filter_vintage),
}

enum class AspectRatioPreset(
    val labelRes: Int,
    val ratio: Float?,
) {
    FREE(R.string.editor_crop_free, null),
    ORIGINAL(R.string.editor_crop_original, -1f),
    SQUARE_1_1(R.string.editor_crop_1_1, 1f),
    RATIO_4_3(R.string.editor_crop_4_3, 4f / 3f),
    RATIO_3_4(R.string.editor_crop_3_4, 3f / 4f),
    RATIO_16_9(R.string.editor_crop_16_9, 16f / 9f),
    RATIO_9_16(R.string.editor_crop_9_16, 9f / 16f),
}

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val isFull: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f

    val width: Float
        get() = (right - left).coerceAtLeast(0.05f)

    val height: Float
        get() = (bottom - top).coerceAtLeast(0.05f)
}

enum class BrushMode {
    MOSAIC,
    DOODLE,
}

data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

data class EditStroke(
    val mode: BrushMode,
    val points: List<NormalizedPoint>,
    val colorArgb: Int = 0xFFFF3B30.toInt(),
    val widthFraction: Float = 0.036f,
)

data class EditState(
    val rotationDegrees: Int = 0,
    val straightenDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.FREE,
    val cropRect: NormalizedCropRect = NormalizedCropRect(),
    val brushStrokes: List<EditStroke> = emptyList(),
) {
    val hasChanges: Boolean
        get() = rotationDegrees % 360 != 0 ||
            abs(straightenDegrees) > 0.05f ||
            flipHorizontal ||
            flipVertical ||
            brightness != 0f ||
            contrast != 1f ||
            saturation != 1f ||
            warmth != 0f ||
            filter != FilterPreset.ORIGINAL ||
            !cropRect.isFull ||
            brushStrokes.isNotEmpty()
}

enum class GalleryMode {
    NORMAL,
    VIEW_SINGLE,
    PICK_SINGLE,
    PICK_MULTIPLE,
}

enum class MediaMimeFilter {
    ALL,
    IMAGES_ONLY,
    VIDEOS_ONLY,
}
