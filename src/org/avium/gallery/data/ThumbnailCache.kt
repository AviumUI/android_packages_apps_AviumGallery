package org.avium.gallery.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.os.CancellationSignal
import android.util.LruCache
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

class ThumbnailCache(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver
    private val decodeSemaphore = Semaphore(permits = 4)

    private val thumbCache: LruCache<String, Bitmap>
    private val fullCache: LruCache<String, Bitmap>

    init {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val thumbBudgetKb = (maxKb / 8).coerceIn(12 * 1024, 48 * 1024)
        val fullBudgetKb = (maxKb / 10).coerceIn(12 * 1024, 36 * 1024)

        thumbCache = object : LruCache<String, Bitmap>(thumbBudgetKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
        fullCache = object : LruCache<String, Bitmap>(fullBudgetKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
    }

    fun getCachedThumbnail(item: MediaItem, sizePx: Int = DEFAULT_THUMB_SIZE): Bitmap? {
        return thumbCache.get(thumbKey(item, sizePx))?.takeIf { !it.isRecycled }
    }

    fun getCachedFullBitmap(item: MediaItem, maxDim: Int = DEFAULT_FULL_MAX_DIM): Bitmap? {
        return fullCache.get(fullKey(item, maxDim))?.takeIf { !it.isRecycled }
    }

    fun evictAll() {
        thumbCache.evictAll()
        fullCache.evictAll()
    }

    fun isAnimatedCandidate(item: MediaItem): Boolean {
        if (item.isVideo) return false
        return item.mimeType.equals("image/gif", ignoreCase = true) ||
            item.mimeType.equals("image/webp", ignoreCase = true) ||
            item.displayName.endsWith(".gif", ignoreCase = true) ||
            item.displayName.endsWith(".webp", ignoreCase = true)
    }

    fun isVerticalLongImage(item: MediaItem): Boolean {
        if (item.isVideo || isAnimatedCandidate(item)) return false
        val w = item.width
        val h = item.height
        if (w <= 0 || h <= 0) return false
        return h > w && (h.toFloat() / w.toFloat() >= 3.0f || h > 4000)
    }

    suspend fun loadAnimatedDrawable(item: MediaItem): AnimatedImageDrawable? {
        if (!isAnimatedCandidate(item)) return null
        return withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                try {
                    val source = createImageDecoderSource(item) ?: return@withPermit null
                    val drawable: Drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                        val longest = max(info.size.width, info.size.height)
                        if (longest > MAX_ANIMATED_DIM) {
                            val ratio = MAX_ANIMATED_DIM.toFloat() / longest.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                                (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                            )
                        }
                    }
                    drawable as? AnimatedImageDrawable
                } catch (_: OutOfMemoryError) {
                    null
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    suspend fun loadLongImageTiles(item: MediaItem): List<Bitmap>? {
        if (item.isVideo) return null
        return withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                decodeVerticalLongImageTiles(item)
            }
        }
    }

    private fun decodeVerticalLongImageTiles(item: MediaItem): List<Bitmap>? {
        // Check EXIF orientation: region decoder works directly in raw encoded pixel coordinates
        val exifOrientation = runCatching {
            resolver.openInputStream(item.contentUri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        if (exifOrientation != ExifInterface.ORIENTATION_NORMAL &&
            exifOrientation != ExifInterface.ORIENTATION_UNDEFINED
        ) {
            return null
        }

        val pfd = if (item.contentUri.scheme == ContentResolver.SCHEME_FILE) {
            null
        } else {
            runCatching { resolver.openFileDescriptor(item.contentUri, "r") }.getOrNull()
        }

        val decoder = try {
            if (pfd != null) {
                BitmapRegionDecoder.newInstance(pfd)
            } else if (item.contentUri.scheme == ContentResolver.SCHEME_FILE && item.contentUri.path != null) {
                BitmapRegionDecoder.newInstance(item.contentUri.path!!)
            } else {
                resolver.openInputStream(item.contentUri)?.use { BitmapRegionDecoder.newInstance(it) }
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }

        if (decoder == null) {
            runCatching { pfd?.close() }
            return null
        }

        val tiles = ArrayList<Bitmap>()
        try {
            val rawW = decoder.width
            val rawH = decoder.height
            if (rawW <= 0 || rawH <= 0 || rawH <= rawW) {
                return null
            }
            if (rawH.toFloat() / rawW.toFloat() < 2.8f && rawH <= 4000) {
                return null
            }

            // Pick power-of-two sample size so decoded width stays crisp (~1080-1440px)
            // and total decoded pixels across all tiles stays within safe RAM budget (<= 24MP)
            var sampleSize = 1
            while (rawW / sampleSize > LONG_IMAGE_MAX_TILE_WIDTH) {
                sampleSize *= 2
            }
            while ((rawW.toLong() / sampleSize) * (rawH.toLong() / sampleSize) > LONG_IMAGE_MAX_TOTAL_PIXELS) {
                sampleSize *= 2
            }

            val stripHeight = max(
                LONG_IMAGE_STRIP_HEIGHT * sampleSize,
                (rawH + MAX_LONG_IMAGE_TILES - 1) / MAX_LONG_IMAGE_TILES,
            )
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            var top = 0
            while (top < rawH) {
                val bottom = min(top + stripHeight, rawH)
                val rect = Rect(0, top, rawW, bottom)
                val tile = decoder.decodeRegion(rect, opts)
                if (tile != null && !tile.isRecycled) {
                    tiles.add(tile)
                }
                top = bottom
            }
            return tiles.takeIf { it.isNotEmpty() }
        } catch (_: OutOfMemoryError) {
            tiles.forEach { if (!it.isRecycled) it.recycle() }
            return null
        } catch (_: Exception) {
            tiles.forEach { if (!it.isRecycled) it.recycle() }
            return null
        } finally {
            runCatching { decoder.recycle() }
            runCatching { pfd?.close() }
        }
    }

    suspend fun loadThumbnail(
        item: MediaItem,
        sizePx: Int = DEFAULT_THUMB_SIZE,
    ): Bitmap? {
        val key = thumbKey(item, sizePx)
        thumbCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        return withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                thumbCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withPermit it }

                val signal = CancellationSignal()
                val handle = coroutineContext[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        signal.cancel()
                    }
                }
                try {
                    val bitmap = decodeThumbnailInternal(item, sizePx, signal)
                    if (bitmap != null && !bitmap.isRecycled) {
                        thumbCache.put(key, bitmap)
                    }
                    bitmap
                } finally {
                    handle?.dispose()
                }
            }
        }
    }

    suspend fun loadFullBitmap(
        item: MediaItem,
        maxDim: Int = DEFAULT_FULL_MAX_DIM,
    ): Bitmap? {
        val key = fullKey(item, maxDim)
        fullCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        return withContext(Dispatchers.IO) {
            decodeSemaphore.withPermit {
                fullCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withPermit it }

                val bitmap = if (item.isVideo) {
                    decodeVideoFrame(item, maxDim.coerceAtMost(1280))
                } else {
                    decodeImageSoftware(item, maxDim)
                }
                if (bitmap != null && !bitmap.isRecycled) {
                    fullCache.put(key, bitmap)
                }
                bitmap
            }
        }
    }

    private fun createImageDecoderSource(item: MediaItem): ImageDecoder.Source? {
        return if (item.contentUri.scheme == ContentResolver.SCHEME_FILE) {
            item.contentUri.path?.let { ImageDecoder.createSource(File(it)) }
        } else {
            ImageDecoder.createSource(resolver, item.contentUri)
        }
    }

    private fun decodeThumbnailInternal(
        item: MediaItem,
        sizePx: Int,
        signal: CancellationSignal,
    ): Bitmap? {
        // Primary fast path: platform ContentResolver.loadThumbnail (API 29+)
        if (item.contentUri.scheme == ContentResolver.SCHEME_CONTENT) {
            try {
                val thumb = resolver.loadThumbnail(
                    item.contentUri,
                    Size(sizePx, sizePx),
                    signal,
                )
                if (!thumb.isRecycled && thumb.width > 0 && thumb.height > 0) {
                    return thumb
                }
            } catch (_: Exception) {
                // Fall through to ImageDecoder / MediaMetadataRetriever fallback
            }
        }
        if (signal.isCanceled) return null

        return if (item.isVideo) {
            decodeVideoFrame(item, sizePx)
        } else {
            decodeImageSoftware(item, sizePx)
        }
    }

    private fun decodeVideoFrame(item: MediaItem, maxDim: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, item.contentUri)
            val raw = retriever.getScaledFrameAtTime(
                -1L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxDim,
                maxDim,
            ) ?: retriever.getScaledFrameAtTime(
                1_000_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxDim,
                maxDim,
            ) ?: retriever.getScaledFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxDim,
                maxDim,
            ) ?: retriever.getFrameAtTime(-1L)
            raw?.let { scaleDownIfNeeded(it, maxDim) }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeImageSoftware(item: MediaItem, maxDim: Int): Bitmap? {
        // Fast single-pass decode via ImageDecoder: natively handles EXIF orientation,
        // HEIC/HEIF/AVIF/WEBP/PNG/GIF/JPEG, and smart downscaling (allowing higher maxDim for wide panoramas).
        val imageDecoderResult = try {
            val source = createImageDecoderSource(item)
            if (source != null) {
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val srcW = info.size.width
                    val srcH = info.size.height
                    val longest = max(srcW, srcH)
                    val shortest = min(srcW, srcH).coerceAtLeast(1)
                    val isExtremeAspect = longest.toFloat() / shortest.toFloat() >= 3.0f
                    val effectiveMaxDim = if (maxDim >= DEFAULT_FULL_MAX_DIM && isExtremeAspect) {
                        4096
                    } else {
                        maxDim
                    }
                    if (effectiveMaxDim > 0 && longest > effectiveMaxDim) {
                        val ratio = effectiveMaxDim.toFloat() / longest.toFloat()
                        var dstW = (srcW * ratio).roundToInt().coerceAtLeast(1)
                        var dstH = (srcH * ratio).roundToInt().coerceAtLeast(1)
                        val pixels = dstW.toLong() * dstH.toLong()
                        if (pixels > 12_000_000L) {
                            val pxScale = sqrt(12_000_000.0 / pixels.toDouble())
                            dstW = (dstW * pxScale).roundToInt().coerceAtLeast(1)
                            dstH = (dstH * pxScale).roundToInt().coerceAtLeast(1)
                        }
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
        if (imageDecoderResult != null && !imageDecoderResult.isRecycled) {
            return imageDecoderResult
        }

        return decodeSampledImageWithExif(item, maxDim)
    }

    private fun decodeSampledImageWithExif(item: MediaItem, maxDim: Int): Bitmap? {
        // 1. Read bounds
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsOk = runCatching {
            resolver.openInputStream(item.contentUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
        }.isSuccess
        if (!boundsOk || boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return null
        }

        // 2. Read EXIF orientation
        val exifOrientation = runCatching {
            resolver.openInputStream(item.contentUri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        // 3. Compute power-of-two sample size
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = try {
            resolver.openInputStream(item.contentUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        } ?: return null

        // 4. Apply EXIF rotation/flip and downscale precisely if still larger than maxDim
        val oriented = applyExifOrientation(decoded, exifOrientation)
        return scaleDownIfNeeded(oriented, maxDim)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (maxDim <= 0) return 1
        var inSampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= maxDim) {
            inSampleSize *= 2
            longest /= 2
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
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
            else -> return bitmap
        }
        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) {
                bitmap.recycle()
            }
            rotated
        } catch (_: OutOfMemoryError) {
            bitmap
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        if (maxDim <= 0) return bitmap
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val dstW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val dstH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
            if (scaled != bitmap) {
                bitmap.recycle()
            }
            scaled
        } catch (_: OutOfMemoryError) {
            bitmap
        }
    }

    private fun thumbKey(item: MediaItem, sizePx: Int): String {
        return "t_${item.contentUri}_${item.dateTakenMillis}_${item.sizeBytes}_$sizePx"
    }

    private fun fullKey(item: MediaItem, maxDim: Int): String {
        return "f_${item.contentUri}_${item.dateTakenMillis}_${item.sizeBytes}_$maxDim"
    }

    companion object {
        const val DEFAULT_THUMB_SIZE = 360
        const val DEFAULT_FULL_MAX_DIM = 2560
        private const val MAX_ANIMATED_DIM = 1920
        private const val LONG_IMAGE_MAX_TILE_WIDTH = 1440
        private const val LONG_IMAGE_STRIP_HEIGHT = 2048
        private const val LONG_IMAGE_MAX_TOTAL_PIXELS = 24_000_000L
        private const val MAX_LONG_IMAGE_TILES = 24
    }
}
