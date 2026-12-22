package org.avium.gallery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.avium.gallery.R
import org.avium.gallery.data.GalleryMode
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.SmartAlbumType
import org.avium.gallery.ui.components.FloatingNavPill
import org.avium.gallery.ui.components.PickerConfirmPill
import org.avium.gallery.ui.components.SelectionActionPill
import org.avium.gallery.ui.screens.AlbumsScreen
import org.avium.gallery.ui.screens.FlatPhotosGrid
import org.avium.gallery.ui.screens.GroupedPhotosGrid
import org.avium.gallery.ui.screens.MediaViewerScreen
import org.avium.gallery.ui.screens.PhotoEditorScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AviumGalleryApp(
    viewModel: GalleryViewModel,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onShareItems: (List<MediaItem>) -> Unit,
    onSetWallpaper: (MediaItem) -> Unit,
    onPickComplete: (List<MediaItem>) -> Unit,
    onCloseActivity: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Handle back navigation across all layers cleanly
    val hasInternalBackStack = state.editingItem != null ||
        state.viewerSession != null ||
        state.searchActive ||
        state.selectedIds.isNotEmpty() ||
        state.openAlbum != null ||
        state.selectedTab != BottomTab.PHOTOS

    BackHandler(enabled = hasInternalBackStack) {
        when {
            state.editingItem != null -> viewModel.closeEditor()
            state.viewerSession != null -> {
                if (state.closeActivityOnViewerExit) {
                    onCloseActivity()
                } else {
                    viewModel.closeViewer()
                }
            }
            state.searchActive -> viewModel.setSearchActive(false)
            state.selectedIds.isNotEmpty() -> viewModel.clearSelection()
            state.openAlbum != null -> viewModel.closeAlbum()
            state.selectedTab != BottomTab.PHOTOS -> viewModel.selectTab(BottomTab.PHOTOS)
        }
    }

    // Layer 3: Built-In Photo Editor
    val editingItem = state.editingItem
    if (editingItem != null) {
        val failMsg = stringResource(R.string.msg_save_failed)
        PhotoEditorScreen(
            item = editingItem,
            thumbnailCache = viewModel.thumbnailCache,
            onCancel = { viewModel.closeEditor() },
            onSaved = { uri -> viewModel.onEditedCopySaved(uri) },
            onSaveFailed = { viewModel.showSnackbar(failMsg) },
        )
        return
    }

    // Layer 2: Fullscreen Media Viewer
    val viewerSession = state.viewerSession
    if (viewerSession != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            key(viewerSession.sessionId) {
                MediaViewerScreen(
                    session = viewerSession,
                    repository = viewModel.repository,
                    thumbnailCache = viewModel.thumbnailCache,
                    onPageChanged = { idx -> viewModel.updateViewerPageIndex(idx) },
                    onBack = {
                        if (state.closeActivityOnViewerExit) {
                            onCloseActivity()
                        } else {
                            viewModel.closeViewer()
                        }
                    },
                    onShare = { item -> onShareItems(listOf(item)) },
                    onEdit = { item -> viewModel.openEditor(item) },
                    onToggleFavorite = { item ->
                        viewModel.requestFavorite(listOf(item), !item.isFavorite)
                    },
                    onTrash = { item -> viewModel.requestTrash(listOf(item), true) },
                    onRestore = { item -> viewModel.requestTrash(listOf(item), false) },
                    onDeleteForever = { item -> viewModel.requestDeleteForever(listOf(item)) },
                    onSetWallpaper = onSetWallpaper,
                )
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 92.dp),
            )
        }
        return
    }

    // Permission Gate
    if (!state.hasMediaPermission) {
        PermissionGateScreen(
            onGrantPermission = onRequestPermissions,
            onOpenSettings = onOpenAppSettings,
        )
        return
    }

    // Determine currently displayed item list for selection & actions
    val openAlbum = state.openAlbum
    val isTrashAlbum = openAlbum?.smartType == SmartAlbumType.TRASH
    val activeList: List<MediaItem> = when {
        state.searchActive -> remember(state.allMedia, state.searchQuery) {
            viewModel.filteredSearchItems()
        }
        openAlbum != null -> remember(openAlbum, state.allMedia, state.favoriteMedia, state.trashedMedia) {
            viewModel.itemsForAlbum(openAlbum)
        }
        state.selectedTab == BottomTab.FAVORITES -> state.favoriteMedia
        else -> state.allMedia
    }
    val isSelectionMode = state.selectedIds.isNotEmpty() || state.mode == GalleryMode.PICK_MULTIPLE
    val selectedItems = remember(state.selectedIds, activeList) {
        viewModel.selectedItemsIn(activeList)
    }
    val pickedItems = remember(state.selectedIds, state.allMedia) {
        viewModel.selectedItemsIn(state.allMedia)
    }

    fun handleGridItemClick(item: MediaItem, index: Int) {
        when (state.mode) {
            GalleryMode.PICK_SINGLE -> onPickComplete(listOf(item))
            GalleryMode.PICK_MULTIPLE -> viewModel.toggleSelection(item.id)
            GalleryMode.NORMAL, GalleryMode.VIEW_SINGLE -> {
                if (state.selectedIds.isNotEmpty()) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.openViewer(activeList, index, isTrash = isTrashAlbum)
                }
            }
        }
    }

    fun handleGridItemLongClick(item: MediaItem) {
        if (state.mode == GalleryMode.PICK_SINGLE) {
            onPickComplete(listOf(item))
        } else {
            viewModel.toggleSelection(item.id)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp),
            )
        },
        topBar = {
            when {
                state.searchActive -> {
                    SearchTopBar(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onBack = { viewModel.setSearchActive(false) },
                    )
                }
                state.mode == GalleryMode.NORMAL && state.selectedIds.isNotEmpty() -> {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                )
                            }
                        },
                        title = {
                            Text(
                                text = stringResource(R.string.selected_count, state.selectedIds.size),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        actions = {
                            IconButton(onClick = { viewModel.selectAll(activeList) }) {
                                Icon(
                                    imageVector = Icons.Rounded.SelectAll,
                                    contentDescription = stringResource(R.string.select_all),
                                )
                            }
                        },
                    )
                }
                openAlbum != null -> {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { viewModel.closeAlbum() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.back),
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = openAlbum.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (activeList.size == 1) {
                                        stringResource(R.string.items_count_one, activeList.size)
                                    } else {
                                        stringResource(R.string.items_count_other, activeList.size)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { viewModel.toggleGridColumns() }) {
                                Icon(
                                    imageVector = if (state.gridColumns == 3) {
                                        Icons.Rounded.ViewComfy
                                    } else {
                                        Icons.Rounded.GridView
                                    },
                                    contentDescription = stringResource(R.string.toggle_grid_columns),
                                )
                            }
                        },
                    )
                }
                state.mode == GalleryMode.PICK_SINGLE || state.mode == GalleryMode.PICK_MULTIPLE -> {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            IconButton(onClick = onCloseActivity) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                )
                            }
                        },
                        title = {
                            Text(
                                text = if (state.mode == GalleryMode.PICK_MULTIPLE) {
                                    stringResource(R.string.picker_multi_hint, state.selectedIds.size)
                                } else {
                                    stringResource(R.string.picker_single_hint)
                                },
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        actions = {
                            IconButton(onClick = { viewModel.toggleGridColumns() }) {
                                Icon(
                                    imageVector = if (state.gridColumns == 3) {
                                        Icons.Rounded.ViewComfy
                                    } else {
                                        Icons.Rounded.GridView
                                    },
                                    contentDescription = stringResource(R.string.toggle_grid_columns),
                                )
                            }
                        },
                    )
                }
                else -> {
                    val titleText = when (state.selectedTab) {
                        BottomTab.PHOTOS -> stringResource(R.string.app_name)
                        BottomTab.ALBUMS -> stringResource(R.string.nav_albums)
                        BottomTab.FAVORITES -> stringResource(R.string.nav_favorites)
                    }
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        title = {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        },
                        actions = {
                            IconButton(onClick = { viewModel.setSearchActive(true) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.search_action),
                                )
                            }
                            if (state.selectedTab != BottomTab.ALBUMS) {
                                IconButton(onClick = { viewModel.toggleGridColumns() }) {
                                    Icon(
                                        imageVector = if (state.gridColumns == 3) {
                                            Icons.Rounded.ViewComfy
                                        } else {
                                            Icons.Rounded.GridView
                                        },
                                        contentDescription = stringResource(R.string.toggle_grid_columns),
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.openSmartAlbum(SmartAlbumType.TRASH) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.trash_title),
                                )
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            when {
                state.searchActive -> {
                    FlatPhotosGrid(
                        items = activeList,
                        thumbnailCache = viewModel.thumbnailCache,
                        columns = state.gridColumns,
                        selectedIds = state.selectedIds,
                        isSelectionMode = isSelectionMode,
                        emptyIcon = Icons.Rounded.Search,
                        emptyTitle = stringResource(R.string.empty_search_title),
                        emptySubtitle = stringResource(R.string.empty_search_subtitle),
                        onItemClick = ::handleGridItemClick,
                        onItemLongClick = ::handleGridItemLongClick,
                    )
                }
                openAlbum != null -> {
                    if (isTrashAlbum) {
                        FlatPhotosGrid(
                            items = activeList,
                            thumbnailCache = viewModel.thumbnailCache,
                            columns = state.gridColumns,
                            selectedIds = state.selectedIds,
                            isSelectionMode = isSelectionMode,
                            emptyIcon = Icons.Rounded.DeleteOutline,
                            emptyTitle = stringResource(R.string.empty_trash_title),
                            emptySubtitle = stringResource(R.string.empty_trash_subtitle),
                            onItemClick = ::handleGridItemClick,
                            onItemLongClick = ::handleGridItemLongClick,
                        )
                    } else {
                        val albumGroups = remember(activeList) {
                            viewModel.repository.groupByDate(activeList)
                        }
                        GroupedPhotosGrid(
                            groups = albumGroups,
                            allItems = activeList,
                            thumbnailCache = viewModel.thumbnailCache,
                            columns = state.gridColumns,
                            selectedIds = state.selectedIds,
                            isSelectionMode = isSelectionMode,
                            isLoading = false,
                            isPartialPermission = false,
                            emptyIcon = Icons.Rounded.PhotoLibrary,
                            emptyTitle = stringResource(R.string.empty_photos_title),
                            emptySubtitle = stringResource(R.string.empty_photos_subtitle),
                            onRequestMoreAccess = onRequestPermissions,
                            onItemClick = ::handleGridItemClick,
                            onItemLongClick = ::handleGridItemLongClick,
                        )
                    }
                }
                state.selectedTab == BottomTab.PHOTOS -> {
                    GroupedPhotosGrid(
                        groups = state.dateGroups,
                        allItems = state.allMedia,
                        thumbnailCache = viewModel.thumbnailCache,
                        columns = state.gridColumns,
                        selectedIds = state.selectedIds,
                        isSelectionMode = isSelectionMode,
                        isLoading = state.isLoading,
                        isPartialPermission = state.isPartialPermission,
                        emptyIcon = Icons.Rounded.PhotoLibrary,
                        emptyTitle = stringResource(R.string.empty_photos_title),
                        emptySubtitle = stringResource(R.string.empty_photos_subtitle),
                        onRequestMoreAccess = onRequestPermissions,
                        onItemClick = ::handleGridItemClick,
                        onItemLongClick = ::handleGridItemLongClick,
                    )
                }
                state.selectedTab == BottomTab.ALBUMS -> {
                    AlbumsScreen(
                        albums = state.albums,
                        videosCount = state.videosCount,
                        favoritesCount = state.favoriteMedia.size,
                        screenshotsCount = state.screenshotsCount,
                        trashCount = state.trashedMedia.size,
                        showTrashShortcut = state.mode == GalleryMode.NORMAL,
                        thumbnailCache = viewModel.thumbnailCache,
                        onOpenAlbum = { album -> viewModel.openBucketAlbum(album) },
                        onOpenSmartAlbum = { smart -> viewModel.openSmartAlbum(smart) },
                    )
                }
                state.selectedTab == BottomTab.FAVORITES -> {
                    GroupedPhotosGrid(
                        groups = state.favoriteGroups,
                        allItems = state.favoriteMedia,
                        thumbnailCache = viewModel.thumbnailCache,
                        columns = state.gridColumns,
                        selectedIds = state.selectedIds,
                        isSelectionMode = isSelectionMode,
                        isLoading = state.isLoading,
                        isPartialPermission = false,
                        emptyIcon = Icons.Rounded.FavoriteBorder,
                        emptyTitle = stringResource(R.string.empty_favorites_title),
                        emptySubtitle = stringResource(R.string.empty_favorites_subtitle),
                        onRequestMoreAccess = onRequestPermissions,
                        onItemClick = ::handleGridItemClick,
                        onItemLongClick = ::handleGridItemLongClick,
                    )
                }
            }

            // Bottom Floating Pill Overlay
            when {
                state.mode == GalleryMode.PICK_MULTIPLE -> {
                    PickerConfirmPill(
                        selectedCount = pickedItems.size,
                        onConfirm = { onPickComplete(pickedItems) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                state.mode == GalleryMode.NORMAL && state.selectedIds.isNotEmpty() -> {
                    val allFav = selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite }
                    SelectionActionPill(
                        isTrashMode = isTrashAlbum,
                        allFavorites = allFav,
                        onShare = { onShareItems(selectedItems) },
                        onToggleFavorite = { viewModel.requestFavorite(selectedItems, !allFav) },
                        onTrashOrDelete = {
                            if (isTrashAlbum) {
                                viewModel.requestDeleteForever(selectedItems)
                            } else {
                                viewModel.requestTrash(selectedItems, true)
                            }
                        },
                        onRestore = { viewModel.requestTrash(selectedItems, false) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                openAlbum == null && !state.searchActive -> {
                    FloatingNavPill(
                        selectedTab = state.selectedTab,
                        onSelectTab = { tab -> viewModel.selectTab(tab) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionGateScreen(
    onGrantPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(92.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PermMedia,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.permission_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onGrantPermission,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = stringResource(R.string.permission_grant),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(
                    text = stringResource(R.string.permission_open_settings),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
