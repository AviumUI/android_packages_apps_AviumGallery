package org.avium.gallery.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.avium.gallery.R
import org.avium.gallery.data.Album
import org.avium.gallery.data.GalleryMode
import org.avium.gallery.data.MediaItem
import org.avium.gallery.data.SmartAlbumType
import org.avium.gallery.ui.components.AsyncMediaImage
import org.avium.gallery.ui.components.ExpressiveIconButton
import org.avium.gallery.ui.components.ExpressivePressSurface
import org.avium.gallery.ui.components.FloatingNavPill
import org.avium.gallery.ui.components.PickerConfirmPill
import org.avium.gallery.ui.components.SelectionActionPill
import org.avium.gallery.ui.components.rememberGalleryAdaptiveMetrics
import org.avium.gallery.ui.screens.AlbumsScreen
import org.avium.gallery.ui.screens.FlatPhotosGrid
import org.avium.gallery.ui.screens.GroupedPhotosGrid
import org.avium.gallery.ui.screens.MediaViewerScreen
import org.avium.gallery.ui.screens.PhotoEditorScreen
import kotlin.math.roundToInt

private sealed interface GalleryContentRoute {
    data class Tab(val tab: BottomTab) : GalleryContentRoute
    data class AlbumDetail(val destination: AlbumDestination) : GalleryContentRoute
    data object Search : GalleryContentRoute
}

private enum class TopBarMode {
    SEARCH,
    SELECTION,
    ALBUM,
    PICKER,
    MAIN,
}

private data class AlbumOpDialogState(
    val items: List<MediaItem>,
    val isMove: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AviumGalleryApp(
    viewModel: GalleryViewModel,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onShareItems: (List<MediaItem>) -> Unit,
    onSetWallpaper: (MediaItem) -> Unit,
    onPickComplete: (List<MediaItem>) -> Unit,
    onEditComplete: (Uri) -> Unit,
    onCloseActivity: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val metrics = rememberGalleryAdaptiveMetrics()
    val safeTopBarInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val topBarActionSize = if (metrics.isNarrowPhone) 40.dp else 44.dp

    // Hoist scroll states so navigating to Viewer / Editor / Albums preserves scroll position
    val photosGridState = rememberLazyGridState()
    val favoritesGridState = rememberLazyGridState()
    val albumsGridState = rememberLazyGridState()
    val albumDetailGridState = remember(state.openAlbum) { LazyGridState() }

    // Keep last active overlays briefly so exit spring animations render smoothly
    var lastViewerSession by remember { mutableStateOf<ViewerSession?>(null) }
    if (state.viewerSession != null) {
        lastViewerSession = state.viewerSession
    }
    var lastEditingItem by remember { mutableStateOf<MediaItem?>(null) }
    if (state.editingItem != null) {
        lastEditingItem = state.editingItem
    }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var showHiddenAlbumsSheet by remember { mutableStateOf(false) }
    var renamingItem by remember { mutableStateOf<MediaItem?>(null) }
    var albumOpDialog by remember { mutableStateOf<AlbumOpDialogState?>(null) }

    LaunchedEffect(state.shouldCloseActivity) {
        if (state.shouldCloseActivity) {
            onCloseActivity()
        }
    }

    LaunchedEffect(state.snackbar?.id) {
        val sb = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val dismissJob = launch {
            delay(sb.durationMillis)
            snackbarHostState.currentSnackbarData?.dismiss()
        }
        val result = try {
            snackbarHostState.showSnackbar(
                message = sb.message,
                actionLabel = sb.actionLabel,
                withDismissAction = false,
                duration = SnackbarDuration.Indefinite,
            )
        } finally {
            dismissJob.cancel()
        }
        viewModel.consumeSnackbar(sb.id)
        if (result == SnackbarResult.ActionPerformed && !sb.undoTrashItems.isNullOrEmpty()) {
            viewModel.restoreFromTrash(sb.undoTrashItems)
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
            state.editingItem != null -> {
                if (state.closeActivityOnEditorExit) {
                    onCloseActivity()
                } else {
                    viewModel.closeEditor()
                }
            }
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

    val isViewerVisible = state.viewerSession != null && state.editingItem == null
    val isEditorVisible = state.editingItem != null

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1: Base Gallery (or External Loading / Permission Gate)
        when {
            state.isOpeningExternalUri && state.viewerSession == null && state.editingItem == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }
            state.isSecureLockscreenSession ||
                state.mode == GalleryMode.VIEW_SINGLE ||
                state.viewerSession?.isSecureMode == true -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            }
            !state.hasMediaPermission -> {
                if (state.viewerSession == null &&
                    state.editingItem == null &&
                    !state.closeActivityOnViewerExit &&
                    !state.closeActivityOnEditorExit
                ) {
                    PermissionGateScreen(
                        onGrantPermission = onRequestPermissions,
                        onOpenSettings = onOpenAppSettings,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black),
                    )
                }
            }
            else -> {
                val openAlbum = state.openAlbum
                val isTrashAlbum = openAlbum?.smartType == SmartAlbumType.TRASH
                val activeList: List<MediaItem> = when {
                    state.searchActive -> state.searchResults
                    openAlbum != null -> state.openAlbumItems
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

                fun handleGridItemClick(
                    item: MediaItem,
                    index: Int,
                    listOverride: List<MediaItem> = activeList,
                    trashOverride: Boolean = isTrashAlbum,
                ) {
                    when (state.mode) {
                        GalleryMode.PICK_SINGLE -> onPickComplete(listOf(item))
                        GalleryMode.PICK_MULTIPLE -> viewModel.toggleSelection(item.id)
                        GalleryMode.NORMAL, GalleryMode.VIEW_SINGLE -> {
                            if (state.selectedIds.isNotEmpty()) {
                                viewModel.toggleSelection(item.id)
                            } else {
                                viewModel.openViewer(listOverride, index, isTrash = trashOverride)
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

                val topBarMode = when {
                    state.searchActive -> TopBarMode.SEARCH
                    state.mode == GalleryMode.NORMAL && state.selectedIds.isNotEmpty() -> TopBarMode.SELECTION
                    openAlbum != null -> TopBarMode.ALBUM
                    state.mode == GalleryMode.PICK_SINGLE || state.mode == GalleryMode.PICK_MULTIPLE -> TopBarMode.PICKER
                    else -> TopBarMode.MAIN
                }

                val contentRoute: GalleryContentRoute = when {
                    state.searchActive -> GalleryContentRoute.Search
                    openAlbum != null -> GalleryContentRoute.AlbumDetail(openAlbum)
                    else -> GalleryContentRoute.Tab(state.selectedTab)
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    snackbarHost = {
                        if (!isViewerVisible && !isEditorVisible) {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .navigationBarsPadding()
                                    .padding(bottom = if (metrics.isShortScreen) 72.dp else 86.dp),
                            )
                        }
                    },
                    topBar = {
                        AnimatedContent(
                            targetState = topBarMode,
                            transitionSpec = {
                                (fadeIn(tween(190)) + slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                                    initialOffsetY = { -it / 6 },
                                )) togetherWith fadeOut(tween(120))
                            },
                            label = "galleryTopBar",
                        ) { mode ->
                            when (mode) {
                                TopBarMode.SEARCH -> {
                                    SearchTopBar(
                                        query = state.searchQuery,
                                        onQueryChange = { viewModel.updateSearchQuery(it) },
                                        onBack = { viewModel.setSearchActive(false) },
                                    )
                                }
                                TopBarMode.SELECTION -> {
                                    TopAppBar(
                                        windowInsets = safeTopBarInsets,
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        ),
                                        navigationIcon = {
                                            ExpressiveIconButton(
                                                onClick = { viewModel.clearSelection() },
                                                size = 40.dp,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.close),
                                                )
                                            }
                                        },
                                        title = {
                                            Text(
                                                text = stringResource(R.string.selected_count, state.selectedIds.size),
                                                style = if (metrics.isNarrowPhone) {
                                                    MaterialTheme.typography.titleMediumEmphasized
                                                } else {
                                                    MaterialTheme.typography.titleLargeEmphasized
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        actions = {
                                            ExpressiveIconButton(
                                                onClick = { viewModel.selectAll(activeList) },
                                                size = topBarActionSize,
                                                modifier = Modifier.padding(end = 4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SelectAll,
                                                    contentDescription = stringResource(R.string.select_all),
                                                )
                                            }
                                        },
                                    )
                                }
                                TopBarMode.ALBUM -> {
                                    val titleAlbum = openAlbum
                                    TopAppBar(
                                        windowInsets = safeTopBarInsets,
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        ),
                                        navigationIcon = {
                                            ExpressiveIconButton(
                                                onClick = { viewModel.closeAlbum() },
                                                size = 40.dp,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                    contentDescription = stringResource(R.string.back),
                                                )
                                            }
                                        },
                                        title = {
                                            Column {
                                                Text(
                                                    text = titleAlbum?.title.orEmpty(),
                                                    style = if (metrics.isNarrowPhone) {
                                                        MaterialTheme.typography.titleMediumEmphasized
                                                    } else {
                                                        MaterialTheme.typography.titleLargeEmphasized
                                                    },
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
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        },
                                        actions = {
                                            if (isTrashAlbum && activeList.isNotEmpty()) {
                                                ExpressivePressSurface(
                                                    onClick = { showEmptyTrashDialog = true },
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                                    pressedScale = 0.93f,
                                                    modifier = Modifier.padding(end = 4.dp),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteSweep,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text(
                                                            text = stringResource(R.string.action_empty_trash),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    }
                                                }
                                            }
                                            ExpressiveIconButton(
                                                onClick = { viewModel.toggleGridColumns() },
                                                size = topBarActionSize,
                                                modifier = Modifier.padding(end = 4.dp),
                                            ) {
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
                                TopBarMode.PICKER -> {
                                    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
                                        TopAppBar(
                                            windowInsets = safeTopBarInsets,
                                            colors = TopAppBarDefaults.topAppBarColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            ),
                                            navigationIcon = {
                                                ExpressiveIconButton(
                                                    onClick = onCloseActivity,
                                                    size = 40.dp,
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                                ) {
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
                                                    style = if (metrics.isNarrowPhone) {
                                                        MaterialTheme.typography.titleMediumEmphasized
                                                    } else {
                                                        MaterialTheme.typography.titleLargeEmphasized
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            actions = {
                                                ExpressiveIconButton(
                                                    onClick = { viewModel.setSearchActive(true) },
                                                    size = topBarActionSize,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Search,
                                                        contentDescription = stringResource(R.string.search_action),
                                                    )
                                                }
                                                if (state.selectedTab != BottomTab.ALBUMS) {
                                                    ExpressiveIconButton(
                                                        onClick = { viewModel.toggleGridColumns() },
                                                        size = topBarActionSize,
                                                        modifier = Modifier.padding(end = 4.dp),
                                                    ) {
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
                                            },
                                        )
                                        if (state.mode == GalleryMode.PICK_MULTIPLE) {
                                            PickerTabSwitcherBar(
                                                selectedTab = state.selectedTab,
                                                onSelectTab = { tab -> viewModel.selectTab(tab) },
                                            )
                                        }
                                    }
                                }
                                TopBarMode.MAIN -> {
                                    val titleText = when (state.selectedTab) {
                                        BottomTab.PHOTOS -> stringResource(R.string.app_name)
                                        BottomTab.ALBUMS -> stringResource(R.string.nav_albums)
                                        BottomTab.FAVORITES -> stringResource(R.string.nav_favorites)
                                    }
                                    TopAppBar(
                                        windowInsets = safeTopBarInsets,
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        ),
                                        title = {
                                            AnimatedContent(
                                                targetState = titleText,
                                                transitionSpec = {
                                                    fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                                                },
                                                label = "mainTopBarTitle",
                                            ) { text ->
                                                Text(
                                                    text = text,
                                                    style = if (metrics.isCompactControls) {
                                                        MaterialTheme.typography.titleLargeEmphasized
                                                    } else {
                                                        MaterialTheme.typography.headlineMediumEmphasized
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        },
                                        actions = {
                                            ExpressiveIconButton(
                                                onClick = { viewModel.setSearchActive(true) },
                                                size = topBarActionSize,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Search,
                                                    contentDescription = stringResource(R.string.search_action),
                                                )
                                            }
                                            if (state.selectedTab != BottomTab.ALBUMS) {
                                                ExpressiveIconButton(
                                                    onClick = { viewModel.toggleGridColumns() },
                                                    size = topBarActionSize,
                                                ) {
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
                                            if (state.selectedTab == BottomTab.ALBUMS) {
                                                var showAlbumsMenu by remember { mutableStateOf(false) }
                                                Box {
                                                    ExpressiveIconButton(
                                                        onClick = { showAlbumsMenu = true },
                                                        size = topBarActionSize,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.MoreVert,
                                                            contentDescription = stringResource(R.string.action_more),
                                                        )
                                                    }
                                                    DropdownMenu(
                                                        expanded = showAlbumsMenu,
                                                        onDismissRequest = { showAlbumsMenu = false },
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = {
                                                                val countSuffix = if (state.hiddenAlbums.isNotEmpty()) {
                                                                    " (${state.hiddenAlbums.size})"
                                                                } else {
                                                                    ""
                                                                }
                                                                Text(stringResource(R.string.hidden_albums_title) + countSuffix)
                                                            },
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.VisibilityOff,
                                                                    contentDescription = null,
                                                                )
                                                            },
                                                            onClick = {
                                                                showAlbumsMenu = false
                                                                showHiddenAlbumsSheet = true
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                            ExpressiveIconButton(
                                                onClick = { viewModel.openSmartAlbum(SmartAlbumType.TRASH) },
                                                size = topBarActionSize,
                                                modifier = Modifier.padding(end = 4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = stringResource(R.string.trash_title),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding()),
                    ) {
                        AnimatedContent(
                            targetState = contentRoute,
                            transitionSpec = {
                                when {
                                    initialState is GalleryContentRoute.Tab && targetState is GalleryContentRoute.Tab -> {
                                        val direction = if (
                                            (targetState as GalleryContentRoute.Tab).tab.ordinal >=
                                            (initialState as GalleryContentRoute.Tab).tab.ordinal
                                        ) {
                                            1
                                        } else {
                                            -1
                                        }
                                        (slideInHorizontally(
                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f),
                                            initialOffsetX = { fullWidth ->
                                                (fullWidth * 0.14f * direction).roundToInt()
                                            },
                                        ) + fadeIn(tween(210)) + scaleIn(
                                            initialScale = 0.975f,
                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f),
                                        )) togetherWith (slideOutHorizontally(
                                            animationSpec = tween(160),
                                            targetOffsetX = { fullWidth ->
                                                (-fullWidth * 0.10f * direction).roundToInt()
                                            },
                                        ) + fadeOut(tween(130)))
                                    }
                                    targetState is GalleryContentRoute.AlbumDetail &&
                                        initialState !is GalleryContentRoute.AlbumDetail -> {
                                        // Forward album drill-down
                                        (slideInHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 440f),
                                            initialOffsetX = { fullWidth -> (fullWidth * 0.18f).roundToInt() },
                                        ) + fadeIn(tween(210)) + scaleIn(
                                            initialScale = 0.96f,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 440f),
                                        )) togetherWith (slideOutHorizontally(
                                            animationSpec = tween(170),
                                            targetOffsetX = { fullWidth -> (-fullWidth * 0.08f).roundToInt() },
                                        ) + fadeOut(tween(140)))
                                    }
                                    initialState is GalleryContentRoute.AlbumDetail &&
                                        targetState !is GalleryContentRoute.AlbumDetail -> {
                                        // Pop back from album detail
                                        (slideInHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 440f),
                                            initialOffsetX = { fullWidth -> (-fullWidth * 0.10f).roundToInt() },
                                        ) + fadeIn(tween(200)) + scaleIn(
                                            initialScale = 0.975f,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 440f),
                                        )) togetherWith (slideOutHorizontally(
                                            animationSpec = tween(160),
                                            targetOffsetX = { fullWidth -> (fullWidth * 0.18f).roundToInt() },
                                        ) + fadeOut(tween(130)))
                                    }
                                    else -> {
                                        // Search open/close
                                        (slideInVertically(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                                            initialOffsetY = { (it * 0.05f).roundToInt() },
                                        ) + fadeIn(tween(200)) + scaleIn(
                                            initialScale = 0.975f,
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                                        )) togetherWith fadeOut(tween(130))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "galleryMainContent",
                        ) { route ->
                            when (route) {
                                GalleryContentRoute.Search -> {
                                    val isQueryBlank = state.searchQuery.isBlank()
                                    val searchResults = state.searchResults
                                    AnimatedContent(
                                        targetState = isQueryBlank,
                                        transitionSpec = {
                                            (fadeIn(tween(180)) + scaleIn(
                                                initialScale = 0.98f,
                                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                                            )) togetherWith fadeOut(tween(120))
                                        },
                                        label = "searchResultsMode",
                                    ) { blank ->
                                        if (blank) {
                                            SearchQuickAccessList(
                                                albums = state.albums,
                                                videosCount = state.videosCount,
                                                favoritesCount = state.favoriteMedia.size,
                                                screenshotsCount = state.screenshotsCount,
                                                trashCount = state.trashedMedia.size,
                                                showTrashShortcut = state.mode == GalleryMode.NORMAL,
                                                onOpenSmartAlbum = { smart ->
                                                    viewModel.setSearchActive(false)
                                                    viewModel.openSmartAlbum(smart)
                                                },
                                                onOpenAlbum = { album ->
                                                    viewModel.setSearchActive(false)
                                                    viewModel.openBucketAlbum(album)
                                                },
                                            )
                                        } else {
                                            FlatPhotosGrid(
                                                items = searchResults,
                                                thumbnailCache = viewModel.thumbnailCache,
                                                columns = state.gridColumns,
                                                selectedIds = state.selectedIds,
                                                isSelectionMode = isSelectionMode,
                                                emptyIcon = Icons.Rounded.Search,
                                                emptyTitle = stringResource(R.string.empty_search_title),
                                                emptySubtitle = stringResource(R.string.empty_search_subtitle),
                                                onItemClick = { item, idx ->
                                                    handleGridItemClick(item, idx, searchResults, false)
                                                },
                                                onItemLongClick = ::handleGridItemLongClick,
                                                onChangeColumns = { viewModel.setGridColumns(it) },
                                            )
                                        }
                                    }
                                }
                                is GalleryContentRoute.AlbumDetail -> {
                                    val dest = route.destination
                                    val routeIsTrash = dest.smartType == SmartAlbumType.TRASH
                                    val routeItems = state.openAlbumItems
                                    if (routeIsTrash) {
                                        FlatPhotosGrid(
                                            items = routeItems,
                                            thumbnailCache = viewModel.thumbnailCache,
                                            columns = state.gridColumns,
                                            selectedIds = state.selectedIds,
                                            isSelectionMode = isSelectionMode,
                                            emptyIcon = Icons.Rounded.DeleteOutline,
                                            emptyTitle = stringResource(R.string.empty_trash_title),
                                            emptySubtitle = stringResource(R.string.empty_trash_subtitle),
                                            onItemClick = { item, idx ->
                                                handleGridItemClick(item, idx, routeItems, true)
                                            },
                                            onItemLongClick = ::handleGridItemLongClick,
                                            gridState = albumDetailGridState,
                                            onChangeColumns = { viewModel.setGridColumns(it) },
                                        )
                                    } else {
                                        val albumGroups = state.openAlbumGroups
                                        GroupedPhotosGrid(
                                            groups = albumGroups,
                                            allItems = routeItems,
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
                                            onItemClick = { item, idx ->
                                                handleGridItemClick(item, idx, routeItems, false)
                                            },
                                            onItemLongClick = ::handleGridItemLongClick,
                                            gridState = albumDetailGridState,
                                            onChangeColumns = { viewModel.setGridColumns(it) },
                                            enableFastScrubber = true,
                                            isRefreshing = state.isRefreshing,
                                            onRefresh = { viewModel.pullToRefresh() },
                                            emptyEmblemShape = MaterialShapes.SoftBurst.toShape(),
                                        )
                                    }
                                }
                                is GalleryContentRoute.Tab -> {
                                    when (route.tab) {
                                        BottomTab.PHOTOS -> {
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
                                                onItemClick = { item, idx ->
                                                    handleGridItemClick(item, idx, state.allMedia, false)
                                                },
                                                onItemLongClick = ::handleGridItemLongClick,
                                                gridState = photosGridState,
                                                onChangeColumns = { viewModel.setGridColumns(it) },
                                                enableFastScrubber = true,
                                                isRefreshing = state.isRefreshing,
                                                onRefresh = { viewModel.pullToRefresh() },
                                                emptyEmblemShape = MaterialShapes.SoftBurst.toShape(),
                                            )
                                        }
                                        BottomTab.ALBUMS -> {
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
                                                gridState = albumsGridState,
                                                onHideAlbum = if (state.mode == GalleryMode.NORMAL) {
                                                    { album -> viewModel.hideAlbum(album) }
                                                } else {
                                                    null
                                                },
                                            )
                                        }
                                        BottomTab.FAVORITES -> {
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
                                                onItemClick = { item, idx ->
                                                    handleGridItemClick(item, idx, state.favoriteMedia, false)
                                                },
                                                onItemLongClick = ::handleGridItemLongClick,
                                                gridState = favoritesGridState,
                                                onChangeColumns = { viewModel.setGridColumns(it) },
                                                enableFastScrubber = true,
                                                isRefreshing = state.isRefreshing,
                                                onRefresh = { viewModel.pullToRefresh() },
                                                emptyEmblemShape = MaterialShapes.Heart.toShape(),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Floating Pill Overlays (spring slide + scale + fade, zero shadow clipping)
                        val showPickerPill = state.mode == GalleryMode.PICK_MULTIPLE
                        val showSelectionPill = !showPickerPill &&
                            state.mode == GalleryMode.NORMAL &&
                            state.selectedIds.isNotEmpty()
                        val showNavPill = !showPickerPill &&
                            !showSelectionPill &&
                            openAlbum == null &&
                            !state.searchActive

                        val pillEnter = slideInVertically(
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 440f),
                            initialOffsetY = { it / 2 },
                        ) + fadeIn(tween(180)) + scaleIn(
                            initialScale = 0.92f,
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 440f),
                        )
                        val pillExit = slideOutVertically(
                            animationSpec = tween(140),
                            targetOffsetY = { it / 2 },
                        ) + fadeOut(tween(110)) + scaleOut(
                            targetScale = 0.92f,
                            animationSpec = tween(130),
                        )

                        AnimatedVisibility(
                            visible = showPickerPill,
                            enter = pillEnter,
                            exit = pillExit,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            PickerConfirmPill(
                                selectedCount = pickedItems.size,
                                onConfirm = { onPickComplete(pickedItems) },
                            )
                        }

                        AnimatedVisibility(
                            visible = showSelectionPill,
                            enter = pillEnter,
                            exit = pillExit,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            val allFav = selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite }
                            val singleEditable = selectedItems.size == 1 && !selectedItems.first().isExternalOnly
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
                                canRename = singleEditable,
                                onRename = {
                                    selectedItems.firstOrNull()?.let { renamingItem = it }
                                },
                                onMoveToAlbum = {
                                    if (selectedItems.isNotEmpty()) {
                                        albumOpDialog = AlbumOpDialogState(items = selectedItems, isMove = true)
                                    }
                                },
                                onCopyToAlbum = {
                                    if (selectedItems.isNotEmpty()) {
                                        albumOpDialog = AlbumOpDialogState(items = selectedItems, isMove = false)
                                    }
                                },
                            )
                        }

                        AnimatedVisibility(
                            visible = showNavPill,
                            enter = pillEnter,
                            exit = pillExit,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            FloatingNavPill(
                                selectedTab = state.selectedTab,
                                onSelectTab = { tab -> viewModel.selectTab(tab) },
                            )
                        }
                    }
                }
            }
        }

        // Layer 2: Fullscreen Media Viewer with smooth spring enter/exit
        AnimatedVisibility(
            visible = isViewerVisible,
            enter = fadeIn(tween(190)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f),
            ),
            exit = fadeOut(tween(150)) + scaleOut(
                targetScale = 0.92f,
                animationSpec = tween(160),
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            val sessionToRender = state.viewerSession ?: lastViewerSession
            if (sessionToRender != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    key(sessionToRender.sessionId) {
                        MediaViewerScreen(
                            session = sessionToRender,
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
                            onShare = { item -> if (!sessionToRender.isSecureMode) onShareItems(listOf(item)) },
                            onEdit = { item -> if (!sessionToRender.isSecureMode) viewModel.openEditor(item) },
                            onToggleFavorite = { item ->
                                if (!sessionToRender.isSecureMode) {
                                    viewModel.requestFavorite(listOf(item), !item.isFavorite)
                                }
                            },
                            onTrash = { item -> if (!sessionToRender.isSecureMode) viewModel.requestTrash(listOf(item), true) },
                            onRestore = { item -> if (!sessionToRender.isSecureMode) viewModel.requestTrash(listOf(item), false) },
                            onDeleteForever = { item -> if (!sessionToRender.isSecureMode) viewModel.requestDeleteForever(listOf(item)) },
                            onSetWallpaper = { item -> if (!sessionToRender.isSecureMode && !sessionToRender.isTrashViewer) onSetWallpaper(item) },
                            onRename = { item ->
                                if (!sessionToRender.isSecureMode && !sessionToRender.isTrashViewer) {
                                    renamingItem = item
                                }
                            },
                            onMoveToAlbum = { item ->
                                if (!sessionToRender.isSecureMode && !sessionToRender.isTrashViewer) {
                                    albumOpDialog = AlbumOpDialogState(items = listOf(item), isMove = true)
                                }
                            },
                            onCopyToAlbum = { item ->
                                if (!sessionToRender.isSecureMode && !sessionToRender.isTrashViewer) {
                                    albumOpDialog = AlbumOpDialogState(items = listOf(item), isMove = false)
                                }
                            },
                        )
                    }
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 560.dp)
                            .navigationBarsPadding()
                            .padding(bottom = if (metrics.isShortScreen) 76.dp else 92.dp),
                    )
                }
            }
        }

        // Layer 3: Built-In Photo Editor with smooth spring enter/exit
        AnimatedVisibility(
            visible = isEditorVisible,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 440f),
                initialOffsetY = { (it * 0.12f).roundToInt() },
            ) + fadeIn(tween(200)) + scaleIn(
                initialScale = 0.97f,
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 440f),
            ),
            exit = slideOutVertically(
                animationSpec = tween(160),
                targetOffsetY = { (it * 0.10f).roundToInt() },
            ) + fadeOut(tween(140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val itemToRender = state.editingItem ?: lastEditingItem
            if (itemToRender != null) {
                val failMsg = stringResource(R.string.msg_save_failed)
                Box(modifier = Modifier.fillMaxSize()) {
                    PhotoEditorScreen(
                        item = itemToRender,
                        thumbnailCache = viewModel.thumbnailCache,
                        onCancel = {
                            if (state.closeActivityOnEditorExit) {
                                onCloseActivity()
                            } else {
                                viewModel.closeEditor()
                            }
                        },
                        onSaved = { uri, overwritten ->
                            if (state.closeActivityOnEditorExit) {
                                onEditComplete(uri)
                            } else {
                                viewModel.onEditedCopySaved(uri, overwritten)
                            }
                        },
                        onSaveFailed = { viewModel.showSnackbar(failMsg) },
                    )
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 560.dp)
                            .navigationBarsPadding()
                            .padding(bottom = if (metrics.isShortScreen) 76.dp else 92.dp),
                    )
                }
            }
        }
    }

    if (showEmptyTrashDialog) {
        val trashItems = state.trashedMedia
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            modifier = Modifier.widthIn(max = 560.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.empty_trash_confirm_title)) },
            text = { Text(stringResource(R.string.empty_trash_confirm_message, trashItems.size)) },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashDialog = false
                        if (trashItems.isNotEmpty()) {
                            viewModel.requestDeleteForever(trashItems)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.action_delete_forever))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showEmptyTrashDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showHiddenAlbumsSheet) {
        HiddenAlbumsSheet(
            hiddenAlbums = state.hiddenAlbums,
            hideFromPhotos = state.hideHiddenFromPhotos,
            thumbnailCache = viewModel.thumbnailCache,
            onToggleHideFromPhotos = { viewModel.setHideHiddenFromPhotos(it) },
            onUnhideAlbum = { viewModel.unhideAlbum(it) },
            onDismiss = { showHiddenAlbumsSheet = false },
        )
    }

    val targetRename = renamingItem
    if (targetRename != null) {
        RenameMediaDialog(
            item = targetRename,
            onConfirm = { newName ->
                renamingItem = null
                viewModel.renameMediaItem(targetRename, newName)
            },
            onDismiss = { renamingItem = null },
        )
    }

    val opState = albumOpDialog
    if (opState != null) {
        AlbumPickerSheet(
            isMove = opState.isMove,
            itemCount = opState.items.size,
            albums = state.albums,
            thumbnailCache = viewModel.thumbnailCache,
            onSelectAlbum = { albumName, existingRelPath ->
                albumOpDialog = null
                if (opState.isMove) {
                    viewModel.moveItemsToAlbum(opState.items, albumName, existingRelPath)
                } else {
                    viewModel.copyItemsToAlbum(opState.items, albumName, existingRelPath)
                }
            },
            onDismiss = { albumOpDialog = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HiddenAlbumsSheet(
    hiddenAlbums: List<Album>,
    hideFromPhotos: Boolean,
    thumbnailCache: org.avium.gallery.data.ThumbnailCache,
    onToggleHideFromPhotos: (Boolean) -> Unit,
    onUnhideAlbum: (Album) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.hidden_albums_title),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Surface(
                onClick = { onToggleHideFromPhotos(!hideFromPhotos) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceBright,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.hidden_albums_hide_from_photos),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = hideFromPhotos,
                        onCheckedChange = onToggleHideFromPhotos,
                        thumbContent = {
                            Icon(
                                imageVector = if (hideFromPhotos) Icons.Rounded.Check else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = if (hideFromPhotos) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                modifier = Modifier.size(SwitchDefaults.IconSize),
                            )
                        },
                    )
                }
            }
            if (hiddenAlbums.isEmpty()) {
                Text(
                    text = stringResource(R.string.hidden_albums_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp, horizontal = 4.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    hiddenAlbums.forEachIndexed { index, album ->
                        SegmentedListItem(
                            onClick = { onUnhideAlbum(album) },
                            modifier = Modifier.heightIn(min = 72.dp),
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = hiddenAlbums.size,
                            ),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.surfaceBright,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            leadingContent = {
                                AsyncMediaImage(
                                    item = album.coverItem,
                                    thumbnailCache = thumbnailCache,
                                    sizePx = 180,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = if (album.count == 1) {
                                        stringResource(R.string.items_count_one, album.count)
                                    } else {
                                        stringResource(R.string.items_count_other, album.count)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingContent = {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.action_unhide),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            },
                        ) {
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameMediaDialog(
    item: MediaItem,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialBase = remember(item.displayName) {
        val name = item.displayName
        val dot = name.lastIndexOf('.')
        if (dot > 0) name.substring(0, dot) else name
    }
    val extSuffix = remember(item.displayName) {
        val name = item.displayName
        val dot = name.lastIndexOf('.')
        if (dot > 0) name.substring(dot) else ""
    }
    var text by remember(item.id) { mutableStateOf(initialBase) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 560.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(28.dp),
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.rename_dialog_hint)) },
                suffix = if (extSuffix.isNotEmpty()) {
                    { Text(extSuffix, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                enabled = text.trim().isNotEmpty() && text.trim() != initialBase,
                onClick = { onConfirm(text.trim()) },
            ) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlbumPickerSheet(
    isMove: Boolean,
    itemCount: Int,
    albums: List<Album>,
    thumbnailCache: org.avium.gallery.data.ThumbnailCache,
    onSelectAlbum: (albumName: String, existingRelativePath: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showNewAlbumInput by remember { mutableStateOf(false) }
    var newAlbumName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = stringResource(
                        if (isMove) R.string.action_move_to_album else R.string.action_copy_to_album,
                    ),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (itemCount == 1) {
                        stringResource(R.string.items_count_one, itemCount)
                    } else {
                        stringResource(R.string.items_count_other, itemCount)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Create new album action / inline input
            if (showNewAlbumInput) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = newAlbumName,
                            onValueChange = { newAlbumName = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.album_picker_new_hint)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            OutlinedButton(onClick = { showNewAlbumInput = false }) {
                                Text(stringResource(R.string.cancel))
                            }
                            Button(
                                enabled = newAlbumName.trim().isNotEmpty(),
                                onClick = {
                                    onSelectAlbum(newAlbumName.trim(), null)
                                },
                            ) {
                                Text(stringResource(R.string.done))
                            }
                        }
                    }
                }
            } else {
                ExpressivePressSurface(
                    onClick = { showNewAlbumInput = true },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.album_picker_new_album),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }

            if (albums.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    albums.forEachIndexed { index, album ->
                        SegmentedListItem(
                            onClick = {
                                val relPath = album.coverItem.relativePath.takeIf { it.isNotBlank() }
                                onSelectAlbum(album.name, relPath)
                            },
                            modifier = Modifier.heightIn(min = 72.dp),
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = albums.size,
                            ),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.surfaceBright,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            leadingContent = {
                                AsyncMediaImage(
                                    item = album.coverItem,
                                    thumbnailCache = thumbnailCache,
                                    sizePx = 180,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = if (album.count == 1) {
                                        stringResource(R.string.items_count_one, album.count)
                                    } else {
                                        stringResource(R.string.items_count_other, album.count)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        ) {
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PickerTabSwitcherBar(
    selectedTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val tabs = listOf(
        Triple(BottomTab.PHOTOS, Icons.Rounded.PhotoLibrary, R.string.nav_photos),
        Triple(BottomTab.ALBUMS, Icons.Rounded.Collections, R.string.nav_albums),
        Triple(BottomTab.FAVORITES, Icons.Rounded.Favorite, R.string.nav_favorites),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.horizontalPadding, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, (tab, icon, labelRes) ->
            val selected = selectedTab == tab
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            FilledTonalToggleButton(
                checked = selected,
                onCheckedChange = { onSelectTab(tab) },
                shapes = shapes,
                contentPadding = PaddingValues(
                    horizontal = if (metrics.isNarrowPhone) 8.dp else 12.dp,
                    vertical = 8.dp,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class SearchQuickCategory(
    val type: SmartAlbumType,
    val icon: ImageVector,
    val label: String,
    val count: Int,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchQuickAccessList(
    albums: List<Album>,
    videosCount: Int,
    favoritesCount: Int,
    screenshotsCount: Int,
    trashCount: Int,
    showTrashShortcut: Boolean,
    onOpenSmartAlbum: (SmartAlbumType) -> Unit,
    onOpenAlbum: (Album) -> Unit,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val layoutDirection = LocalLayoutDirection.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cutoutPadding = WindowInsets.displayCutout
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    val horizontalPad = metrics.horizontalPadding
    val videosLabel = stringResource(R.string.album_videos)
    val favoritesLabel = stringResource(R.string.album_favorites)
    val screenshotsLabel = stringResource(R.string.album_screenshots)
    val trashLabel = stringResource(R.string.album_trash)

    val categories = remember(
        videosCount,
        favoritesCount,
        screenshotsCount,
        trashCount,
        showTrashShortcut,
        videosLabel,
        favoritesLabel,
        screenshotsLabel,
        trashLabel,
    ) {
        buildList {
            add(SearchQuickCategory(SmartAlbumType.VIDEOS, Icons.Rounded.Videocam, videosLabel, videosCount))
            add(SearchQuickCategory(SmartAlbumType.FAVORITES, Icons.Rounded.Favorite, favoritesLabel, favoritesCount))
            add(SearchQuickCategory(SmartAlbumType.SCREENSHOTS, Icons.Rounded.Smartphone, screenshotsLabel, screenshotsCount))
            if (showTrashShortcut) {
                add(SearchQuickCategory(SmartAlbumType.TRASH, Icons.Rounded.DeleteOutline, trashLabel, trashCount))
            }
        }
    }
    val topAlbums = remember(albums) { albums.take(6) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(
            start = horizontalPad + cutoutPadding.calculateStartPadding(layoutDirection),
            end = horizontalPad + cutoutPadding.calculateEndPadding(layoutDirection),
            top = 8.dp,
            bottom = navBottom + 32.dp,
        ),
    ) {
        item(key = "search_smart_header") {
            Text(
                text = stringResource(R.string.album_smart_section),
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(start = 8.dp, top = 12.dp, bottom = 8.dp),
            )
        }
        item(key = "search_smart_group") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                categories.forEachIndexed { index, cat ->
                    SegmentedListItem(
                        onClick = { onOpenSmartAlbum(cat.type) },
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = categories.size,
                        ),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceBright,
                        ),
                        contentPadding = PaddingValues(
                            horizontal = if (metrics.isNarrowPhone) 12.dp else 16.dp,
                            vertical = 10.dp,
                        ),
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(if (metrics.isNarrowPhone) 34.dp else 38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = cat.count.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (topAlbums.isNotEmpty()) {
            item(key = "search_albums_header") {
                Text(
                    text = stringResource(R.string.album_all_folders),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
                )
            }
            item(key = "search_albums_group") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    topAlbums.forEachIndexed { index, album ->
                        SegmentedListItem(
                            onClick = { onOpenAlbum(album) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = topAlbums.size,
                            ),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.surfaceBright,
                            ),
                            contentPadding = PaddingValues(
                                horizontal = if (metrics.isNarrowPhone) 12.dp else 16.dp,
                                vertical = 10.dp,
                            ),
                            leadingContent = {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.size(if (metrics.isNarrowPhone) 34.dp else 38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = album.count.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                        ) {
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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
    val metrics = rememberGalleryAdaptiveMetrics()
    val safeTopInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val iconSize = if (metrics.isNarrowPhone) 40.dp else 42.dp
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var wasImeVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) {
            focusManager.clearFocus(force = true)
        }
        wasImeVisible = imeVisible
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeTopInsets)
            .padding(
                horizontal = metrics.horizontalPadding,
                vertical = if (metrics.isShortScreen) 6.dp else 10.dp,
            ),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceBright,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .height(if (metrics.isShortScreen) 48.dp else 52.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpressiveIconButton(
                        onClick = onBack,
                        size = 40.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { focusManager.clearFocus(force = true) },
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn(tween(150)) + scaleIn(
                            initialScale = 0.78f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
                        ),
                        exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.78f),
                    ) {
                        ExpressiveIconButton(
                            onClick = { onQueryChange("") },
                            size = iconSize,
                        ) {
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionGateScreen(
    onGrantPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val metrics = rememberGalleryAdaptiveMetrics()
    val safeSystemInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(safeSystemInsets)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (metrics.isNarrowPhone) 20.dp else 32.dp,
                    vertical = 24.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = MaterialShapes.SoftBurst.toShape(),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(96.dp),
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
                style = MaterialTheme.typography.headlineSmallEmphasized,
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
                shapes = ButtonDefaults.shapes(),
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
            FilledTonalButton(
                onClick = onOpenSettings,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(
                    text = stringResource(R.string.permission_open_settings),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }
    }
}
