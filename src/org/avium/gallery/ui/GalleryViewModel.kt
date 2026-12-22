package org.avium.gallery.ui

import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.avium.gallery.GalleryApplication
import org.avium.gallery.R
import org.avium.gallery.data.Album
import org.avium.gallery.data.GalleryMode
import org.avium.gallery.data.MediaDateGroup
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.MediaMimeFilter
import org.avium.gallery.data.MediaOpResult
import org.avium.gallery.data.MediaRepository
import org.avium.gallery.data.SmartAlbumType
import org.avium.gallery.data.ThumbnailCache
import java.util.Calendar
import java.util.Locale

enum class BottomTab {
    PHOTOS,
    ALBUMS,
    FAVORITES,
}

enum class PendingMediaAction {
    FAVORITE,
    UNFAVORITE,
    TRASH,
    RESTORE,
    DELETE_FOREVER,
    RENAME,
    MOVE_TO_ALBUM,
}

data class PendingMediaRequest(
    val intentSender: IntentSender,
    val action: PendingMediaAction,
    val targetItems: List<MediaItem> = emptyList(),
    val renameTargetName: String? = null,
    val albumTargetName: String? = null,
    val albumTargetRelativePath: String? = null,
)

data class GallerySnackbar(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val undoTrashItems: List<MediaItem>? = null,
    val durationMillis: Long = 3500L,
)

data class AlbumDestination(
    val title: String,
    val bucketId: Long? = null,
    val smartType: SmartAlbumType? = null,
)

data class ViewerSession(
    val sessionId: Long = System.nanoTime(),
    val items: List<MediaItem>,
    val initialIndex: Int,
    val isTrashViewer: Boolean = false,
    val isSecureMode: Boolean = false,
)

data class GalleryUiState(
    val mode: GalleryMode = GalleryMode.NORMAL,
    val mimeFilter: MediaMimeFilter = MediaMimeFilter.ALL,
    val hasMediaPermission: Boolean = false,
    val isPartialPermission: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOpeningExternalUri: Boolean = false,
    val isSecureLockscreenSession: Boolean = false,
    val allMedia: List<MediaItem> = emptyList(),
    val dateGroups: List<MediaDateGroup> = emptyList(),
    val favoriteMedia: List<MediaItem> = emptyList(),
    val favoriteGroups: List<MediaDateGroup> = emptyList(),
    val trashedMedia: List<MediaItem> = emptyList(),
    val albums: List<Album> = emptyList(),
    val hiddenAlbums: List<Album> = emptyList(),
    val hiddenBucketIds: Set<Long> = emptySet(),
    val hideHiddenFromPhotos: Boolean = true,
    val videosCount: Int = 0,
    val screenshotsCount: Int = 0,
    val selectedTab: BottomTab = BottomTab.PHOTOS,
    val gridColumns: Int = 3,
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<MediaItem> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val openAlbum: AlbumDestination? = null,
    val openAlbumItems: List<MediaItem> = emptyList(),
    val openAlbumGroups: List<MediaDateGroup> = emptyList(),
    val viewerSession: ViewerSession? = null,
    val editingItem: MediaItem? = null,
    val pendingRequest: PendingMediaRequest? = null,
    val snackbar: GallerySnackbar? = null,
    val closeActivityOnViewerExit: Boolean = false,
    val closeActivityOnEditorExit: Boolean = false,
    val shouldCloseActivity: Boolean = false,
)

private data class DerivedMediaSnapshot(
    val visibleMedia: List<MediaItem>,
    val dateGroups: List<MediaDateGroup>,
    val favorites: List<MediaItem>,
    val favoriteGroups: List<MediaDateGroup>,
    val albums: List<Album>,
    val hiddenAlbums: List<Album>,
    val videosCount: Int,
    val screenshotsCount: Int,
    val searchResults: List<MediaItem>,
    val openAlbumItems: List<MediaItem>,
    val openAlbumGroups: List<MediaDateGroup>,
)

class GalleryViewModel(
    private val app: GalleryApplication,
) : ViewModel() {

    val repository: MediaRepository = app.mediaRepository
    val thumbnailCache: ThumbnailCache = app.thumbnailCache

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var rawActiveMedia: List<MediaItem> = emptyList()

    private val _uiState = MutableStateFlow(
        GalleryUiState(
            gridColumns = loadInitialGridColumns(),
            hiddenBucketIds = loadHiddenBucketIds(),
            hideHiddenFromPhotos = prefs.getBoolean(KEY_HIDE_HIDDEN_FROM_PHOTOS, true),
        ),
    )
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private var observerJob: Job? = null
    private var debounceRefreshJob: Job? = null
    private var refreshJob: Job? = null
    private var externalOpenJob: Job? = null
    private var searchJob: Job? = null
    private var albumComputeJob: Job? = null

    private fun loadInitialGridColumns(): Int {
        val defaultCols = if (app.resources.configuration.smallestScreenWidthDp >= 600) 4 else 3
        return prefs.getInt(KEY_GRID_COLUMNS, defaultCols).coerceIn(2, 5)
    }

    private fun loadHiddenBucketIds(): Set<Long> {
        val raw = prefs.getStringSet(KEY_HIDDEN_BUCKET_IDS, emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    private fun saveHiddenBucketIds(ids: Set<Long>) {
        prefs.edit()
            .putStringSet(KEY_HIDDEN_BUCKET_IDS, ids.map { it.toString() }.toSet())
            .apply()
    }

    fun canManageMedia(): Boolean = repository.canManageMedia()

    fun configureLaunchMode(
        mode: GalleryMode,
        mimeFilter: MediaMimeFilter,
    ) {
        _uiState.update {
            it.copy(
                mode = mode,
                mimeFilter = mimeFilter,
                isSecureLockscreenSession = false,
                selectedIds = emptySet(),
                editingItem = null,
                viewerSession = if (mode == GalleryMode.PICK_SINGLE || mode == GalleryMode.PICK_MULTIPLE) {
                    null
                } else {
                    it.viewerSession
                },
                searchActive = false,
                searchQuery = "",
                searchResults = emptyList(),
                closeActivityOnViewerExit = mode == GalleryMode.VIEW_SINGLE,
                closeActivityOnEditorExit = false,
                shouldCloseActivity = false,
            )
        }
    }

    fun resetToNormalHome(hasPermission: Boolean) {
        externalOpenJob?.cancel()
        searchJob?.cancel()
        albumComputeJob?.cancel()
        _uiState.update {
            it.copy(
                mode = GalleryMode.NORMAL,
                mimeFilter = MediaMimeFilter.ALL,
                isOpeningExternalUri = false,
                isSecureLockscreenSession = false,
                viewerSession = null,
                editingItem = null,
                openAlbum = null,
                openAlbumItems = emptyList(),
                openAlbumGroups = emptyList(),
                searchActive = false,
                searchQuery = "",
                searchResults = emptyList(),
                selectedIds = emptySet(),
                closeActivityOnViewerExit = false,
                closeActivityOnEditorExit = false,
                shouldCloseActivity = false,
            )
        }
        if (hasPermission) {
            refreshMedia()
        }
    }

    fun updatePermissionStatus(hasPermission: Boolean, isPartial: Boolean) {
        val prev = _uiState.value.hasMediaPermission
        val prevPartial = _uiState.value.isPartialPermission
        _uiState.update {
            it.copy(
                hasMediaPermission = hasPermission,
                isPartialPermission = isPartial,
            )
        }
        if (hasPermission) {
            val current = _uiState.value
            if (current.isSecureLockscreenSession) {
                return
            }
            val needObserver = !prev || observerJob == null
            if (needObserver) {
                startObservingMedia()
            }
            val inSingleExternalView = current.mode == GalleryMode.VIEW_SINGLE &&
                (current.viewerSession != null || current.editingItem != null || current.isOpeningExternalUri)
            if (!inSingleExternalView && (needObserver || prevPartial != isPartial || current.isLoading)) {
                refreshMedia()
            }
        } else {
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    private fun startObservingMedia() {
        observerJob?.cancel()
        observerJob = scope.launch {
            repository.observeMediaChanges().collectLatest {
                scheduleDebouncedRefresh()
            }
        }
    }

    private fun scheduleDebouncedRefresh() {
        debounceRefreshJob?.cancel()
        debounceRefreshJob = scope.launch {
            delay(250L)
            val current = _uiState.value
            if (!current.isOpeningExternalUri && !current.isSecureLockscreenSession && !(current.viewerSession?.isSecureMode == true)) {
                refreshMedia()
            }
        }
    }

    private suspend fun computeDerivedSnapshot(
        active: List<MediaItem>,
        trashed: List<MediaItem>,
        hiddenBucketIds: Set<Long>,
        hideHiddenFromPhotos: Boolean,
        searchActive: Boolean,
        searchQuery: String,
        openAlbum: AlbumDestination?,
    ): DerivedMediaSnapshot = withContext(Dispatchers.Default) {
        val allAlbums = repository.buildAlbums(active)
        val visibleAlbums = if (hiddenBucketIds.isEmpty()) {
            allAlbums
        } else {
            allAlbums.filter { it.id !in hiddenBucketIds }
        }
        val hiddenAlbums = if (hiddenBucketIds.isEmpty()) {
            emptyList()
        } else {
            allAlbums.filter { it.id in hiddenBucketIds }
        }
        val visibleMedia = if (hideHiddenFromPhotos && hiddenBucketIds.isNotEmpty()) {
            active.filter { it.bucketId !in hiddenBucketIds }
        } else {
            active
        }
        val dateGroups = repository.groupByDate(visibleMedia)
        val favorites = visibleMedia.filter { it.isFavorite }
        val favoriteGroups = repository.groupByDate(favorites)
        val videosCount = visibleMedia.count { it.isVideo }
        val screenshotsCount = visibleMedia.count { isScreenshotItem(it) }
        val searchResults = if (searchActive && searchQuery.isNotBlank()) {
            filteredSearchItems(visibleMedia, searchQuery)
        } else {
            emptyList()
        }
        val albumItems = if (openAlbum != null) {
            val sourcePool = if (openAlbum.bucketId != null) active else visibleMedia
            computeAlbumItems(openAlbum, sourcePool, favorites, trashed)
        } else {
            emptyList()
        }
        val albumGroups = if (openAlbum != null && openAlbum.smartType != SmartAlbumType.TRASH) {
            repository.groupByDate(albumItems)
        } else {
            emptyList()
        }
        DerivedMediaSnapshot(
            visibleMedia = visibleMedia,
            dateGroups = dateGroups,
            favorites = favorites,
            favoriteGroups = favoriteGroups,
            albums = visibleAlbums,
            hiddenAlbums = hiddenAlbums,
            videosCount = videosCount,
            screenshotsCount = screenshotsCount,
            searchResults = searchResults,
            openAlbumItems = albumItems,
            openAlbumGroups = albumGroups,
        )
    }

    fun pullToRefresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        refreshMedia()
    }

    fun refreshMedia() {
        if (_uiState.value.isSecureLockscreenSession) return
        refreshJob?.cancel()
        refreshJob = scope.launch {
            try {
                val snapshotState = _uiState.value
                val mimeFilter = snapshotState.mimeFilter
                val active = repository.loadActiveMedia(mimeFilter)
                val trashed = if (snapshotState.mode == GalleryMode.NORMAL) {
                    repository.loadTrashedMedia()
                } else {
                    emptyList()
                }
                rawActiveMedia = active
                val latest = _uiState.value
                val derived = computeDerivedSnapshot(
                    active = active,
                    trashed = trashed,
                    hiddenBucketIds = latest.hiddenBucketIds,
                    hideHiddenFromPhotos = latest.hideHiddenFromPhotos,
                    searchActive = latest.searchActive,
                    searchQuery = latest.searchQuery,
                    openAlbum = latest.openAlbum,
                )

                _uiState.update { state ->
                    val hadViewer = state.viewerSession != null
                    val updatedViewer = syncViewerSession(state.viewerSession, active, trashed)
                    val validIds = (active.map { it.id } + trashed.map { it.id }).toSet()
                    val closeNow = hadViewer && updatedViewer == null && state.closeActivityOnViewerExit
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        allMedia = derived.visibleMedia,
                        dateGroups = derived.dateGroups,
                        favoriteMedia = derived.favorites,
                        favoriteGroups = derived.favoriteGroups,
                        trashedMedia = trashed,
                        albums = derived.albums,
                        hiddenAlbums = derived.hiddenAlbums,
                        videosCount = derived.videosCount,
                        screenshotsCount = derived.screenshotsCount,
                        searchResults = derived.searchResults,
                        openAlbumItems = derived.openAlbumItems,
                        openAlbumGroups = derived.openAlbumGroups,
                        selectedIds = state.selectedIds.intersect(validIds),
                        viewerSession = updatedViewer,
                        shouldCloseActivity = state.shouldCloseActivity || closeNow,
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            }
        }
    }

    private fun syncViewerSession(
        session: ViewerSession?,
        active: List<MediaItem>,
        trashed: List<MediaItem>,
    ): ViewerSession? {
        if (session == null) return null
        if (session.isSecureMode || (session.items.size == 1 && session.items.first().isExternalOnly)) {
            return session
        }
        val sourcePool = if (session.isTrashViewer) trashed else active
        val byId = sourcePool.associateBy { it.id }
        val refreshedItems = session.items.mapNotNull { byId[it.id] }
        if (refreshedItems.isEmpty()) {
            return null
        }
        return session.copy(
            items = refreshedItems,
            initialIndex = session.initialIndex.coerceIn(0, refreshedItems.lastIndex),
        )
    }

    fun openExternalEditUri(
        uri: Uri,
        explicitMime: String?,
        closeOnExit: Boolean = true,
    ) {
        refreshJob?.cancel()
        externalOpenJob?.cancel()
        _uiState.update {
            it.copy(
                mode = GalleryMode.VIEW_SINGLE,
                mimeFilter = MediaMimeFilter.IMAGES_ONLY,
                isOpeningExternalUri = true,
                isSecureLockscreenSession = false,
                viewerSession = null,
                editingItem = null,
                searchActive = false,
                searchQuery = "",
                searchResults = emptyList(),
                selectedIds = emptySet(),
                closeActivityOnViewerExit = closeOnExit,
                closeActivityOnEditorExit = closeOnExit,
                shouldCloseActivity = false,
            )
        }
        externalOpenJob = scope.launch {
            val isMediaStoreAuthority = uri.authority == MediaStore.AUTHORITY
            val singleItem = if (isMediaStoreAuthority) {
                repository.querySingleMediaStoreItem(uri)
            } else {
                null
            }
            val resolvedItem = singleItem ?: repository.resolveExternalUri(uri, explicitMime ?: "image/*")
            if (resolvedItem != null && !resolvedItem.isVideo) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOpeningExternalUri = false,
                        editingItem = resolvedItem,
                        closeActivityOnEditorExit = closeOnExit,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOpeningExternalUri = false,
                        snackbar = GallerySnackbar(message = app.getString(R.string.msg_load_error)),
                        shouldCloseActivity = closeOnExit,
                    )
                }
            }
        }
    }

    fun openExternalViewUri(
        uri: Uri,
        explicitMime: String?,
        hasPermission: Boolean = _uiState.value.hasMediaPermission,
        closeOnExit: Boolean = true,
        secureSingleOnly: Boolean = false,
    ) {
        refreshJob?.cancel()
        debounceRefreshJob?.cancel()
        externalOpenJob?.cancel()
        searchJob?.cancel()
        albumComputeJob?.cancel()
        if (secureSingleOnly) {
            observerJob?.cancel()
            observerJob = null
            rawActiveMedia = emptyList()
        }
        _uiState.update { state ->
            if (secureSingleOnly) {
                state.copy(
                    mode = GalleryMode.VIEW_SINGLE,
                    mimeFilter = MediaMimeFilter.ALL,
                    isLoading = false,
                    isRefreshing = false,
                    isOpeningExternalUri = true,
                    isSecureLockscreenSession = true,
                    allMedia = emptyList(),
                    dateGroups = emptyList(),
                    favoriteMedia = emptyList(),
                    favoriteGroups = emptyList(),
                    trashedMedia = emptyList(),
                    albums = emptyList(),
                    hiddenAlbums = emptyList(),
                    videosCount = 0,
                    screenshotsCount = 0,
                    searchActive = false,
                    searchQuery = "",
                    searchResults = emptyList(),
                    selectedIds = emptySet(),
                    openAlbum = null,
                    openAlbumItems = emptyList(),
                    openAlbumGroups = emptyList(),
                    viewerSession = null,
                    editingItem = null,
                    pendingRequest = null,
                    snackbar = null,
                    closeActivityOnViewerExit = closeOnExit,
                    closeActivityOnEditorExit = false,
                    shouldCloseActivity = false,
                )
            } else {
                state.copy(
                    mode = GalleryMode.VIEW_SINGLE,
                    mimeFilter = MediaMimeFilter.ALL,
                    isOpeningExternalUri = true,
                    isSecureLockscreenSession = false,
                    viewerSession = null,
                    editingItem = null,
                    searchActive = false,
                    searchQuery = "",
                    searchResults = emptyList(),
                    selectedIds = emptySet(),
                    closeActivityOnViewerExit = closeOnExit,
                    closeActivityOnEditorExit = false,
                    shouldCloseActivity = false,
                )
            }
        }
        externalOpenJob = scope.launch {
            val isMediaStoreAuthority = uri.authority == MediaStore.AUTHORITY

            // Fast path: non-MediaStore URI (e.g. FileProvider from WeChat/Files) or REVIEW_SECURE
            // NEVER scans the entire media library before opening the viewer.
            if (!isMediaStoreAuthority || secureSingleOnly || !hasPermission) {
                val singleMediaStoreItem = if (isMediaStoreAuthority) {
                    repository.querySingleMediaStoreItem(uri)
                } else {
                    null
                }
                val resolvedItem = singleMediaStoreItem ?: repository.resolveExternalUri(uri, explicitMime)
                if (resolvedItem != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOpeningExternalUri = false,
                            viewerSession = ViewerSession(
                                items = listOf(resolvedItem),
                                initialIndex = 0,
                                isTrashViewer = false,
                                isSecureMode = secureSingleOnly,
                            ),
                            closeActivityOnViewerExit = closeOnExit,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOpeningExternalUri = false,
                            snackbar = GallerySnackbar(message = app.getString(R.string.msg_load_error)),
                            shouldCloseActivity = closeOnExit,
                        )
                    }
                }
                return@launch
            }

            // Unlocked MediaStore URI with permission (e.g. Camera review): allow swiping sibling bucket items
            val parsedId = runCatching { ContentUris.parseId(uri) }.getOrNull()
            var active = repository.loadActiveMedia(MediaMimeFilter.ALL)
            var matchIndex = findUriMatchIndex(active, uri, parsedId)

            // Retry briefly for freshly captured Camera media whose IS_PENDING just cleared
            if (matchIndex < 0) {
                delay(150L)
                active = repository.loadActiveMedia(MediaMimeFilter.ALL)
                matchIndex = findUriMatchIndex(active, uri, parsedId)
            }

            if (matchIndex >= 0) {
                rawActiveMedia = active
                val matched = active[matchIndex]
                val latestPrefs = _uiState.value
                val (listToBrowse, startIdx, derived) = withContext(Dispatchers.Default) {
                    val bucketItems = active.filter { it.bucketId == matched.bucketId }
                    val browse = if (bucketItems.isNotEmpty()) bucketItems else active
                    val idx = browse.indexOfFirst { it.id == matched.id }.coerceAtLeast(0)
                    val snap = computeDerivedSnapshot(
                        active = active,
                        trashed = emptyList(),
                        hiddenBucketIds = latestPrefs.hiddenBucketIds,
                        hideHiddenFromPhotos = latestPrefs.hideHiddenFromPhotos,
                        searchActive = false,
                        searchQuery = "",
                        openAlbum = null,
                    )
                    Triple(browse, idx, snap)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOpeningExternalUri = false,
                        allMedia = derived.visibleMedia,
                        dateGroups = derived.dateGroups,
                        favoriteMedia = derived.favorites,
                        favoriteGroups = derived.favoriteGroups,
                        albums = derived.albums,
                        hiddenAlbums = derived.hiddenAlbums,
                        videosCount = derived.videosCount,
                        screenshotsCount = derived.screenshotsCount,
                        viewerSession = ViewerSession(
                            items = listToBrowse,
                            initialIndex = startIdx,
                            isTrashViewer = false,
                            isSecureMode = false,
                        ),
                        closeActivityOnViewerExit = closeOnExit,
                    )
                }
            } else {
                val singleItem = repository.querySingleMediaStoreItem(uri)
                    ?: repository.resolveExternalUri(uri, explicitMime)
                if (singleItem != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOpeningExternalUri = false,
                            viewerSession = ViewerSession(
                                items = listOf(singleItem),
                                initialIndex = 0,
                                isTrashViewer = false,
                                isSecureMode = false,
                            ),
                            closeActivityOnViewerExit = closeOnExit,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOpeningExternalUri = false,
                            snackbar = GallerySnackbar(message = app.getString(R.string.msg_load_error)),
                            shouldCloseActivity = closeOnExit,
                        )
                    }
                }
            }
        }
    }

    private fun findUriMatchIndex(items: List<MediaItem>, uri: Uri, parsedId: Long?): Int {
        return items.indexOfFirst { item ->
            item.contentUri == uri || (parsedId != null && item.id == parsedId)
        }
    }

    fun selectTab(tab: BottomTab) {
        albumComputeJob?.cancel()
        _uiState.update { state ->
            state.copy(
                selectedTab = tab,
                openAlbum = null,
                openAlbumItems = emptyList(),
                openAlbumGroups = emptyList(),
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    fun setGridColumns(columns: Int) {
        val clamped = columns.coerceIn(2, 5)
        if (_uiState.value.gridColumns == clamped) return
        prefs.edit().putInt(KEY_GRID_COLUMNS, clamped).apply()
        _uiState.update { it.copy(gridColumns = clamped) }
    }

    fun toggleGridColumns() {
        val next = when (_uiState.value.gridColumns) {
            2 -> 3
            3 -> 4
            4 -> 5
            else -> 2
        }
        setGridColumns(next)
    }

    fun hideAlbum(album: Album) {
        val nextIds = _uiState.value.hiddenBucketIds + album.id
        saveHiddenBucketIds(nextIds)
        _uiState.update { it.copy(hiddenBucketIds = nextIds) }
        recomputeDerivedFromCache()
        showSnackbar(app.getString(R.string.msg_album_hidden, album.name))
    }

    fun unhideAlbum(album: Album) {
        val nextIds = _uiState.value.hiddenBucketIds - album.id
        saveHiddenBucketIds(nextIds)
        _uiState.update { it.copy(hiddenBucketIds = nextIds) }
        recomputeDerivedFromCache()
        showSnackbar(app.getString(R.string.msg_album_unhidden, album.name))
    }

    fun setHideHiddenFromPhotos(enabled: Boolean) {
        if (_uiState.value.hideHiddenFromPhotos == enabled) return
        prefs.edit().putBoolean(KEY_HIDE_HIDDEN_FROM_PHOTOS, enabled).apply()
        _uiState.update { it.copy(hideHiddenFromPhotos = enabled) }
        recomputeDerivedFromCache()
    }

    private fun recomputeDerivedFromCache() {
        scope.launch {
            val latest = _uiState.value
            val active = if (rawActiveMedia.isNotEmpty()) rawActiveMedia else latest.allMedia
            val derived = computeDerivedSnapshot(
                active = active,
                trashed = latest.trashedMedia,
                hiddenBucketIds = latest.hiddenBucketIds,
                hideHiddenFromPhotos = latest.hideHiddenFromPhotos,
                searchActive = latest.searchActive,
                searchQuery = latest.searchQuery,
                openAlbum = latest.openAlbum,
            )
            _uiState.update { state ->
                state.copy(
                    allMedia = derived.visibleMedia,
                    dateGroups = derived.dateGroups,
                    favoriteMedia = derived.favorites,
                    favoriteGroups = derived.favoriteGroups,
                    albums = derived.albums,
                    hiddenAlbums = derived.hiddenAlbums,
                    videosCount = derived.videosCount,
                    screenshotsCount = derived.screenshotsCount,
                    searchResults = derived.searchResults,
                    openAlbumItems = derived.openAlbumItems,
                    openAlbumGroups = derived.openAlbumGroups,
                )
            }
        }
    }

    fun setSearchActive(active: Boolean) {
        searchJob?.cancel()
        _uiState.update { state ->
            state.copy(
                searchActive = active,
                searchQuery = if (active) state.searchQuery else "",
                searchResults = if (active) state.searchResults else emptyList(),
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
        if (active && _uiState.value.searchQuery.isNotBlank()) {
            scheduleSearchCompute(_uiState.value.searchQuery)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        scheduleSearchCompute(query)
    }

    private fun scheduleSearchCompute(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }
        searchJob = scope.launch {
            val media = _uiState.value.allMedia
            val results = withContext(Dispatchers.Default) {
                filteredSearchItems(media, query)
            }
            if (_uiState.value.searchQuery == query) {
                _uiState.update { it.copy(searchResults = results) }
            }
        }
    }

    fun filteredSearchItems(
        allMedia: List<MediaItem> = _uiState.value.allMedia,
        rawQuery: String = _uiState.value.searchQuery,
    ): List<MediaItem> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()

        val nowCal = Calendar.getInstance()
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayMonth = nowCal.get(Calendar.MONTH) + 1
        val todayDay = nowCal.get(Calendar.DAY_OF_YEAR)

        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yestYear = yesterdayCal.get(Calendar.YEAR)
        val yestDay = yesterdayCal.get(Calendar.DAY_OF_YEAR)

        val itemCal = Calendar.getInstance()

        val yearMonthDayRegex = Regex("^(\\d{4})[-/.\u5e74](\\d{1,2})[-/.\u6708](\\d{1,2})\u65e5?$")
        val yearMonthRegex = Regex("^(\\d{4})[-/.\u5e74](\\d{1,2})\u6708?$")
        val yearOnlyRegex = Regex("^(\\d{4})\u5e74?$")
        val monthDayRegex = Regex("^(\\d{1,2})\u6708(\\d{1,2})\u65e5?$")
        val monthOnlyRegex = Regex("^(\\d{1,2})\u6708$")

        return allMedia.filter { item ->
            var calInitialized = false
            fun ensureCal(): Boolean {
                if (item.dateTakenMillis <= 0L) return false
                if (!calInitialized) {
                    itemCal.timeInMillis = item.dateTakenMillis
                    calInitialized = true
                }
                return true
            }

            tokens.all { token ->
                val lower = token.lowercase(Locale.ROOT)
                val textMatch = item.displayName.contains(token, ignoreCase = true) ||
                    item.bucketName.contains(token, ignoreCase = true) ||
                    item.relativePath.contains(token, ignoreCase = true)

                if (textMatch) return@all true

                // Media type keywords
                when (lower) {
                    "视频", "影片", "video", "videos", "mp4", "mov" ->
                        return@all item.isVideo
                    "截屏", "截图", "螢幕截圖", "截圖", "screenshot", "screenshots" ->
                        return@all isScreenshotItem(item)
                    "收藏", "最爱", "最愛", "favorite", "favorites", "fav" ->
                        return@all item.isFavorite
                    "gif", "动图", "動圖" ->
                        return@all item.mimeType.equals("image/gif", ignoreCase = true) ||
                            item.displayName.endsWith(".gif", ignoreCase = true)
                    "照片", "图片", "相片", "photo", "photos", "image", "images" ->
                        return@all !item.isVideo
                    "png" ->
                        return@all item.mimeType.equals("image/png", ignoreCase = true) ||
                            item.displayName.endsWith(".png", ignoreCase = true)
                    "jpg", "jpeg" ->
                        return@all item.mimeType.equals("image/jpeg", ignoreCase = true) ||
                            item.displayName.endsWith(".jpg", ignoreCase = true) ||
                            item.displayName.endsWith(".jpeg", ignoreCase = true)
                    "今天", "today" ->
                        return@all ensureCal() &&
                            itemCal.get(Calendar.YEAR) == todayYear &&
                            itemCal.get(Calendar.DAY_OF_YEAR) == todayDay
                    "昨天", "yesterday" ->
                        return@all ensureCal() &&
                            itemCal.get(Calendar.YEAR) == yestYear &&
                            itemCal.get(Calendar.DAY_OF_YEAR) == yestDay
                    "今年", "thisyear" ->
                        return@all ensureCal() && itemCal.get(Calendar.YEAR) == todayYear
                    "去年", "lastyear" ->
                        return@all ensureCal() && itemCal.get(Calendar.YEAR) == todayYear - 1
                    "本月", "这个月" ->
                        return@all ensureCal() &&
                            itemCal.get(Calendar.YEAR) == todayYear &&
                            (itemCal.get(Calendar.MONTH) + 1) == todayMonth
                }

                // Date patterns (2025, 2025年12月, 2025-12-24, 12月24日, 12月)
                yearMonthDayRegex.matchEntire(lower)?.let { m ->
                    val y = m.groupValues[1].toIntOrNull()
                    val mo = m.groupValues[2].toIntOrNull()
                    val d = m.groupValues[3].toIntOrNull()
                    if (y != null && mo != null && d != null && ensureCal()) {
                        return@all itemCal.get(Calendar.YEAR) == y &&
                            (itemCal.get(Calendar.MONTH) + 1) == mo &&
                            itemCal.get(Calendar.DAY_OF_MONTH) == d
                    }
                }
                yearMonthRegex.matchEntire(lower)?.let { m ->
                    val y = m.groupValues[1].toIntOrNull()
                    val mo = m.groupValues[2].toIntOrNull()
                    if (y != null && mo != null && ensureCal()) {
                        return@all itemCal.get(Calendar.YEAR) == y &&
                            (itemCal.get(Calendar.MONTH) + 1) == mo
                    }
                }
                yearOnlyRegex.matchEntire(lower)?.let { m ->
                    val y = m.groupValues[1].toIntOrNull()
                    if (y != null && y in 1970..2100 && ensureCal()) {
                        return@all itemCal.get(Calendar.YEAR) == y
                    }
                }
                monthDayRegex.matchEntire(lower)?.let { m ->
                    val mo = m.groupValues[1].toIntOrNull()
                    val d = m.groupValues[2].toIntOrNull()
                    if (mo != null && d != null && ensureCal()) {
                        return@all (itemCal.get(Calendar.MONTH) + 1) == mo &&
                            itemCal.get(Calendar.DAY_OF_MONTH) == d
                    }
                }
                monthOnlyRegex.matchEntire(lower)?.let { m ->
                    val mo = m.groupValues[1].toIntOrNull()
                    if (mo != null && mo in 1..12 && ensureCal()) {
                        return@all (itemCal.get(Calendar.MONTH) + 1) == mo
                    }
                }

                false
            }
        }
    }

    fun openBucketAlbum(album: Album) {
        val dest = AlbumDestination(title = album.name, bucketId = album.id)
        openAlbumDestination(dest)
    }

    fun openSmartAlbum(smartType: SmartAlbumType) {
        val title = when (smartType) {
            SmartAlbumType.VIDEOS -> app.getString(R.string.album_videos)
            SmartAlbumType.FAVORITES -> app.getString(R.string.album_favorites)
            SmartAlbumType.SCREENSHOTS -> app.getString(R.string.album_screenshots)
            SmartAlbumType.TRASH -> app.getString(R.string.trash_title)
        }
        val dest = AlbumDestination(title = title, smartType = smartType)
        openAlbumDestination(dest)
    }

    private fun openAlbumDestination(dest: AlbumDestination) {
        albumComputeJob?.cancel()
        val state = _uiState.value
        val immediateItems = computeAlbumItems(dest, state.allMedia, state.favoriteMedia, state.trashedMedia)
        _uiState.update { s ->
            s.copy(
                openAlbum = dest,
                openAlbumItems = immediateItems,
                openAlbumGroups = emptyList(),
                selectedIds = if (s.mode == GalleryMode.PICK_MULTIPLE) s.selectedIds else emptySet(),
            )
        }
        if (dest.smartType != SmartAlbumType.TRASH) {
            albumComputeJob = scope.launch {
                val groups = withContext(Dispatchers.Default) {
                    repository.groupByDate(immediateItems)
                }
                if (_uiState.value.openAlbum == dest) {
                    _uiState.update { it.copy(openAlbumGroups = groups) }
                }
            }
        }
    }

    fun closeAlbum() {
        albumComputeJob?.cancel()
        _uiState.update { state ->
            state.copy(
                openAlbum = null,
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    private fun computeAlbumItems(
        dest: AlbumDestination,
        allMedia: List<MediaItem>,
        favoriteMedia: List<MediaItem>,
        trashedMedia: List<MediaItem>,
    ): List<MediaItem> {
        return when (dest.smartType) {
            SmartAlbumType.VIDEOS -> allMedia.filter { it.isVideo }
            SmartAlbumType.FAVORITES -> favoriteMedia
            SmartAlbumType.SCREENSHOTS -> allMedia.filter { isScreenshotItem(it) }
            SmartAlbumType.TRASH -> trashedMedia
            null -> allMedia.filter { it.bucketId == dest.bucketId }
        }
    }

    fun itemsForAlbum(
        dest: AlbumDestination,
        state: GalleryUiState = _uiState.value,
    ): List<MediaItem> {
        return computeAlbumItems(dest, state.allMedia, state.favoriteMedia, state.trashedMedia)
    }

    fun toggleSelection(itemId: Long) {
        _uiState.update { state ->
            val next = if (itemId in state.selectedIds) {
                state.selectedIds - itemId
            } else {
                state.selectedIds + itemId
            }
            state.copy(selectedIds = next)
        }
    }

    fun selectAll(items: List<MediaItem>) {
        _uiState.update { state ->
            val allIds = items.map { it.id }.toSet()
            val next = if (state.selectedIds.containsAll(allIds) && allIds.isNotEmpty()) {
                emptySet()
            } else {
                allIds
            }
            state.copy(selectedIds = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun selectedItemsIn(items: List<MediaItem>): List<MediaItem> {
        val ids = _uiState.value.selectedIds
        return items.filter { it.id in ids }
    }

    fun openViewer(items: List<MediaItem>, startIndex: Int, isTrash: Boolean = false) {
        if (items.isEmpty()) return
        _uiState.update {
            it.copy(
                viewerSession = ViewerSession(
                    items = items,
                    initialIndex = startIndex.coerceIn(0, items.lastIndex),
                    isTrashViewer = isTrash,
                    isSecureMode = false,
                ),
            )
        }
    }

    fun updateViewerPageIndex(index: Int) {
        _uiState.update { state ->
            val session = state.viewerSession ?: return@update state
            state.copy(
                viewerSession = session.copy(
                    initialIndex = index.coerceIn(0, session.items.lastIndex.coerceAtLeast(0)),
                ),
            )
        }
    }

    fun closeViewer() {
        _uiState.update { it.copy(viewerSession = null) }
    }

    fun openEditor(item: MediaItem) {
        if (item.isVideo) return
        if (_uiState.value.viewerSession?.isSecureMode == true) return
        _uiState.update { it.copy(editingItem = item) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editingItem = null) }
    }

    fun onEditedCopySaved(savedUri: Uri, overwritten: Boolean = false) {
        scope.launch {
            _uiState.update { it.copy(editingItem = null) }
            if (overwritten) {
                thumbnailCache.evictAll()
                showSnackbar(app.getString(R.string.msg_overwritten))
            } else {
                showSnackbar(app.getString(R.string.msg_saved_copy))
            }
            delay(200L)
            val stateBefore = _uiState.value
            val active = repository.loadActiveMedia(stateBefore.mimeFilter)
            val trashed = if (stateBefore.mode == GalleryMode.NORMAL) {
                repository.loadTrashedMedia()
            } else {
                stateBefore.trashedMedia
            }
            rawActiveMedia = active
            val derived = computeDerivedSnapshot(
                active = active,
                trashed = trashed,
                hiddenBucketIds = stateBefore.hiddenBucketIds,
                hideHiddenFromPhotos = stateBefore.hideHiddenFromPhotos,
                searchActive = stateBefore.searchActive,
                searchQuery = stateBefore.searchQuery,
                openAlbum = stateBefore.openAlbum,
            )
            val savedId = runCatching { ContentUris.parseId(savedUri) }.getOrNull()
            val savedIdx = active.indexOfFirst { item ->
                item.contentUri == savedUri || (savedId != null && item.id == savedId)
            }

            val nextViewer = if (savedIdx >= 0) {
                ViewerSession(items = active, initialIndex = savedIdx, isTrashViewer = false)
            } else {
                val resolved = repository.querySingleMediaStoreItem(savedUri)
                    ?: repository.resolveExternalUri(savedUri, "image/jpeg")
                if (resolved != null) {
                    ViewerSession(items = listOf(resolved), initialIndex = 0, isTrashViewer = false)
                } else {
                    _uiState.value.viewerSession
                }
            }

            _uiState.update {
                it.copy(
                    allMedia = derived.visibleMedia,
                    dateGroups = derived.dateGroups,
                    favoriteMedia = derived.favorites,
                    favoriteGroups = derived.favoriteGroups,
                    trashedMedia = trashed,
                    albums = derived.albums,
                    hiddenAlbums = derived.hiddenAlbums,
                    videosCount = derived.videosCount,
                    screenshotsCount = derived.screenshotsCount,
                    searchResults = derived.searchResults,
                    openAlbumItems = derived.openAlbumItems,
                    openAlbumGroups = derived.openAlbumGroups,
                    viewerSession = nextViewer,
                )
            }
        }
    }

    fun requestFavorite(items: List<MediaItem>, favorite: Boolean) {
        if (items.isEmpty()) return
        scope.launch {
            if (repository.tryDirectSetFavorite(items, favorite)) {
                _uiState.update { it.copy(selectedIds = emptySet()) }
                refreshMedia()
                return@launch
            }
            val pendingIntent = repository.createFavoritePendingIntent(items, favorite)
            if (pendingIntent == null) {
                showSnackbar(app.getString(R.string.msg_load_error))
                return@launch
            }
            _uiState.update {
                it.copy(
                    pendingRequest = PendingMediaRequest(
                        intentSender = pendingIntent.intentSender,
                        action = if (favorite) PendingMediaAction.FAVORITE else PendingMediaAction.UNFAVORITE,
                    ),
                )
            }
        }
    }

    fun restoreFromTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        requestTrash(items, trash = false)
    }

    fun requestTrash(items: List<MediaItem>, trash: Boolean) {
        if (items.isEmpty()) return
        scope.launch {
            if (repository.tryDirectSetTrashed(items, trash)) {
                _uiState.update { it.copy(selectedIds = emptySet()) }
                if (trash) {
                    showUndoTrashSnackbar(items)
                } else {
                    showSnackbar(app.getString(R.string.msg_restored))
                }
                refreshMedia()
                return@launch
            }
            val pendingIntent = repository.createTrashPendingIntent(items, trash)
            if (pendingIntent == null) {
                showSnackbar(app.getString(R.string.msg_load_error))
                return@launch
            }
            _uiState.update {
                it.copy(
                    pendingRequest = PendingMediaRequest(
                        intentSender = pendingIntent.intentSender,
                        action = if (trash) PendingMediaAction.TRASH else PendingMediaAction.RESTORE,
                        targetItems = items,
                    ),
                )
            }
        }
    }

    fun renameMediaItem(item: MediaItem, newBaseName: String) {
        scope.launch {
            when (val res = repository.renameMediaItem(item, newBaseName)) {
                is MediaOpResult.Success -> {
                    _uiState.update { it.copy(selectedIds = emptySet()) }
                    showSnackbar(app.getString(R.string.msg_renamed))
                    refreshMedia()
                }
                is MediaOpResult.NeedsPermission -> {
                    _uiState.update {
                        it.copy(
                            pendingRequest = PendingMediaRequest(
                                intentSender = res.intentSender,
                                action = PendingMediaAction.RENAME,
                                targetItems = listOf(item),
                                renameTargetName = newBaseName,
                            ),
                        )
                    }
                }
                MediaOpResult.Failed -> {
                    showSnackbar(app.getString(R.string.msg_rename_failed))
                }
            }
        }
    }

    fun moveItemsToAlbum(
        items: List<MediaItem>,
        albumName: String,
        existingRelativePath: String? = null,
    ) {
        if (items.isEmpty()) return
        scope.launch {
            when (val res = repository.moveItemsToAlbum(items, albumName, existingRelativePath)) {
                is MediaOpResult.Success -> {
                    _uiState.update { it.copy(selectedIds = emptySet()) }
                    showSnackbar(app.getString(R.string.msg_moved_to_album, albumName))
                    refreshMedia()
                }
                is MediaOpResult.NeedsPermission -> {
                    _uiState.update {
                        it.copy(
                            pendingRequest = PendingMediaRequest(
                                intentSender = res.intentSender,
                                action = PendingMediaAction.MOVE_TO_ALBUM,
                                targetItems = items,
                                albumTargetName = albumName,
                                albumTargetRelativePath = existingRelativePath,
                            ),
                        )
                    }
                }
                MediaOpResult.Failed -> {
                    showSnackbar(app.getString(R.string.msg_album_op_failed))
                }
            }
        }
    }

    fun copyItemsToAlbum(
        items: List<MediaItem>,
        albumName: String,
        existingRelativePath: String? = null,
    ) {
        if (items.isEmpty()) return
        scope.launch {
            when (repository.copyItemsToAlbum(items, albumName, existingRelativePath)) {
                is MediaOpResult.Success -> {
                    _uiState.update { it.copy(selectedIds = emptySet()) }
                    showSnackbar(app.getString(R.string.msg_copied_to_album, albumName))
                    refreshMedia()
                }
                else -> {
                    showSnackbar(app.getString(R.string.msg_album_op_failed))
                }
            }
        }
    }

    fun requestDeleteForever(items: List<MediaItem>) {
        if (items.isEmpty()) return
        scope.launch {
            if (repository.tryDirectDeleteForever(items)) {
                _uiState.update { it.copy(selectedIds = emptySet()) }
                showSnackbar(app.getString(R.string.msg_deleted_forever))
                refreshMedia()
                return@launch
            }
            val pendingIntent = repository.createDeletePendingIntent(items)
            if (pendingIntent == null) {
                showSnackbar(app.getString(R.string.msg_load_error))
                return@launch
            }
            _uiState.update {
                it.copy(
                    pendingRequest = PendingMediaRequest(
                        intentSender = pendingIntent.intentSender,
                        action = PendingMediaAction.DELETE_FOREVER,
                    ),
                )
            }
        }
    }

    fun onPendingRequestResult(approved: Boolean) {
        val completed = _uiState.value.pendingRequest
        _uiState.update {
            it.copy(
                pendingRequest = null,
                selectedIds = if (approved) emptySet() else it.selectedIds,
            )
        }
        if (approved && completed != null) {
            when (completed.action) {
                PendingMediaAction.TRASH -> {
                    if (completed.targetItems.isNotEmpty()) {
                        showUndoTrashSnackbar(completed.targetItems)
                    } else {
                        showSnackbar(app.getString(R.string.msg_moved_to_trash))
                    }
                    refreshMedia()
                }
                PendingMediaAction.RESTORE -> {
                    showSnackbar(app.getString(R.string.msg_restored))
                    refreshMedia()
                }
                PendingMediaAction.DELETE_FOREVER -> {
                    showSnackbar(app.getString(R.string.msg_deleted_forever))
                    refreshMedia()
                }
                PendingMediaAction.FAVORITE, PendingMediaAction.UNFAVORITE -> {
                    refreshMedia()
                }
                PendingMediaAction.RENAME -> {
                    val target = completed.targetItems.firstOrNull()
                    val newName = completed.renameTargetName
                    if (target != null && !newName.isNullOrBlank()) {
                        scope.launch {
                            val res = repository.renameMediaItem(target, newName)
                            if (res is MediaOpResult.Success) {
                                showSnackbar(app.getString(R.string.msg_renamed))
                                refreshMedia()
                            } else {
                                showSnackbar(app.getString(R.string.msg_rename_failed))
                            }
                        }
                    }
                }
                PendingMediaAction.MOVE_TO_ALBUM -> {
                    val targets = completed.targetItems
                    val albumName = completed.albumTargetName
                    if (targets.isNotEmpty() && !albumName.isNullOrBlank()) {
                        scope.launch {
                            val res = repository.moveItemsToAlbum(
                                items = targets,
                                albumName = albumName,
                                existingRelativePath = completed.albumTargetRelativePath,
                            )
                            if (res is MediaOpResult.Success) {
                                showSnackbar(app.getString(R.string.msg_moved_to_album, albumName))
                                refreshMedia()
                            } else {
                                showSnackbar(app.getString(R.string.msg_album_op_failed))
                            }
                        }
                    }
                }
            }
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update {
            it.copy(snackbar = GallerySnackbar(message = message))
        }
    }

    fun showUndoTrashSnackbar(trashedItems: List<MediaItem>) {
        _uiState.update {
            it.copy(
                snackbar = GallerySnackbar(
                    message = app.getString(R.string.msg_moved_to_trash),
                    actionLabel = app.getString(R.string.action_undo),
                    undoTrashItems = trashedItems,
                    durationMillis = 5000L,
                ),
            )
        }
    }

    fun consumeSnackbar(snackbarId: Long) {
        _uiState.update { state ->
            if (state.snackbar?.id == snackbarId) state.copy(snackbar = null) else state
        }
    }

    private fun isScreenshotItem(item: MediaItem): Boolean {
        return item.bucketName.contains("screenshot", ignoreCase = true) ||
            item.relativePath.contains("screenshot", ignoreCase = true) ||
            item.bucketName.contains("截屏") ||
            item.bucketName.contains("截图")
    }

    override fun onCleared() {
        super.onCleared()
        scope.cancel()
    }

    companion object {
        private const val PREFS_NAME = "avium_gallery_prefs"
        private const val KEY_GRID_COLUMNS = "grid_columns"
        private const val KEY_HIDDEN_BUCKET_IDS = "hidden_bucket_ids"
        private const val KEY_HIDE_HIDDEN_FROM_PHOTOS = "hide_hidden_from_photos"
    }

    class Factory(private val app: GalleryApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(GalleryViewModel::class.java)) {
                return GalleryViewModel(app) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
