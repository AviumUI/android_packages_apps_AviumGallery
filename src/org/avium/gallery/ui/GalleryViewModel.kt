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

    fun configureLaunchMode(
        mode: GalleryMode,
        mimeFilter: MediaMimeFilter,
    ) {
        _uiState.update {
            it.copy(
                mode = mode,
                mimeFilter = mimeFilter,
                selectedIds = emptySet(),
                closeActivityOnViewerExit = mode == GalleryMode.VIEW_SINGLE,
            )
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
            val inSingleExternalView = _uiState.value.mode == GalleryMode.VIEW_SINGLE &&
                _uiState.value.viewerSession != null
            if (!inSingleExternalView && (needObserver || prevPartial != isPartial || _uiState.value.isLoading)) {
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
            refreshMedia()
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
                val updatedViewer = syncViewerSession(state.viewerSession, active, trashed)
                val validIds = (active.map { it.id } + trashed.map { it.id }).toSet()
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

    fun openExternalViewUri(
        uri: Uri,
        explicitMime: String?,
        hasPermission: Boolean = _uiState.value.hasMediaPermission,
        closeOnExit: Boolean = true,
    ) {
        scope.launch {
            val active = if (hasPermission) {
                repository.loadActiveMedia(MediaMimeFilter.ALL)
            } else {
                emptyList()
            }
            val isMediaStoreAuthority = uri.authority == MediaStore.AUTHORITY
            val parsedId = if (isMediaStoreAuthority) {
                runCatching { ContentUris.parseId(uri) }.getOrNull()
            } else {
                null
            }
            val matchIndex = active.indexOfFirst { item ->
                item.contentUri == uri || (parsedId != null && item.id == parsedId)
            }
            if (matchIndex >= 0) {
                val matched = active[matchIndex]
                val bucketItems = active.filter { it.bucketId == matched.bucketId }
                val listToBrowse = if (bucketItems.isNotEmpty()) bucketItems else active
                val startIdx = listToBrowse.indexOfFirst { it.id == matched.id }.coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        allMedia = active,
                        dateGroups = repository.groupByDate(active),
                        favoriteMedia = active.filter { m -> m.isFavorite },
                        favoriteGroups = repository.groupByDate(active.filter { m -> m.isFavorite }),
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
                val externalItem = repository.resolveExternalUri(uri, explicitMime)
                if (externalItem != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            viewerSession = ViewerSession(
                                items = listOf(externalItem),
                                initialIndex = 0,
                                isTrashViewer = false,
                            ),
                            closeActivityOnViewerExit = closeOnExit,
                        )
                    }
                } else {
                    showSnackbar(app.getString(R.string.msg_load_error))
                }
            }
        }
    }

    fun selectTab(tab: BottomTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                openAlbum = null,
                selectedIds = emptySet(),
            )
        }
    }

    fun toggleGridColumns() {
        _uiState.update {
            it.copy(gridColumns = if (it.gridColumns == 3) 4 else 3)
        }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update {
            it.copy(
                searchActive = active,
                searchQuery = if (active) it.searchQuery else "",
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun filteredSearchItems(): List<MediaItem> {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return emptyList()
        return _uiState.value.allMedia.filter { item ->
            item.displayName.contains(query, ignoreCase = true) ||
                item.bucketName.contains(query, ignoreCase = true) ||
                item.relativePath.contains(query, ignoreCase = true)
        }
    }

    fun openBucketAlbum(album: Album) {
        _uiState.update {
            it.copy(
                openAlbum = AlbumDestination(title = album.name, bucketId = album.id),
                selectedIds = emptySet(),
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
        _uiState.update {
            it.copy(
                openAlbum = AlbumDestination(title = title, smartType = smartType),
                selectedIds = emptySet(),
            )
        }
    }

    fun closeAlbum() {
        _uiState.update {
            it.copy(openAlbum = null, selectedIds = emptySet())
        }
    }

    fun itemsForAlbum(dest: AlbumDestination): List<MediaItem> {
        val state = _uiState.value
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
                val resolved = repository.resolveExternalUri(savedUri, "image/jpeg")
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
                    albums = albums,
                    videosCount = active.count { m -> m.isVideo },
                    screenshotsCount = active.count { m -> isScreenshotItem(m) },
                    viewerSession = nextViewer,
                )
            }
        }
    }

    fun requestFavorite(items: List<MediaItem>, favorite: Boolean) {
        val pendingIntent = repository.createFavoritePendingIntent(items, favorite) ?: return
        _uiState.update {
            it.copy(
                pendingRequest = PendingMediaRequest(
                    intentSender = pendingIntent.intentSender,
                    action = if (favorite) PendingMediaAction.FAVORITE else PendingMediaAction.UNFAVORITE,
                ),
            )
        }
    }

    fun requestTrash(items: List<MediaItem>, trash: Boolean) {
        val pendingIntent = repository.createTrashPendingIntent(items, trash) ?: return
        _uiState.update {
            it.copy(
                pendingRequest = PendingMediaRequest(
                    intentSender = pendingIntent.intentSender,
                    action = if (trash) PendingMediaAction.TRASH else PendingMediaAction.RESTORE,
                ),
            )
        }
    }

    fun requestDeleteForever(items: List<MediaItem>) {
        val pendingIntent = repository.createDeletePendingIntent(items) ?: return
        _uiState.update {
            it.copy(
                pendingRequest = PendingMediaRequest(
                    intentSender = pendingIntent.intentSender,
                    action = PendingMediaAction.DELETE_FOREVER,
                ),
            )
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
