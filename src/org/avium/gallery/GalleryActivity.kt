package org.avium.gallery

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.avium.gallery.data.GalleryMode
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.MediaMimeFilter
import org.avium.gallery.ui.AviumGalleryApp
import org.avium.gallery.ui.GalleryViewModel
import org.avium.gallery.ui.theme.AviumGalleryTheme

class GalleryActivity : ComponentActivity() {

    private lateinit var viewModel: GalleryViewModel

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        syncPermissions()
        val hasAccess = hasAnyMediaPermission().first
        if (!hasAccess && isMediaPermissionPermanentlyDenied()) {
            Toast.makeText(
                this,
                getString(R.string.msg_permission_permanently_denied),
                Toast.LENGTH_LONG,
            ).show()
            openAppSettings()
        }
    }

    private val mediaRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onPendingRequestResult(result.resultCode == Activity.RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as GalleryApplication
        viewModel = ViewModelProvider(this, GalleryViewModel.Factory(app))[GalleryViewModel::class.java]

        if (savedInstanceState == null) {
            handleIncomingIntent(intent, fromNewIntent = false)
        } else {
            setShowWhenLocked(viewModel.uiState.value.isSecureLockscreenSession)
        }
        if (isFinishing) return
        syncPermissions()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.pendingRequest) {
                val req = uiState.pendingRequest ?: return@LaunchedEffect
                try {
                    mediaRequestLauncher.launch(
                        IntentSenderRequest.Builder(req.intentSender).build(),
                    )
                } catch (_: Exception) {
                    viewModel.onPendingRequestResult(false)
                }
            }

            AviumGalleryTheme {
                AviumGalleryApp(
                    viewModel = viewModel,
                    onRequestPermissions = ::requestMediaPermissions,
                    onOpenAppSettings = ::openAppSettings,
                    onShareItems = ::shareItems,
                    onSetWallpaper = ::setAsWallpaper,
                    onPickComplete = ::returnPickedItems,
                    onEditComplete = ::returnEditedItem,
                    onCloseActivity = ::finish,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncPermissions()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, fromNewIntent = true)
    }

    private fun handleIncomingIntent(intent: Intent?, fromNewIntent: Boolean) {
        if (intent == null) return
        val action = intent.action
        val dataUri = intent.data
        val mimeType = intent.type ?: runCatching { intent.resolveType(this) }.getOrNull()
        val extraMimes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
        val hasPermission = hasAnyMediaPermission().first

        val isSecureReview = action == ACTION_PROVIDER_REVIEW_SECURE
        val isDirectoryView = mimeType.equals("vnd.android.cursor.dir/image", ignoreCase = true) ||
            mimeType.equals("vnd.android.cursor.dir/video", ignoreCase = true)
        val allowShowWhenLocked = isSecureReview && dataUri != null && !isDirectoryView
        setShowWhenLocked(allowShowWhenLocked)

        if (isSecureReview && !allowShowWhenLocked) {
            finish()
            return
        }

        when (action) {
            Intent.ACTION_EDIT -> {
                if (dataUri != null) {
                    viewModel.openExternalEditUri(
                        uri = dataUri,
                        explicitMime = mimeType,
                        closeOnExit = true,
                    )
                } else {
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            }

            Intent.ACTION_VIEW,
            ACTION_CAMERA_REVIEW,
            ACTION_PROVIDER_REVIEW,
            ACTION_PROVIDER_REVIEW_SECURE -> {
                if (dataUri != null && !isDirectoryView) {
                    viewModel.openExternalViewUri(
                        uri = dataUri,
                        explicitMime = mimeType,
                        hasPermission = hasPermission,
                        closeOnExit = true,
                        secureSingleOnly = isSecureReview,
                    )
                } else if (fromNewIntent) {
                    viewModel.resetToNormalHome(hasPermission)
                } else {
                    viewModel.configureLaunchMode(GalleryMode.NORMAL, MediaMimeFilter.ALL)
                }
            }

            Intent.ACTION_PICK,
            Intent.ACTION_GET_CONTENT -> {
                val allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
                val filter = parseMimeFilter(mimeType, extraMimes)
                viewModel.configureLaunchMode(
                    mode = if (allowMultiple) GalleryMode.PICK_MULTIPLE else GalleryMode.PICK_SINGLE,
                    mimeFilter = filter,
                )
                if (hasPermission) {
                    viewModel.refreshMedia()
                }
            }

            else -> {
                if (fromNewIntent) {
                    viewModel.resetToNormalHome(hasPermission)
                } else {
                    viewModel.configureLaunchMode(GalleryMode.NORMAL, MediaMimeFilter.ALL)
                }
            }
        }
    }

    private fun parseMimeFilter(mime: String?, extraMimes: Array<String>? = null): MediaMimeFilter {
        if (!extraMimes.isNullOrEmpty()) {
            val wantsImages = extraMimes.any {
                it.startsWith("image/", ignoreCase = true) ||
                    it.equals("vnd.android.cursor.dir/image", ignoreCase = true) ||
                    it == "*/*"
            }
            val wantsVideos = extraMimes.any {
                it.startsWith("video/", ignoreCase = true) ||
                    it.equals("vnd.android.cursor.dir/video", ignoreCase = true) ||
                    it == "*/*"
            }
            return when {
                wantsImages && !wantsVideos -> MediaMimeFilter.IMAGES_ONLY
                wantsVideos && !wantsImages -> MediaMimeFilter.VIDEOS_ONLY
                else -> MediaMimeFilter.ALL
            }
        }
        if (mime.isNullOrBlank()) return MediaMimeFilter.ALL
        return when {
            mime.startsWith("image/", ignoreCase = true) ||
                mime.equals("vnd.android.cursor.dir/image", ignoreCase = true) ->
                MediaMimeFilter.IMAGES_ONLY
            mime.startsWith("video/", ignoreCase = true) ||
                mime.equals("vnd.android.cursor.dir/video", ignoreCase = true) ->
                MediaMimeFilter.VIDEOS_ONLY
            else -> MediaMimeFilter.ALL
        }
    }

    private fun hasAnyMediaPermission(): Pair<Boolean, Boolean> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val images = isGranted(Manifest.permission.READ_MEDIA_IMAGES)
            val video = isGranted(Manifest.permission.READ_MEDIA_VIDEO)
            val visualSelected = isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            val fullAccess = images || video
            val anyAccess = fullAccess || visualSelected
            val partialOnly = !fullAccess && visualSelected
            anyAccess to partialOnly
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val fullAccess = isGranted(Manifest.permission.READ_MEDIA_IMAGES) ||
                isGranted(Manifest.permission.READ_MEDIA_VIDEO)
            fullAccess to false
        } else {
            val legacy = isGranted(Manifest.permission.READ_EXTERNAL_STORAGE)
            legacy to false
        }
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun syncPermissions() {
        val (hasAccess, isPartial) = hasAnyMediaPermission()
        viewModel.updatePermissionStatus(hasPermission = hasAccess, isPartial = isPartial)
    }

    private fun coreMediaPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun isMediaPermissionPermanentlyDenied(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_MEDIA_PERM_REQUESTED, false)) return false
        return coreMediaPermissions().none { shouldShowRequestPermissionRationale(it) }
    }

    private fun requestMediaPermissions() {
        if (!hasAnyMediaPermission().first && isMediaPermissionPermanentlyDenied()) {
            Toast.makeText(
                this,
                getString(R.string.msg_permission_permanently_denied),
                Toast.LENGTH_LONG,
            ).show()
            openAppSettings()
            return
        }
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MEDIA_PERM_REQUESTED, true)
            .apply()
        val permissions = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
            )
        }
        permissionLauncher.launch(permissions)
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        runCatching { startActivity(intent) }
    }

    private fun shareItems(items: List<MediaItem>) {
        val chooser = viewModel.repository.buildShareIntent(items) ?: return
        runCatching { startActivity(chooser) }
    }

    private fun setAsWallpaper(item: MediaItem) {
        if (item.contentUri.scheme == ContentResolver.SCHEME_CONTENT) {
            val cropAndSetStarted = runCatching {
                val cropIntent = WallpaperManager.getInstance(this)
                    .getCropAndSetWallpaperIntent(item.contentUri)
                cropIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(cropIntent)
            }.isSuccess
            if (cropAndSetStarted) return

            val attachIntent = viewModel.repository.buildWallpaperIntent(item)
            val hasHandler = runCatching {
                attachIntent.resolveActivity(packageManager) != null
            }.getOrDefault(false)
            if (hasHandler) {
                val startedChooser = runCatching {
                    startActivity(
                        Intent.createChooser(attachIntent, getString(R.string.action_set_wallpaper)),
                    )
                }.isSuccess
                if (startedChooser) return
            }
        }

        // Fallback: set directly via WallpaperManager
        lifecycleScope.launch {
            val bitmap = viewModel.thumbnailCache.loadFullBitmap(item, 2560)
            if (bitmap != null && !bitmap.isRecycled) {
                val applied = withContext(Dispatchers.IO) {
                    runCatching {
                        val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                            bitmap.copy(Bitmap.Config.ARGB_8888, false)
                        } else {
                            bitmap
                        }
                        try {
                            WallpaperManager.getInstance(this@GalleryActivity).setBitmap(safeBitmap)
                        } finally {
                            if (safeBitmap !== bitmap) {
                                safeBitmap.recycle()
                            }
                        }
                    }.isSuccess
                }
                viewModel.showSnackbar(
                    getString(if (applied) R.string.msg_wallpaper_set else R.string.msg_wallpaper_failed),
                )
            } else {
                viewModel.showSnackbar(getString(R.string.msg_wallpaper_failed))
            }
        }
    }

    private fun returnPickedItems(items: List<MediaItem>) {
        if (items.isEmpty()) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        val resultIntent = Intent().apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (items.size == 1) {
                data = items.first().contentUri
            } else {
                val first = items.first().contentUri
                val clip = ClipData.newUri(contentResolver, "Selected media", first)
                for (i in 1 until items.size) {
                    clip.addItem(ClipData.Item(items[i].contentUri))
                }
                clipData = clip
                data = first
            }
        }
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    private fun returnEditedItem(savedUri: Uri) {
        Toast.makeText(applicationContext, getString(R.string.msg_saved_copy), Toast.LENGTH_SHORT).show()
        val resultIntent = Intent().apply {
            data = savedUri
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    companion object {
        private const val ACTION_CAMERA_REVIEW = "com.android.camera.action.REVIEW"
        private const val ACTION_PROVIDER_REVIEW = "android.provider.action.REVIEW"
        private const val ACTION_PROVIDER_REVIEW_SECURE = "android.provider.action.REVIEW_SECURE"
        private const val PREFS_NAME = "avium_gallery_prefs"
        private const val KEY_MEDIA_PERM_REQUESTED = "media_perm_requested"
    }
}
