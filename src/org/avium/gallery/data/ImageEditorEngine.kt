package org.avium.gallery.data

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

sealed interface EditSaveResult {
    data class Success(val uri: Uri, val overwritten: Boolean) : EditSaveResult
    data class NeedsPermission(val intentSender: IntentSender) : EditSaveResult
    data object Failed : EditSaveResult
}

object ImageEditorEngine {

    private const val MAX_EDIT_PIXELS = 64_000_000L

    private val PRESERVED_EXIF_TAGS = arrayOf(
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_APERTURE_VALUE,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_ISO_SPEED,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
        ExifInterface.TAG_METERING_MODE,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
    )

    fun buildColorMatrixValues(state: EditState): FloatArray {
        val combined = ColorMatrix()

        // 1. Filter preset base
        combined.postConcat(filterMatrixFor(state.filter))

        // 2. Saturation
        if (state.saturation != 1f) {
            val sat = ColorMatrix()
            sat.setSaturation(state.saturation.coerceIn(0f, 2f))
            combined.postConcat(sat)
        }

        // 3. Warmth (red/blue channel temperature balance)
        if (state.warmth != 0f) {
            val w = state.warmth.coerceIn(-1f, 1f)
            val rScale = (1f + w * 0.18f).coerceIn(0.7f, 1.3f)
            val gScale = (1f + w * 0.03f).coerceIn(0.9f, 1.1f)
            val bScale = (1f - w * 0.18f).coerceIn(0.7f, 1.3f)
            val warmthMatrix = ColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, 0f,
                    0f, gScale, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            combined.postConcat(warmthMatrix)
        }

        // 4. Contrast
        if (state.contrast != 1f) {
            val c = state.contrast.coerceIn(0.5f, 1.5f)
            val translate = (-0.5f * c + 0.5f) * 255f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            combined.postConcat(contrastMatrix)
        }

        // 5. Brightness
        if (state.brightness != 0f) {
            val b = state.brightness.coerceIn(-1f, 1f) * 95f
            val brightnessMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, b,
                    0f, 1f, 0f, 0f, b,
                    0f, 0f, 1f, 0f, b,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            combined.postConcat(brightnessMatrix)
        }

        return combined.array.copyOf()
    }

    fun filterMatrixValues(preset: FilterPreset): FloatArray {
        return filterMatrixFor(preset).array.copyOf()
    }

    private fun filterMatrixFor(preset: FilterPreset): ColorMatrix {
        return when (preset) {
            FilterPreset.ORIGINAL -> ColorMatrix()
            FilterPreset.VIVID -> ColorMatrix().apply {
                setSaturation(1.38f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.08f, 0f, 0f, 0f, -8f,
                            0f, 1.08f, 0f, 0f, -8f,
                            0f, 0f, 1.08f, 0f, -8f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
            }
            FilterPreset.WARM -> ColorMatrix(
                floatArrayOf(
                    1.14f, 0.04f, 0f, 0f, 8f,
                    0f, 1.04f, 0f, 0f, 3f,
                    0f, 0f, 0.86f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            FilterPreset.COOL -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, -4f,
                    0f, 1.02f, 0.03f, 0f, 2f,
                    0f, 0.04f, 1.16f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            FilterPreset.MONO -> ColorMatrix().apply {
                setSaturation(0f)
            }
            FilterPreset.NOIR -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.35f, 0f, 0f, 0f, -42f,
                            0f, 1.35f, 0f, 0f, -42f,
                            0f, 0f, 1.35f, 0f, -42f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
            }
            FilterPreset.VINTAGE -> ColorMatrix(
                floatArrayOf(
                    0.92f, 0.28f, 0.12f, 0f, 10f,
                    0.12f, 0.88f, 0.14f, 0f, 6f,
                    0.08f, 0.18f, 0.68f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
    }

    fun renderTransformedPreview(source: Bitmap, state: EditState): Bitmap {
        val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        val matrix = Matrix().apply {
            val rot = ((state.rotationDegrees % 360) + 360) % 360
            if (rot != 0) {
                postRotate(rot.toFloat())
            }
            val sx = if (state.flipHorizontal) -1f else 1f
            val sy = if (state.flipVertical) -1f else 1f
            if (sx != 1f || sy != 1f) {
                postScale(sx, sy)
            }
        }
        return if (matrix.isIdentity) {
            safeSource
        } else {
            val out = Bitmap.createBitmap(safeSource, 0, 0, safeSource.width, safeSource.height, matrix, true)
            if (safeSource !== source && safeSource !== out) {
                safeSource.recycle()
            }
            out
        }
    }

    fun renderEditedBitmap(source: Bitmap, state: EditState): Bitmap {
        // 1. Rotate & Flip (identical transform order to preview)
        val transformed = renderTransformedPreview(source, state)

        // 2. Crop according to normalized rect
        val crop = state.cropRect
        val cropped = if (crop.isFull) {
            transformed
        } else {
            val left = (crop.left * transformed.width).roundToInt().coerceIn(0, transformed.width - 1)
            val top = (crop.top * transformed.height).roundToInt().coerceIn(0, transformed.height - 1)
            val right = (crop.right * transformed.width).roundToInt().coerceIn(left + 1, transformed.width)
            val bottom = (crop.bottom * transformed.height).roundToInt().coerceIn(top + 1, transformed.height)
            val cropW = (right - left).coerceAtLeast(1)
            val cropH = (bottom - top).coerceAtLeast(1)
            val out = Bitmap.createBitmap(transformed, left, top, cropW, cropH)
            if (transformed !== source && transformed !== out) {
                transformed.recycle()
            }
            out
        }

        // 3. Apply ColorMatrix (filter + brightness + contrast + saturation + warmth), preserving alpha
        val result = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        result.setHasAlpha(cropped.hasAlpha())
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(buildColorMatrixValues(state)))
        }
        canvas.drawBitmap(cropped, 0f, 0f, paint)

        if (cropped !== source) {
            cropped.recycle()
        }
        return result
    }

    private fun decodeFullResolutionForEdit(context: Context, item: MediaItem): Bitmap? {
        val resolver = context.contentResolver
        val decoderResult = try {
            val source = if (item.contentUri.scheme == ContentResolver.SCHEME_FILE) {
                item.contentUri.path?.let { ImageDecoder.createSource(File(it)) }
            } else {
                ImageDecoder.createSource(resolver, item.contentUri)
            }
            if (source != null) {
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val srcW = info.size.width
                    val srcH = info.size.height
                    val totalPixels = srcW.toLong() * srcH.toLong()
                    if (totalPixels > MAX_EDIT_PIXELS && srcW > 0 && srcH > 0) {
                        val scale = sqrt(MAX_EDIT_PIXELS.toDouble() / totalPixels.toDouble())
                        val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
                        val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)
                        decoder.setTargetSize(dstW, dstH)
                    }
                }
            } else {
                null
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
        if (decoderResult != null && !decoderResult.isRecycled) {
            return decoderResult
        }

        // Fallback via BitmapFactory capped safely at MAX_EDIT_PIXELS with EXIF orientation
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            resolver.openInputStream(item.contentUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while ((bounds.outWidth.toLong() / sampleSize) * (bounds.outHeight.toLong() / sampleSize) > MAX_EDIT_PIXELS) {
            sampleSize *= 2
        }
        val orientation = runCatching {
            resolver.openInputStream(item.contentUri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val decoded = try {
            resolver.openInputStream(item.contentUri)?.use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    },
                )
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        } ?: return null

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return decoded
        }
        return try {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        } catch (_: OutOfMemoryError) {
            decoded
        }
    }

    private fun readPreservedExifTags(context: Context, sourceItem: MediaItem): Map<String, String> {
        val resolver = context.contentResolver
        val originalUri = try {
            if (!sourceItem.isExternalOnly && sourceItem.contentUri.scheme == ContentResolver.SCHEME_CONTENT) {
                MediaStore.setRequireOriginal(sourceItem.contentUri)
            } else {
                sourceItem.contentUri
            }
        } catch (_: Exception) {
            sourceItem.contentUri
        }
        val stream = runCatching { resolver.openInputStream(originalUri) }.getOrNull()
            ?: runCatching { resolver.openInputStream(sourceItem.contentUri) }.getOrNull()
            ?: return emptyMap()

        return stream.use { input ->
            runCatching {
                val exif = ExifInterface(input)
                val tags = LinkedHashMap<String, String>(PRESERVED_EXIF_TAGS.size)
                for (tag in PRESERVED_EXIF_TAGS) {
                    val value = exif.getAttribute(tag)
                    if (!value.isNullOrBlank()) {
                        tags[tag] = value
                    }
                }
                tags
            }.getOrDefault(emptyMap())
        }
    }

    private fun writePreservedExifTags(
        context: Context,
        targetUri: Uri,
        tags: Map<String, String>,
        width: Int,
        height: Int,
    ) {
        if (tags.isEmpty()) return
        runCatching {
            context.contentResolver.openFileDescriptor(targetUri, "rw")?.use { pfd ->
                val outExif = ExifInterface(pfd.fileDescriptor)
                for ((tag, value) in tags) {
                    outExif.setAttribute(tag, value)
                }
                outExif.setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL.toString(),
                )
                if (width > 0 && height > 0) {
                    outExif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
                    outExif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
                }
                outExif.saveAttributes()
            }
        }
    }

    private fun isPngSource(item: MediaItem): Boolean {
        return item.mimeType.equals("image/png", ignoreCase = true) ||
            item.displayName.endsWith(".png", ignoreCase = true)
    }

    private fun sanitizeFileBaseName(displayName: String): String {
        val rawBase = displayName.substringBeforeLast('.').trim()
        if (rawBase.isEmpty()) return "IMG"
        val illegalChars = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|', '\r', '\n', '\t')
        val cleaned = buildString(rawBase.length) {
            for (ch in rawBase) {
                append(if (ch in illegalChars) '_' else ch)
            }
        }.trim().trim('.').take(60)
        return cleaned.ifBlank { "IMG" }
    }

    suspend fun saveEditedImage(
        context: Context,
        sourceItem: MediaItem,
        fallbackBitmap: Bitmap?,
        state: EditState,
        overwriteOriginal: Boolean = false,
    ): EditSaveResult {
        val exifTags = withContext(Dispatchers.IO) {
            readPreservedExifTags(context, sourceItem)
        }
        val decodedFull = withContext(Dispatchers.IO) {
            decodeFullResolutionForEdit(context, sourceItem)
        }
        val sourceForRender = decodedFull ?: fallbackBitmap?.takeIf { !it.isRecycled }
            ?: return EditSaveResult.Failed

        val rendered = withContext(Dispatchers.Default) {
            runCatching { renderEditedBitmap(sourceForRender, state) }.getOrNull()
        }
        if (decodedFull != null && decodedFull !== rendered && !decodedFull.isRecycled) {
            decodedFull.recycle()
        }
        if (rendered == null) return EditSaveResult.Failed

        val usePng = isPngSource(sourceItem)
        val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val quality = if (usePng) 100 else 95
        val mimeType = if (usePng) "image/png" else "image/jpeg"
        val extension = if (usePng) "png" else "jpg"
        val preservedDateTaken = if (sourceItem.dateTakenMillis > 0L) {
            sourceItem.dateTakenMillis
        } else {
            System.currentTimeMillis()
        }

        return withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            if (overwriteOriginal && !sourceItem.isExternalOnly &&
                sourceItem.contentUri.scheme == ContentResolver.SCHEME_CONTENT
            ) {
                try {
                    resolver.openOutputStream(sourceItem.contentUri, "wt")?.use { out ->
                        if (!rendered.compress(format, quality, out)) {
                            throw IllegalStateException("Compression failed")
                        }
                    } ?: throw IllegalStateException("Could not open target stream")

                    writePreservedExifTags(context, sourceItem.contentUri, exifTags, rendered.width, rendered.height)
                    runCatching {
                        val metaValues = ContentValues().apply {
                            put(MediaStore.Images.Media.DATE_TAKEN, preservedDateTaken)
                            put(MediaStore.Images.Media.ORIENTATION, 0)
                        }
                        resolver.update(sourceItem.contentUri, metaValues, null, null)
                    }
                    EditSaveResult.Success(sourceItem.contentUri, overwritten = true)
                } catch (e: RecoverableSecurityException) {
                    EditSaveResult.NeedsPermission(e.userAction.actionIntent.intentSender)
                } catch (_: SecurityException) {
                    val pi = runCatching {
                        MediaStore.createWriteRequest(resolver, listOf(sourceItem.contentUri))
                    }.getOrNull()
                    if (pi != null) {
                        EditSaveResult.NeedsPermission(pi.intentSender)
                    } else {
                        EditSaveResult.Failed
                    }
                } catch (_: Exception) {
                    EditSaveResult.Failed
                } finally {
                    if (!rendered.isRecycled) rendered.recycle()
                }
            } else {
                var insertedUri: Uri? = null
                try {
                    val baseName = sanitizeFileBaseName(sourceItem.displayName)
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val fileName = "${baseName}_edit_$timestamp.$extension"

                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/AviumGallery",
                        )
                        put(MediaStore.Images.Media.DATE_TAKEN, preservedDateTaken)
                        put(MediaStore.Images.Media.ORIENTATION, 0)
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }

                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext EditSaveResult.Failed
                    insertedUri = uri

                    resolver.openOutputStream(uri)?.use { out ->
                        if (!rendered.compress(format, quality, out)) {
                            throw IllegalStateException("Compression failed")
                        }
                    } ?: throw IllegalStateException("Could not open output stream")

                    writePreservedExifTags(context, uri, exifTags, rendered.width, rendered.height)

                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                        put(MediaStore.Images.Media.DATE_TAKEN, preservedDateTaken)
                    }
                    resolver.update(uri, doneValues, null, null)
                    EditSaveResult.Success(uri, overwritten = false)
                } catch (_: Exception) {
                    insertedUri?.let { pending ->
                        runCatching { resolver.delete(pending, null, null) }
                    }
                    EditSaveResult.Failed
                } finally {
                    if (!rendered.isRecycled) rendered.recycle()
                }
            }
        }
    }

    suspend fun saveEditedCopy(
        context: Context,
        sourceItem: MediaItem,
        sourceBitmap: Bitmap,
        state: EditState,
    ): Uri? {
        return when (val result = saveEditedImage(context, sourceItem, sourceBitmap, state, overwriteOriginal = false)) {
            is EditSaveResult.Success -> result.uri
            else -> null
        }
    }
}
