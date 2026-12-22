package org.avium.gallery.data

import android.app.PendingIntent
import android.content.ClipData
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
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
import kotlin.math.roundToInt

class MediaRepository(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    private val mediaProjection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.MIME_TYPE,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.MediaColumns.DATE_TAKEN,
        MediaStore.MediaColumns.DATE_MODIFIED,
        MediaStore.MediaColumns.DATE_ADDED,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.WIDTH,
        MediaStore.MediaColumns.HEIGHT,
        MediaStore.MediaColumns.DURATION,
        MediaStore.MediaColumns.BUCKET_ID,
        MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        MediaStore.MediaColumns.IS_FAVORITE,
        MediaStore.MediaColumns.IS_TRASHED,
        MediaStore.MediaColumns.RELATIVE_PATH,
        MediaStore.MediaColumns.ORIENTATION,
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
        } catch (_: SecurityException) {
            // Permission not granted yet; observer will be re-registered on refresh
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
        queryMediaStore(trashedOnly = false, mimeFilter = mimeFilter)
    }

    suspend fun loadTrashedMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        queryMediaStore(trashedOnly = true, mimeFilter = MediaMimeFilter.ALL)
    }

    private fun queryMediaStore(
        trashedOnly: Boolean,
        mimeFilter: MediaMimeFilter,
    ): List<MediaItem> {
        val collection = MediaStore.Files.getContentUri("external")
        val selection = when (mimeFilter) {
            MediaMimeFilter.ALL ->
                "(${MediaStore.Files.FileColumns.MEDIA_TYPE} = ? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?)"
            MediaMimeFilter.IMAGES_ONLY ->
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?"
            MediaMimeFilter.VIDEOS_ONLY ->
                "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?"
        }
        val selectionArgs = when (mimeFilter) {
            MediaMimeFilter.ALL -> arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
            )
            MediaMimeFilter.IMAGES_ONLY -> arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            )
            MediaMimeFilter.VIDEOS_ONLY -> arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
            )
        }

        val queryArgs = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaStore.MediaColumns.DATE_TAKEN} DESC, ${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_EXCLUDE)
            putInt(
                MediaStore.QUERY_ARG_MATCH_TRASHED,
                if (trashedOnly) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE,
            )
        }

        val results = ArrayList<MediaItem>(256)
        try {
            resolver.query(collection, mediaProjection, queryArgs, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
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
                val relPathCol = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                val orientCol = cursor.getColumnIndex(MediaStore.MediaColumns.ORIENTATION)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val mediaType = cursor.getInt(typeCol)
                    val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val contentUri = ContentUris.withAppendedId(
                        if (isVideo) {
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        } else {
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        },
                        id,
                    )
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    val mimeType = if (mimeCol >= 0) {
                        cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*"
                    } else {
                        if (isVideo) "video/*" else "image/*"
                    }
                    val dateTakenRaw = if (dateTakenCol >= 0) cursor.getLong(dateTakenCol) else 0L
                    val dateModSec = if (dateModCol >= 0) cursor.getLong(dateModCol) else 0L
                    val dateAddedSec = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                    val dateTakenMillis = when {
                        dateTakenRaw >= 100_000_000_000L -> dateTakenRaw
                        dateTakenRaw > 0L -> dateTakenRaw * 1000L
                        dateModSec > 0L -> dateModSec * 1000L
                        dateAddedSec > 0L -> dateAddedSec * 1000L
                        else -> 0L
                    }
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val width = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    val bucketId = if (bucketIdCol >= 0) cursor.getLong(bucketIdCol) else 0L
                    val bucketName = if (bucketNameCol >= 0) {
                        cursor.getString(bucketNameCol)?.takeIf { it.isNotBlank() } ?: "Other"
                    } else {
                        "Other"
                    }
                    val isFavorite = favCol >= 0 && cursor.getInt(favCol) == 1
                    val isTrashed = trashCol >= 0 && cursor.getInt(trashCol) == 1
                    val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                    val orientation = if (orientCol >= 0) cursor.getInt(orientCol) else 0

                    results.add(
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
                            relativePath = relativePath,
                            orientation = orientation,
                        ),
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }

        results.sortByDescending { it.dateTakenMillis }
        return results
    }

    suspend fun resolveExternalUri(uri: Uri, explicitMime: String? = null): MediaItem? =
        withContext(Dispatchers.IO) {
            val resolvedMime = explicitMime?.takeIf { it.isNotBlank() && it != "*/*" }
                ?: runCatching { resolver.getType(uri) }.getOrNull()
                ?: guessMimeFromUri(uri)
            val isVideo = resolvedMime.startsWith("video/", ignoreCase = true)

            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Media"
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
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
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
            return@withContext ExifDetails(width = item.width, height = item.height)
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
                val exifWidth = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                val exifHeight = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)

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

    fun createFavoritePendingIntent(items: List<MediaItem>, favorite: Boolean): PendingIntent? {
        val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
            .map { it.contentUri }
        if (uris.isEmpty()) return null
        return runCatching { MediaStore.createFavoriteRequest(resolver, uris, favorite) }.getOrNull()
    }

    fun createTrashPendingIntent(items: List<MediaItem>, trashed: Boolean): PendingIntent? {
        val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
            .map { it.contentUri }
        if (uris.isEmpty()) return null
        return runCatching { MediaStore.createTrashRequest(resolver, uris, trashed) }.getOrNull()
    }

    fun createDeletePendingIntent(items: List<MediaItem>): PendingIntent? {
        val uris = items.filter { !it.isExternalOnly && isMediaStoreMediaUri(it.contentUri) }
            .map { it.contentUri }
        if (uris.isEmpty()) return null
        return runCatching { MediaStore.createDeleteRequest(resolver, uris) }.getOrNull()
    }

    private fun isMediaStoreMediaUri(uri: Uri): Boolean {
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
            val sorted = bucketItems.sortedByDescending { it.dateTakenMillis }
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

        val sameYearFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val otherYearFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

        val map = LinkedHashMap<String, MutableList<MediaItem>>()
        val titles = HashMap<String, String>()

        val todayLabel = context.getString(R.string.date_today)
        val yesterdayLabel = context.getString(R.string.date_yesterday)

        for (item in items) {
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
            else -> "image/jpeg"
        }
    }
}
