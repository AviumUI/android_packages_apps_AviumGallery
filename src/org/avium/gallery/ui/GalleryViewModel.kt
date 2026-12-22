package org.avium.gallery.ui

import android.content.ContentUris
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
import org.avium.gallery.GalleryApplication
import org.avium.gallery.R
import org.avium.gallery.data.Album
import org.avium.gallery.data.GalleryMode
import org.avium.gallery.data.MediaDateGroup
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.MediaMimeFilter
import org.avium.gallery.data.MediaRepository
import org.avium.gallery.data.SmartAlbumType
import org.avium.gallery.data.ThumbnailCache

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
}

data class PendingMediaRequest(
    val intentSender: IntentSender,
    val action: PendingMediaAction,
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
)

data class GalleryUiState(
    val mode: GalleryMode = GalleryMode.NORMAL,
    val mimeFilter: MediaMimeFilter = MediaMimeFilter.ALL,
    val hasMediaPermission: Boolean = false,
    val isPartialPermission: Boolean = false,
    val isLoading: Boolean = true,
    val isOpeningExternalUri: Boolean = false,
    val allMedia: List<MediaItem> = emptyList(),
    val dateGroups: List<MediaDateGroup> = emptyList(),
    val favoriteMedia: List<MediaItem> = emptyList(),
    val favoriteGroups: List<MediaDateGroup> = emptyList(),
    val trashedMedia: List<MediaItem> = emptyList(),
    val albums: List<Album> = emptyList(),
    val videosCount: Int = 0,
    val screenshotsCount: Int = 0,
    val selectedTab: BottomTab = BottomTab.PHOTOS,
    val gridColumns: Int = 3,
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val selectedIds: Set<Long> = emptySet(),
    val openAlbum: AlbumDestination? = null,
    val viewerSession: ViewerSession? = null,
    val editingItem: MediaItem? = null,
    val pendingRequest: PendingMediaRequest? = null,
    val snackbarMessage: String? = null,
    val closeActivityOnViewerExit: Boolean = false,
    val closeActivityOnEditorExit: Boolean = false,
    val shouldCloseActivity: Boolean = false,
)

class GalleryViewModel(
    private val app: GalleryApplication,
) : ViewModel() {

    val repository: MediaRepository = app.mediaRepository
    val thumbnailCache: ThumbnailCache = app.thumbnailCache

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private var observerJob: Job? = null
    private var debounceRefreshJob: Job? = null
    private var refreshJob: Job? = null
    private var externalOpenJob: Job? = null

    fun configureLaunchMode(
        mode: GalleryMode,
        mimeFilter: MediaMimeFilter,
    ) {
        _uiState.update {
            it.copy(
                mode = mode,
                mimeFilter = mimeFilter,
                selectedIds = emptySet(),
                editingItem = null,
                viewerSession = if (mode == GalleryMode.PICK_SINGLE || mode == GalleryMode.PICK_MULTIPLE) {
                    null
                } else {
                    it.viewerSession
                },
                searchActive = false,
                searchQuery = "",
                closeActivityOnViewerExit = mode == GalleryMode.VIEW_SINGLE,
                closeActivityOnEditorExit = false,
                shouldCloseActivity = false,
            )
        }
    }

    fun resetToNormalHome(hasPermission: Boolean) {
        externalOpenJob?.cancel()
        _uiState.update {
            it.copy(
                mode = GalleryMode.NORMAL,
                mimeFilter = MediaMimeFilter.ALL,
                isOpeningExternalUri = false,
                viewerSession = null,
                editingItem = null,
                openAlbum = null,
                searchActive = false,
                searchQuery = "",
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
            val needObserver = !prev || observerJob == null
            if (needObserver) {
                startObservingMedia()
            }
            val current = _uiState.value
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
            if (!_uiState.value.isOpeningExternalUri) {
                refreshMedia()
            }
        }
    }

    fun refreshMedia() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val mimeFilter = _uiState.value.mimeFilter
            val active = repository.loadActiveMedia(mimeFilter)
            val trashed = if (_uiState.value.mode == GalleryMode.NORMAL) {
                repository.loadTrashedMedia()
            } else {
                emptyList()
            }
            val dateGroups = repository.groupByDate(active)
            val favorites = active.filter { it.isFavorite }
            val favoriteGroups = repository.groupByDate(favorites)
            val albums = repository.buildAlbums(active)
            val videosCount = active.count { it.isVideo }
            val screenshotsCount = active.count { isScreenshotItem(it) }

            _uiState.update { state ->
                val hadViewer = state.viewerSession != null
                val updatedViewer = syncViewerSession(state.viewerSession, active, trashed)
                val validIds = (active.map { it.id } + trashed.map { it.id }).toSet()
                val closeNow = hadViewer && updatedViewer == null && state.closeActivityOnViewerExit
                state.copy(
                    isLoading = false,
                    allMedia = active,
                    dateGroups = dateGroups,
                    favoriteMedia = favorites,
                    favoriteGroups = favoriteGroups,
                    trashedMedia = trashed,
                    albums = albums,
                    videosCount = videosCount,
                    screenshotsCount = screenshotsCount,
                    selectedIds = state.selectedIds.intersect(validIds),
                    viewerSession = updatedViewer,
                    shouldCloseActivity = state.shouldCloseActivity || closeNow,
                )
            }
        }
    }

    private fun syncViewerSession(
        session: ViewerSession?,
        active: List<MediaItem>,
        trashed: List<MediaItem>,
    ): ViewerSession? {
        if (session == null) return null
        if (session.items.size == 1 && session.items.first().isExternalOnly) {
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
                viewerSession = null,
                editingItem = null,
                searchActive = false,
                searchQuery = "",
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
                        snackbarMessage = app.getString(R.string.msg_load_error),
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
        externalOpenJob?.cancel()
        _uiState.update {
            it.copy(
                mode = GalleryMode.VIEW_SINGLE,
                mimeFilter = MediaMimeFilter.ALL,
                isOpeningExternalUri = true,
                editingItem = null,
                searchActive = false,
                searchQuery = "",
                selectedIds = emptySet(),
                closeActivityOnViewerExit = closeOnExit,
                closeActivityOnEditorExit = false,
                shouldCloseActivity = false,
            )
        }
        externalOpenJob = scope.launch {
            val isMediaStoreAuthority = uri.authority == MediaStore.AUTHORITY
            val parsedId = if (isMediaStoreAuthority) {
                runCatching { ContentUris.parseId(uri) }.getOrNull()
            } else {
                null
            }

            var active = if (hasPermission && !secureSingleOnly) {
                repository.loadActiveMedia(MediaMimeFilter.ALL)
            } else {
                emptyList()
            }
            var matchIndex = if (secureSingleOnly) -1 else findUriMatchIndex(active, uri, parsedId)

            // Retry briefly for freshly captured Camera media whose IS_PENDING just cleared
            if (matchIndex < 0 && hasPermission && !secureSingleOnly && isMediaStoreAuthority) {
                delay(150L)
                active = repository.loadActiveMedia(MediaMimeFilter.ALL)
                matchIndex = findUriMatchIndex(active, uri, parsedId)
            }

            if (matchIndex >= 0) {
                val matched = active[matchIndex]
                val bucketItems = active.filter { it.bucketId == matched.bucketId }
                val listToBrowse = if (bucketItems.isNotEmpty()) bucketItems else active
                val startIdx = listToBrowse.indexOfFirst { it.id == matched.id }.coerceAtLeast(0)
                val favorites = active.filter { m -> m.isFavorite }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOpeningExternalUri = false,
                        allMedia = active,
                        dateGroups = repository.groupByDate(active),
                        favoriteMedia = favorites,
                        favoriteGroups = repository.groupByDate(favorites),
                        albums = repository.buildAlbums(active),
                        videosCount = active.count { m -> m.isVideo },
                        screenshotsCount = active.count { m -> isScreenshotItem(m) },
                        viewerSession = ViewerSession(
                            items = listToBrowse,
                            initialIndex = startIdx,
                            isTrashViewer = false,
                        ),
                        closeActivityOnViewerExit = closeOnExit,
                    )
                }
            } else {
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
                            ),
                            closeActivityOnViewerExit = closeOnExit,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOpeningExternalUri = false,
                            snackbarMessage = app.getString(R.string.msg_load_error),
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
        _uiState.update { state ->
            state.copy(
                selectedTab = tab,
                openAlbum = null,
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    fun toggleGridColumns() {
        _uiState.update {
            it.copy(gridColumns = if (it.gridColumns == 3) 4 else 3)
        }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update { state ->
            state.copy(
                searchActive = active,
                searchQuery = if (active) state.searchQuery else "",
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun filteredSearchItems(
        allMedia: List<MediaItem> = _uiState.value.allMedia,
        rawQuery: String = _uiState.value.searchQuery,
    ): List<MediaItem> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return emptyList()
        return allMedia.filter { item ->
            item.displayName.contains(query, ignoreCase = true) ||
                item.bucketName.contains(query, ignoreCase = true) ||
                item.relativePath.contains(query, ignoreCase = true)
        }
    }

    fun openBucketAlbum(album: Album) {
        _uiState.update { state ->
            state.copy(
                openAlbum = AlbumDestination(title = album.name, bucketId = album.id),
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    fun openSmartAlbum(smartType: SmartAlbumType) {
        val title = when (smartType) {
            SmartAlbumType.VIDEOS -> app.getString(R.string.album_videos)
            SmartAlbumType.FAVORITES -> app.getString(R.string.album_favorites)
            SmartAlbumType.SCREENSHOTS -> app.getString(R.string.album_screenshots)
            SmartAlbumType.TRASH -> app.getString(R.string.trash_title)
        }
        _uiState.update { state ->
            state.copy(
                openAlbum = AlbumDestination(title = title, smartType = smartType),
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    fun closeAlbum() {
        _uiState.update { state ->
            state.copy(
                openAlbum = null,
                selectedIds = if (state.mode == GalleryMode.PICK_MULTIPLE) state.selectedIds else emptySet(),
            )
        }
    }

    fun itemsForAlbum(
        dest: AlbumDestination,
        state: GalleryUiState = _uiState.value,
    ): List<MediaItem> {
        return when (dest.smartType) {
            SmartAlbumType.VIDEOS -> state.allMedia.filter { it.isVideo }
            SmartAlbumType.FAVORITES -> state.favoriteMedia
            SmartAlbumType.SCREENSHOTS -> state.allMedia.filter { isScreenshotItem(it) }
            SmartAlbumType.TRASH -> state.trashedMedia
            null -> state.allMedia.filter { it.bucketId == dest.bucketId }
        }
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
        _uiState.update { it.copy(editingItem = item) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editingItem = null) }
    }

    fun onEditedCopySaved(savedUri: Uri) {
        scope.launch {
            _uiState.update { it.copy(editingItem = null) }
            showSnackbar(app.getString(R.string.msg_saved_copy))
            delay(200L)
            val active = repository.loadActiveMedia(_uiState.value.mimeFilter)
            val trashed = if (_uiState.value.mode == GalleryMode.NORMAL) {
                repository.loadTrashedMedia()
            } else {
                _uiState.value.trashedMedia
            }
            val dateGroups = repository.groupByDate(active)
            val favorites = active.filter { it.isFavorite }
            val albums = repository.buildAlbums(active)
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
                    allMedia = active,
                    dateGroups = dateGroups,
                    favoriteMedia = favorites,
                    favoriteGroups = repository.groupByDate(favorites),
                    trashedMedia = trashed,
                    albums = albums,
                    videosCount = active.count { m -> m.isVideo },
                    screenshotsCount = active.count { m -> isScreenshotItem(m) },
                    viewerSession = nextViewer,
                )
            }
        }
    }

    fun requestFavorite(items: List<MediaItem>, favorite: Boolean) {
        if (items.isEmpty()) return
        scope.launch {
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

    fun requestTrash(items: List<MediaItem>, trash: Boolean) {
        if (items.isEmpty()) return
        scope.launch {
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
                    ),
                )
            }
        }
    }

    fun requestDeleteForever(items: List<MediaItem>) {
        if (items.isEmpty()) return
        scope.launch {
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
            val feedback = when (completed.action) {
                PendingMediaAction.TRASH -> app.getString(R.string.msg_moved_to_trash)
                PendingMediaAction.RESTORE -> app.getString(R.string.msg_restored)
                PendingMediaAction.DELETE_FOREVER -> app.getString(R.string.msg_deleted_forever)
                PendingMediaAction.FAVORITE, PendingMediaAction.UNFAVORITE -> null
            }
            if (feedback != null) {
                showSnackbar(feedback)
            }
            refreshMedia()
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun isScreenshotItem(item: MediaItem): Boolean {
        return item.bucketName.contains("screenshot", ignoreCase = true) ||
            item.relativePath.contains("screenshot", ignoreCase = true)
    }

    override fun onCleared() {
        super.onCleared()
        scope.cancel()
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
