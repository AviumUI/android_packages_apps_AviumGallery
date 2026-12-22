package org.avium.gallery.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object ImageEditorEngine {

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

        // 3. Apply ColorMatrix (filter + brightness + contrast + saturation + warmth)
        val result = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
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

    suspend fun saveEditedCopy(
        context: Context,
        sourceItem: MediaItem,
        sourceBitmap: Bitmap,
        state: EditState,
    ): Uri? {
        if (sourceBitmap.isRecycled) return null
        val rendered = withContext(Dispatchers.Default) {
            runCatching { renderEditedBitmap(sourceBitmap, state) }.getOrNull()
        } ?: return null
        return withContext(Dispatchers.IO) {
            var insertedUri: Uri? = null
            try {
                val resolver = context.contentResolver
                val baseName = sourceItem.displayName
                    .substringBeforeLast('.')
                    .ifBlank { "IMG" }
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .take(40)
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "${baseName}_edit_$timestamp.jpg"

                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/AviumGallery",
                    )
                    put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }

                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext null
                insertedUri = uri

                resolver.openOutputStream(uri)?.use { out ->
                    if (!rendered.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                        throw IllegalStateException("JPEG compression failed")
                    }
                } ?: throw IllegalStateException("Could not open output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri
            } catch (_: Exception) {
                insertedUri?.let { pending ->
                    runCatching { context.contentResolver.delete(pending, null, null) }
                }
                null
            } finally {
                rendered.recycle()
            }
        }
    }
}
