package org.avium.gallery.data

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.database.ContentObserver
import android.database.Cursor
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.format.DateFormat as AndroidDateFormat
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import org.avium.gallery.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface MediaOpResult {
    data class Success(val count: Int) : MediaOpResult
    data class NeedsPermission(val intentSender: IntentSender) : MediaOpResult
    data object Failed : MediaOpResult
}

class MediaRepository(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    private val imageProjection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.MIME_TYPE,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.DATE_ADDED,
        MediaStore.Images.Media.SIZE,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
        MediaStore.Images.Media.BUCKET_ID,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Images.Media.IS_FAVORITE,
        MediaStore.Images.Media.IS_TRASHED,
        MediaStore.Images.Media.DATE_EXPIRES,
        MediaStore.Images.Media.RELATIVE_PATH,
        MediaStore.Images.Media.ORIENTATION,
    )

    private val videoProjection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.MIME_TYPE,
        MediaStore.Video.Media.DATE_TAKEN,
        MediaStore.Video.Media.DATE_MODIFIED,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.WIDTH,
        MediaStore.Video.Media.HEIGHT,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.BUCKET_ID,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Video.Media.IS_FAVORITE,
        MediaStore.Video.Media.IS_TRASHED,
        MediaStore.Video.Media.DATE_EXPIRES,
        MediaStore.Video.Media.RELATIVE_PATH,
        MediaStore.Video.Media.ORIENTATION,
    )

    fun observeMediaChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        try {
            resolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
            resolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to register MediaStore observer yet", e)
        }
        awaitClose {
            try {
                resolver.unregisterContentObserver(observer)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun loadActiveMedia(
        mimeFilter: MediaMimeFilter = MediaMimeFilter.ALL,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        queryCollections(trashedOnly = false, mimeFilter = mimeFilter)
    }

    suspend fun loadTrashedMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        queryCollections(trashedOnly = true, mimeFilter = MediaMimeFilter.ALL)
    }

    private fun queryCollections(
        trashedOnly: Boolean,
        mimeFilter: MediaMimeFilter,
    ): List<MediaItem> {
        val results = ArrayList<MediaItem>(256)
        if (mimeFilter != MediaMimeFilter.VIDEOS_ONLY) {
            querySingleCollection(
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection = imageProjection,
                isVideo = false,
                trashedOnly = trashedOnly,
                out = results,
            )
        }
        if (mimeFilter != MediaMimeFilter.IMAGES_ONLY) {
            querySingleCollection(
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection = videoProjection,
                isVideo = true,
                trashedOnly = trashedOnly,
                out = results,
            )
        }
        results.sortWith(
            compareByDescending<MediaItem> { it.dateTakenMillis }
                .thenByDescending { it.id },
        )
        return results
    }

    private fun querySingleCollection(
        collectionUri: Uri,
        projection: Array<String>,
        isVideo: Boolean,
        trashedOnly: Boolean,
        out: MutableList<MediaItem>,
    ) {
        val queryArgs = Bundle().apply {
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns._ID),
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
            )
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
            putInt(
                MediaStore.QUERY_ARG_MATCH_TRASHED,
                if (trashedOnly) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE,
            )
        }

        try {
            resolver.query(collectionUri, projection, queryArgs, null)?.use { cursor ->
                readMediaItemsFromCursor(
                    cursor = cursor,
                    collectionUri = collectionUri,
                    isVideo = isVideo,
                    out = out,
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission denied querying $collectionUri (trashed=$trashedOnly)", e)
        } catch (e: Exception) {
            Log.w(TAG, "Failed querying $collectionUri (trashed=$trashedOnly)", e)
        }
    }

    private fun readMediaItemsFromCursor(
        cursor: Cursor,
        collectionUri: Uri,
        isVideo: Boolean,
        out: MutableList<MediaItem>,
    ) {
        val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
        if (idCol < 0) return
        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
        val dateTakenCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
        val dateModCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
        val dateAddedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
        val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
        val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
        val durationCol = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
        val bucketIdCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
        val bucketNameCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
        val favCol = cursor.getColumnIndex(MediaStore.MediaColumns.IS_FAVORITE)
        val trashCol = cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
        val expiresCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
        val relPathCol = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
        val orientCol = cursor.getColumnIndex(MediaStore.MediaColumns.ORIENTATION)
        val otherAlbumLabel = context.getString(R.string.album_other)

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val contentUri = ContentUris.withAppendedId(collectionUri, id)
            val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
            val mimeType = if (mimeCol >= 0) {
                cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*"
            } else {
                if (isVideo) "video/*" else "image/*"
            }
            val dateTakenRaw = if (dateTakenCol >= 0 && !cursor.isNull(dateTakenCol)) {
                cursor.getLong(dateTakenCol)
            } else {
                0L
            }
            val dateModSec = if (dateModCol >= 0 && !cursor.isNull(dateModCol)) {
                cursor.getLong(dateModCol)
            } else {
                0L
            }
            val dateAddedSec = if (dateAddedCol >= 0 && !cursor.isNull(dateAddedCol)) {
                cursor.getLong(dateAddedCol)
            } else {
                0L
            }
            val dateTakenMillis = when {
                dateTakenRaw >= 100_000_000_000L -> dateTakenRaw
                dateTakenRaw > 0L -> dateTakenRaw * 1000L
                dateModSec > 0L -> dateModSec * 1000L
                dateAddedSec > 0L -> dateAddedSec * 1000L
                else -> 0L
            }
            val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
            val rawWidth = if (widthCol >= 0 && !cursor.isNull(widthCol)) cursor.getInt(widthCol) else 0
            val rawHeight = if (heightCol >= 0 && !cursor.isNull(heightCol)) cursor.getInt(heightCol) else 0
            val orientation = if (orientCol >= 0 && !cursor.isNull(orientCol)) cursor.getInt(orientCol) else 0
            val swapDims = orientation == 90 || orientation == 270
            val width = if (swapDims) rawHeight else rawWidth
            val height = if (swapDims) rawWidth else rawHeight
            val duration = if (isVideo && durationCol >= 0 && !cursor.isNull(durationCol)) {
                cursor.getLong(durationCol)
            } else {
                0L
            }
            val bucketId = if (bucketIdCol >= 0 && !cursor.isNull(bucketIdCol)) {
                cursor.getLong(bucketIdCol)
            } else {
                0L
            }
            val bucketName = if (bucketNameCol >= 0) {
                cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() } ?: otherAlbumLabel
            } else {
                otherAlbumLabel
            }
            val isFavorite = favCol >= 0 && !cursor.isNull(favCol) && cursor.getInt(favCol) == 1
            val isTrashed = trashCol >= 0 && !cursor.isNull(trashCol) && cursor.getInt(trashCol) == 1
            val dateExpiresSec = if (expiresCol >= 0 && !cursor.isNull(expiresCol)) {
                cursor.getLong(expiresCol)
            } else {
                0L
            }
            val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""

            out.add(
                MediaItem(
                    id = id,
                    contentUri = contentUri,
                    displayName = displayName,
                    mimeType = mimeType,
                    isVideo = isVideo,
                    dateTakenMillis = dateTakenMillis,
                    sizeBytes = sizeBytes,
                    width = width,
                    height = height,
                    durationMillis = duration,
                    bucketId = bucketId,
                    bucketName = bucketName,
                    isFavorite = isFavorite,
                    isTrashed = isTrashed,
                    dateExpiresSeconds = dateExpiresSec,
                    relativePath = relativePath,
                    orientation = orientation,
                ),
            )
        }
    }

    suspend fun querySingleMediaStoreItem(uri: Uri): MediaItem? = withContext(Dispatchers.IO) {
        if (!isMediaStoreMediaUri(uri)) return@withContext null
        val path = uri.path ?: return@withContext null
        val isVideo = path.contains("/video/media/")
        val collectionUri = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val projection = if (isVideo) videoProjection else imageProjection
        val results = ArrayList<MediaItem>(1)
        try {
            resolver.query(uri, projection, null, null, null)?.use { cursor ->
                readMediaItemsFromCursor(
                    cursor = cursor,
                    collectionUri = collectionUri,
                    isVideo = isVideo,
                    out = results,
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query single MediaStore uri: $uri", e)
        }
        results.firstOrNull()
    }

    suspend fun resolveExternalUri(uri: Uri, explicitMime: String? = null): MediaItem? =
        withContext(Dispatchers.IO) {
            val resolvedMime = explicitMime?.takeIf { it.isNotBlank() && it != "*/*" }
                ?: runCatching { resolver.getType(uri) }.getOrNull()
                ?: guessMimeFromUri(uri)
            val isVideo = resolvedMime.startsWith("video/", ignoreCase = true)

            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: context.getString(R.string.media_fallback_name)
            var sizeBytes = 0L
            var dateTakenMillis = System.currentTimeMillis()
            if (uri.scheme == ContentResolver.SCHEME_FILE) {
                uri.path?.let { path ->
                    val file = File(path)
                    if (file.exists()) {
                        displayName = file.name.ifBlank { displayName }
                        sizeBytes = file.length().coerceAtLeast(0L)
                        if (file.lastModified() > 0L) {
                            dateTakenMillis = file.lastModified()
                        }
                    }
                }
            } else {
                runCatching {
                    resolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                                displayName = cursor.getString(nameIdx)
                            }
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                sizeBytes = cursor.getLong(sizeIdx)
                            }
                        }
                    }
                }
            }

            var width = 0
            var height = 0
            var duration = 0L

            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    if (rot == 90 || rot == 270) {
                        width = rawH
                        height = rawW
                    } else {
                        width = rawW
                        height = rawH
                    }
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                } catch (_: Exception) {
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                runCatching {
                    resolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeStream(stream, null, opts)
                        width = opts.outWidth.coerceAtLeast(0)
                        height = opts.outHeight.coerceAtLeast(0)
                    }
                }
                val orientation = runCatching {
                    resolver.openInputStream(uri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL,
                        )
                    }
                }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
                if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                    orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                    orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                    orientation == ExifInterface.ORIENTATION_TRANSVERSE
                ) {
                    val tmp = width
                    width = height
                    height = tmp
                }
            }

            val parsedId = runCatching { ContentUris.parseId(uri) }.getOrDefault(uri.hashCode().toLong())
            MediaItem(
                id = parsedId,
                contentUri = uri,
                displayName = displayName,
                mimeType = resolvedMime,
                isVideo = isVideo,
                dateTakenMillis = dateTakenMillis,
                sizeBytes = sizeBytes,
                width = width,
                height = height,
                durationMillis = duration,
                bucketId = -1L,
                bucketName = "",
                isFavorite = false,
                isTrashed = false,
                relativePath = "",
                isExternalOnly = true,
            )
        }

    suspend fun readExifDetails(item: MediaItem): ExifDetails = withContext(Dispatchers.IO) {
        if (item.isVideo) {
            return@withContext readVideoMetadata(item)
        }
        val originalUri = try {
            if (!item.isExternalOnly && item.contentUri.scheme == ContentResolver.SCHEME_CONTENT) {
                MediaStore.setRequireOriginal(item.contentUri)
            } else {
                item.contentUri
            }
        } catch (_: Exception) {
            item.contentUri
        }

        val stream = runCatching { resolver.openInputStream(originalUri) }.getOrNull()
            ?: runCatching { resolver.openInputStream(item.contentUri) }.getOrNull()
            ?: return@withContext ExifDetails(width = item.width, height = item.height)

        stream.use { input ->
            try {
                val exif = ExifInterface(input)
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)
                val fNumRaw = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                val fNumber = if (fNumRaw > 0.0) {
                    String.format(Locale.US, "f/%.1f", fNumRaw)
                } else {
                    null
                }
                val expRaw = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
                val exposureTime = formatExposureTime(expRaw)
                val isoRaw = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    ?: exif.getAttribute(ExifInterface.TAG_ISO_SPEED)
                val iso = isoRaw?.takeIf { it.isNotBlank() }?.let { "ISO $it" }
                val focalRaw = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                val focalLength = if (focalRaw > 0.0) {
                    String.format(Locale.US, "%.1f mm", focalRaw)
                } else {
                    null
                }
                val dateOrig = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                val latLong = exif.latLong
                val rawExifW = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                val rawExifH = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                val exifOrient = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
                val swapExif = exifOrient == ExifInterface.ORIENTATION_ROTATE_90 ||
                    exifOrient == ExifInterface.ORIENTATION_ROTATE_270 ||
                    exifOrient == ExifInterface.ORIENTATION_TRANSPOSE ||
                    exifOrient == ExifInterface.ORIENTATION_TRANSVERSE
                val exifWidth = if (swapExif) rawExifH else rawExifW
                val exifHeight = if (swapExif) rawExifW else rawExifH

                ExifDetails(
                    cameraMake = make,
                    cameraModel = model,
                    fNumber = fNumber,
                    exposureTime = exposureTime,
                    iso = iso,
                    focalLength = focalLength,
                    dateTimeOriginal = dateOrig,
                    latitude = latLong?.getOrNull(0),
                    longitude = latLong?.getOrNull(1),
                    width = if (item.width > 0) item.width else exifWidth,
                    height = if (item.height > 0) item.height else exifHeight,
                )
            } catch (_: Exception) {
                ExifDetails(width = item.width, height = item.height)
            }
        }
    }

    private fun readVideoMetadata(item: MediaItem): ExifDetails {
        var width = item.width
        var height = item.height
        var frameRate: String? = null
        var bitrate: String? = null
        var codecLabel: String? = null
        var lat: Double? = null
        var lon: Double? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, item.contentUri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rawW > 0 && rawH > 0) {
                if (rot == 90 || rot == 270) {
                    width = rawH
                    height = rawW
                } else {
                    width = rawW
                    height = rawH
                }
            }

            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toDoubleOrNull()
                ?.takeIf { it > 0.0 }
            val computedFps = if (captureFps != null) {
                captureFps
            } else {
                val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toDoubleOrNull()
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toDoubleOrNull()
                    ?: item.durationMillis.takeIf { it > 0L }?.toDouble()
                if (frameCount != null && frameCount > 0.0 && durMs != null && durMs > 0.0) {
                    frameCount / (durMs / 1000.0)
                } else {
                    null
                }
            }
            if (computedFps != null && computedFps in 1.0..1000.0) {
                val rounded = computedFps.roundToInt()
                frameRate = if (abs(computedFps - rounded) < 0.08) {
                    "$rounded fps"
                } else {
                    String.format(Locale.US, "%.1f fps", computedFps)
                }
            }

            val bps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
            if (bps != null) {
                bitrate = if (bps >= 1_000_000L) {
                    String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0)
                } else {
                    "${(bps / 1000L).coerceAtLeast(1L)} kbps"
                }
            }

            val retrieverMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?.takeIf { it.isNotBlank() }
            codecLabel = formatVideoCodecLabel(retrieverMime ?: item.mimeType)

            val locStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
            parseIso6709Location(locStr)?.let { (la, lo) ->
                lat = la
                lon = lo
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed extracting video metadata for ${item.contentUri}", e)
        } finally {
            runCatching { retriever.release() }
        }

        // Refine exact video track codec via MediaExtractor (e.g. H.265/HEVC, H.264/AVC, AV1)
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, item.contentUri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (trackMime.startsWith("video/", ignoreCase = true)) {
                    codecLabel = formatVideoCodecLabel(trackMime)
                    if (frameRate == null && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        val trackFps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE) }.getOrNull()
                        if (trackFps != null && trackFps in 1..1000) {
                            frameRate = "$trackFps fps"
                        }
                    }
                    break
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }

        return ExifDetails(
            latitude = lat,
            longitude = lon,
            width = width,
            height = height,
            frameRate = frameRate,
            bitrate = bitrate,
            videoCodec = codecLabel,
        )
    }

    private fun formatVideoCodecLabel(mime: String?): String? {
        if (mime.isNullOrBlank()) return null
        return when (mime.lowercase(Locale.US)) {
            "video/avc", "video/h264" -> "H.264 (AVC)"
            "video/hevc", "video/h265" -> "H.265 (HEVC)"
            "video/av01" -> "AV1"
            "video/x-vnd.on2.vp9", "video/vp9" -> "VP9"
            "video/x-vnd.on2.vp8", "video/vp8" -> "VP8"
            "video/mp4v-es" -> "MPEG-4"
            "video/dolby-vision" -> "Dolby Vision"
            "video/mp4" -> "MP4"
            "video/x-matroska" -> "MKV"
            "video/webm" -> "WebM"
            "video/quicktime" -> "MOV"
            else -> mime
        }
    }

    private fun parseIso6709Location(raw: String?): Pair<Double, Double>? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("([+-]\\d+(?:\\.\\d+)?)([+-]\\d+(?:\\.\\d+)?)").find(raw) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    fun sanitizeNameSegment(raw: String): String {
        val illegalChars = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|', '\r', '\n', '\t')
        return buildString(raw.length) {
            for (ch in raw) {
                if (ch !in illegalChars) append(ch)
            }
        }.trim().trim('.').take(80)
    }

    suspend fun renameMediaItem(item: MediaItem, newBaseName: String): MediaOpResult =
        withContext(Dispatchers.IO) {
            if (item.isExternalOnly || !isMediaStoreMediaUri(item.contentUri)) {
                return@withContext MediaOpResult.Failed
            }
            val cleanBase = sanitizeNameSegment(newBaseName)
            if (cleanBase.isEmpty()) return@withContext MediaOpResult.Failed
            val ext = item.displayName.substringAfterLast('.', "").trim()
            val finalName = if (ext.isNotEmpty() && !cleanBase.endsWith(".$ext", ignoreCase = true)) {
                "$cleanBase.$ext"
            } else {
                cleanBase
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
            }
            try {
                val updated = resolver.update(item.contentUri, values, null, null)
                if (updated > 0) MediaOpResult.Success(updated) else MediaOpResult.Failed
            } catch (e: RecoverableSecurityException) {
                MediaOpResult.NeedsPermission(e.userAction.actionIntent.intentSender)
            } catch (_: SecurityException) {
                val pi = runCatching {
                    MediaStore.createWriteRequest(resolver, listOf(item.contentUri))
                }.getOrNull()
                if (pi != null) MediaOpResult.NeedsPermission(pi.intentSender) else MediaOpResult.Failed
            } catch (e: Exception) {
                Log.w(TAG, "Rename failed for ${item.contentUri}", e)
                MediaOpResult.Failed
            }
        }

    private fun resolveTargetRelativePath(
        isVideo: Boolean,
        albumName: String,
        existingRelativePath: String?,
        useMoviesFallbackForVideo: Boolean = false,
    ): String {
        val existing = existingRelativePath?.trim().orEmpty()
        if (existing.isNotEmpty() && !useMoviesFallbackForVideo) {
            return if (existing.endsWith("/")) existing else "$existing/"
        }
        val cleanAlbum = sanitizeNameSegment(albumName).ifBlank { "AviumGallery" }
        val rootDir = if (isVideo && useMoviesFallbackForVideo) {
            Environment.DIRECTORY_MOVIES
        } else {
            Environment.DIRECTORY_PICTURES
        }
        return "$rootDir/$cleanAlbum/"
    }

    suspend fun moveItemsToAlbum(
        items: List<MediaItem>,
        albumName: String,
        existingRelativePath: String? = null,
    ): MediaOpResult = withContext(Dispatchers.IO) {
        val editable = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
        if (editable.isEmpty()) return@withContext MediaOpResult.Failed
        val cleanAlbum = sanitizeNameSegment(albumName)
        if (cleanAlbum.isEmpty() && existingRelativePath.isNullOrBlank()) {
            return@withContext MediaOpResult.Failed
        }
        try {
            var moved = 0
            for (item in editable) {
                val targetRel = resolveTargetRelativePath(
                    isVideo = item.isVideo,
                    albumName = cleanAlbum,
                    existingRelativePath = existingRelativePath,
                )
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, targetRel)
                }
                val rows = try {
                    resolver.update(item.contentUri, values, null, null)
                } catch (e: IllegalArgumentException) {
                    if (item.isVideo) {
                        val fallbackRel = resolveTargetRelativePath(
                            isVideo = true,
                            albumName = cleanAlbum,
                            existingRelativePath = null,
                            useMoviesFallbackForVideo = true,
                        )
                        val fallbackVals = ContentValues().apply {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, fallbackRel)
                        }
                        resolver.update(item.contentUri, fallbackVals, null, null)
                    } else {
                        throw e
                    }
                }
                if (rows > 0) moved += rows
            }
            if (moved > 0) MediaOpResult.Success(moved) else MediaOpResult.Failed
        } catch (e: RecoverableSecurityException) {
            MediaOpResult.NeedsPermission(e.userAction.actionIntent.intentSender)
        } catch (_: SecurityException) {
            val pi = runCatching {
                MediaStore.createWriteRequest(resolver, editable.map { it.contentUri })
            }.getOrNull()
            if (pi != null) MediaOpResult.NeedsPermission(pi.intentSender) else MediaOpResult.Failed
        } catch (e: Exception) {
            Log.w(TAG, "Move to album failed", e)
            MediaOpResult.Failed
        }
    }

    suspend fun copyItemsToAlbum(
        items: List<MediaItem>,
        albumName: String,
        existingRelativePath: String? = null,
    ): MediaOpResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext MediaOpResult.Failed
        val cleanAlbum = sanitizeNameSegment(albumName)
        if (cleanAlbum.isEmpty() && existingRelativePath.isNullOrBlank()) {
            return@withContext MediaOpResult.Failed
        }
        var copied = 0
        val buffer = ByteArray(64 * 1024)
        for (item in items) {
            val collectionUri = if (item.isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val safeName = item.displayName.ifBlank {
                if (item.isVideo) "VID_${System.currentTimeMillis()}.mp4" else "IMG_${System.currentTimeMillis()}.jpg"
            }
            val primaryRel = resolveTargetRelativePath(
                isVideo = item.isVideo,
                albumName = cleanAlbum,
                existingRelativePath = existingRelativePath,
            )
            var insertedUri: Uri? = null
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType.ifBlank { if (item.isVideo) "video/mp4" else "image/jpeg" })
                    put(MediaStore.MediaColumns.RELATIVE_PATH, primaryRel)
                    if (item.dateTakenMillis > 0L) {
                        put(MediaStore.MediaColumns.DATE_TAKEN, item.dateTakenMillis)
                    }
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = try {
                    resolver.insert(collectionUri, values)
                } catch (e: IllegalArgumentException) {
                    if (item.isVideo) {
                        values.put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            resolveTargetRelativePath(
                                isVideo = true,
                                albumName = cleanAlbum,
                                existingRelativePath = null,
                                useMoviesFallbackForVideo = true,
                            ),
                        )
                        resolver.insert(collectionUri, values)
                    } else {
                        throw e
                    }
                } ?: continue
                insertedUri = uri

                val input = resolver.openInputStream(item.contentUri)
                    ?: throw IllegalStateException("Unable to open source stream")
                val output = resolver.openOutputStream(uri)
                    ?: run {
                        input.close()
                        throw IllegalStateException("Unable to open destination stream")
                    }
                input.use { src ->
                    output.use { dst ->
                        while (true) {
                            val read = src.read(buffer)
                            if (read <= 0) break
                            dst.write(buffer, 0, read)
                        }
                        dst.flush()
                    }
                }
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                copied += 1
            } catch (e: Exception) {
                Log.w(TAG, "Copy to album failed for ${item.contentUri}", e)
                insertedUri?.let { pending ->
                    runCatching { resolver.delete(pending, null, null) }
                }
            }
        }
        if (copied > 0) MediaOpResult.Success(copied) else MediaOpResult.Failed
    }

    fun canManageMedia(): Boolean {
        return runCatching { MediaStore.canManageMedia(context) }.getOrDefault(false)
    }

    suspend fun tryDirectSetFavorite(items: List<MediaItem>, favorite: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (!canManageMedia()) return@withContext false
            val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
                .map { it.contentUri }
            if (uris.isEmpty()) return@withContext false
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_FAVORITE, if (favorite) 1 else 0)
            }
            try {
                var updatedCount = 0
                for (uri in uris) {
                    updatedCount += resolver.update(uri, values, null)
                }
                updatedCount > 0
            } catch (e: SecurityException) {
                Log.d(TAG, "Direct favorite update needs MediaProvider grant, falling back", e)
                false
            } catch (e: Exception) {
                Log.w(TAG, "Direct favorite update failed", e)
                false
            }
        }

    suspend fun tryDirectSetTrashed(items: List<MediaItem>, trashed: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (!canManageMedia()) return@withContext false
            val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
                .map { it.contentUri }
            if (uris.isEmpty()) return@withContext false
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_TRASHED, if (trashed) 1 else 0)
            }
            val extras = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            }
            try {
                var updatedCount = 0
                for (uri in uris) {
                    updatedCount += resolver.update(uri, values, extras)
                }
                updatedCount > 0
            } catch (e: SecurityException) {
                Log.d(TAG, "Direct trash update needs MediaProvider grant, falling back", e)
                false
            } catch (e: Exception) {
                Log.w(TAG, "Direct trash update failed", e)
                false
            }
        }

    suspend fun tryDirectDeleteForever(items: List<MediaItem>): Boolean =
        withContext(Dispatchers.IO) {
            if (!canManageMedia()) return@withContext false
            val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
                .map { it.contentUri }
            if (uris.isEmpty()) return@withContext false
            val extras = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            }
            try {
                var deletedCount = 0
                for (uri in uris) {
                    deletedCount += resolver.delete(uri, extras)
                }
                deletedCount > 0
            } catch (e: SecurityException) {
                Log.d(TAG, "Direct delete needs MediaProvider grant, falling back", e)
                false
            } catch (e: Exception) {
                Log.w(TAG, "Direct delete failed", e)
                false
            }
        }

    suspend fun createFavoritePendingIntent(items: List<MediaItem>, favorite: Boolean): PendingIntent? =
        withContext(Dispatchers.IO) {
            val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
                .map { it.contentUri }
            if (uris.isEmpty()) return@withContext null
            runCatching { MediaStore.createFavoriteRequest(resolver, uris, favorite) }
                .onFailure { Log.w(TAG, "createFavoriteRequest failed", it) }
                .getOrNull()
        }

    suspend fun createTrashPendingIntent(items: List<MediaItem>, trashed: Boolean): PendingIntent? =
        withContext(Dispatchers.IO) {
            val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
                .map { it.contentUri }
            if (uris.isEmpty()) return@withContext null
            runCatching { MediaStore.createTrashRequest(resolver, uris, trashed) }
                .onFailure { Log.w(TAG, "createTrashRequest failed", it) }
                .getOrNull()
        }

    suspend fun createDeletePendingIntent(items: List<MediaItem>): PendingIntent? =
        withContext(Dispatchers.IO) {
            val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
                .map { it.contentUri }
            if (uris.isEmpty()) return@withContext null
            runCatching { MediaStore.createDeleteRequest(resolver, uris) }
                .onFailure { Log.w(TAG, "createDeleteRequest failed", it) }
                .getOrNull()
        }

    fun isMediaStoreMediaUri(uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority != MediaStore.AUTHORITY) {
            return false
        }
        val path = uri.path ?: return false
        return path.contains("/images/media/") || path.contains("/video/media/")
    }

    fun buildAlbums(items: List<MediaItem>): List<Album> {
        if (items.isEmpty()) return emptyList()
        val grouped = items.groupBy { it.bucketId }
        val albums = grouped.map { (bucketId, bucketItems) ->
            val sorted = bucketItems.sortedWith(
                compareByDescending<MediaItem> { it.dateTakenMillis }
                    .thenByDescending { it.id },
            )
            Album(
                id = bucketId,
                name = sorted.first().bucketName,
                coverItem = sorted.first(),
                count = sorted.size,
                items = sorted,
            )
        }
        return albums.sortedWith(
            compareBy<Album> { albumPriority(it.name) }
                .thenByDescending { it.coverItem.dateTakenMillis },
        )
    }

    fun groupByDate(items: List<MediaItem>): List<MediaDateGroup> {
        if (items.isEmpty()) return emptyList()
        val todayCal = Calendar.getInstance()
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val itemCal = Calendar.getInstance()

        val locale = Locale.getDefault()
        val sameYearPattern = if (locale.language.equals("zh", ignoreCase = true)) {
            "M\u6708d\u65e5 EEE"
        } else {
            AndroidDateFormat.getBestDateTimePattern(locale, "MMMdEEE")
        }
        val otherYearPattern = if (locale.language.equals("zh", ignoreCase = true)) {
            "yyyy\u5e74M\u6708d\u65e5"
        } else {
            AndroidDateFormat.getBestDateTimePattern(locale, "yyyyMMMd")
        }
        val sameYearFmt = SimpleDateFormat(sameYearPattern, locale)
        val otherYearFmt = SimpleDateFormat(otherYearPattern, locale)

        val map = LinkedHashMap<String, MutableList<MediaItem>>()
        val titles = HashMap<String, String>()

        val todayLabel = context.getString(R.string.date_today)
        val yesterdayLabel = context.getString(R.string.date_yesterday)
        val unknownLabel = context.getString(R.string.info_unknown)

        for (item in items) {
            if (item.dateTakenMillis <= 0L) {
                val key = "unknown_date"
                if (!titles.containsKey(key)) {
                    titles[key] = unknownLabel
                }
                map.getOrPut(key) { ArrayList() }.add(item)
                continue
            }
            itemCal.timeInMillis = item.dateTakenMillis
            val year = itemCal.get(Calendar.YEAR)
            val dayOfYear = itemCal.get(Calendar.DAY_OF_YEAR)
            val key = "$year-$dayOfYear"

            if (!titles.containsKey(key)) {
                titles[key] = when {
                    year == todayCal.get(Calendar.YEAR) && dayOfYear == todayCal.get(Calendar.DAY_OF_YEAR) ->
                        todayLabel
                    year == yesterdayCal.get(Calendar.YEAR) && dayOfYear == yesterdayCal.get(Calendar.DAY_OF_YEAR) ->
                        yesterdayLabel
                    year == todayCal.get(Calendar.YEAR) ->
                        sameYearFmt.format(Date(item.dateTakenMillis))
                    else ->
                        otherYearFmt.format(Date(item.dateTakenMillis))
                }
            }
            map.getOrPut(key) { ArrayList() }.add(item)
        }

        return map.entries.map { (key, list) ->
            MediaDateGroup(
                key = key,
                title = titles[key] ?: key,
                items = list,
            )
        }
    }

    fun buildShareIntent(items: List<MediaItem>): Intent? {
        val shareable = items.filter { it.contentUri.scheme != ContentResolver.SCHEME_FILE }
        if (shareable.isEmpty()) return null
        val uris = ArrayList(shareable.map { it.contentUri })
        val mime = when {
            shareable.all { !it.isVideo } -> "image/*"
            shareable.all { it.isVideo } -> "video/*"
            else -> "*/*"
        }
        val clip = ClipData.newUri(resolver, "Shared media", uris.first()).apply {
            for (i in 1 until uris.size) {
                addItem(ClipData.Item(uris[i]))
            }
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = shareable.first().mimeType.ifBlank { mime }
                putExtra(Intent.EXTRA_STREAM, uris.first())
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        return Intent.createChooser(intent, context.getString(R.string.msg_share_chooser))
    }

    fun buildWallpaperIntent(item: MediaItem): Intent {
        return Intent(Intent.ACTION_ATTACH_DATA).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(item.contentUri, item.mimeType.ifBlank { "image/*" })
            putExtra("mimeType", item.mimeType.ifBlank { "image/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun albumPriority(name: String): Int {
        return when {
            name.equals("Camera", ignoreCase = true) -> 0
            name.equals("Screenshots", ignoreCase = true) -> 1
            name.equals("AviumGallery", ignoreCase = true) -> 2
            name.equals("Pictures", ignoreCase = true) -> 3
            name.equals("Download", ignoreCase = true) || name.equals("Downloads", ignoreCase = true) -> 4
            else -> 10
        }
    }

    private fun formatExposureTime(seconds: Double): String? {
        if (seconds <= 0.0) return null
        return if (seconds < 1.0) {
            val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            "1/$denom s"
        } else {
            String.format(Locale.US, "%.1f s", seconds)
        }
    }

    private fun guessMimeFromUri(uri: Uri): String {
        val lower = uri.toString().lowercase(Locale.US)
        return when {
            lower.endsWith(".mp4") -> "video/mp4"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mov") -> "video/quicktime"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".heic") || lower.endsWith(".heif") -> "image/heif"
            lower.endsWith(".avif") -> "image/avif"
            else -> "image/jpeg"
        }
    }

    companion object {
        private const val TAG = "MediaRepository"
    }
}
