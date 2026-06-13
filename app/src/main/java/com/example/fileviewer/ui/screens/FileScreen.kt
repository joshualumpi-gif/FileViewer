package com.example.fileviewer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fileviewer.data.*
import com.example.fileviewer.ui.components.*
import com.example.fileviewer.ui.screens.BrowserScreen
import com.example.fileviewer.ui.screens.DashboardView
import com.example.fileviewer.ui.screens.MediaViewerScreen
import com.example.fileviewer.ui.theme.AccentOrange
import com.example.fileviewer.ui.theme.BackgroundDark
import com.example.fileviewer.viewmodel.FileViewModel
import com.google.accompanist.systemuicontroller.rememberSystemUiController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileScreen(
    viewModel: FileViewModel = viewModel()
) {
    val fileList by viewModel.files.collectAsState()
    val browserItems by viewModel.browserItems.collectAsState()
    val isGroupedByDate by viewModel.isGroupedByDate.collectAsState()

    val screenState by viewModel.screenState.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()

    val currentPathString by viewModel.currentPath.collectAsState()
    val currentPathName by viewModel.currentPathName.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val scannedCount by viewModel.scannedCount.collectAsState()
    val externalStorages by viewModel.externalStorages.collectAsState()
    val initialMediaIndex by viewModel.initialMediaIndex.collectAsState()
    val currentDriveName by viewModel.currentDriveName.collectAsState()
    val currentDriveRoot by viewModel.currentDriveRoot.collectAsState()
    val includeFavoritesInTransfer by viewModel.includeFavoritesInTransfer.collectAsState()

    val systemUiController = rememberSystemUiController()

    LaunchedEffect(screenState) {
        if (screenState != ScreenState.MEDIA_VIEWER) {
            systemUiController.setSystemBarsColor(color = BackgroundDark, darkIcons = false)
            systemUiController.isSystemBarsVisible = true
        }
    }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var fileToRename by remember { mutableStateOf<FileItem?>(null) }
    var fileForInfo by remember { mutableStateOf<FileItem?>(null) }
    var detailedInfo by remember { mutableStateOf<DetailedFileInfo?>(null) }

    LaunchedEffect(fileForInfo) {
        detailedInfo = if (fileForInfo != null) viewModel.getDetailedInfo(fileForInfo!!) else null
    }

    LaunchedEffect(Unit) {
        if (!viewModel.hasAllFilesPermission()) viewModel.requestAllFilesPermission()
    }

    BackHandler(enabled = true) {
        if (selectedItems.isNotEmpty()) viewModel.clearSelection() else viewModel.navigateBack()
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(onDismiss = { showCreateFolderDialog = false }, onConfirm = { name -> viewModel.createFolder(name); showCreateFolderDialog = false })
    }

    if (fileToRename != null) {
        RenameDialog(initialName = fileToRename!!.name, onDismiss = { fileToRename = null }, onConfirm = { newName -> viewModel.renameFile(fileToRename!!, newName); fileToRename = null })
    }

    if (fileForInfo != null && detailedInfo != null) {
        ModalBottomSheet(onDismissRequest = { fileForInfo = null }, containerColor = Color.Black, contentColor = Color.White, dragHandle = null) {
            FileInfoContent(item = fileForInfo!!, details = detailedInfo!!, onDismiss = { fileForInfo = null }, scrollState = rememberScrollState())
        }
    }

    val actions = remember(viewModel) {
        FileItemActions(
            onClick = { viewModel.openItem(it) }, onLongClick = { viewModel.toggleSelection(it) }, onSelect = { viewModel.toggleSelection(it) }, onDelete = { viewModel.deleteFile(it) },
            onRename = { fileToRename = it }, onInfo = { fileForInfo = it }, onMove = { viewModel.moveFile(it) }, onCopy = { viewModel.copyFile(it) }, onCompress = { viewModel.compressFile(it) },
            isInternal = { viewModel.isInternalFile(it) }, onPrepareTransfer = { viewModel.togglePcTransfer(it) }, onToggleFavorite = { viewModel.toggleFavorite(it) }, isFavorite = { viewModel.isFavorite(it) }, isInTransfer = { viewModel.isInPcTransfer(it) }
        )
    }

    Scaffold(
        containerColor = BackgroundDark,
        floatingActionButton = {
            if (screenState == ScreenState.BROWSER && selectedItems.isEmpty()) {
                FloatingActionButton(onClick = { showCreateFolderDialog = true }, containerColor = AccentOrange, contentColor = Color.Black, shape = RoundedCornerShape(16.dp)) { Icon(Icons.Outlined.CreateNewFolder, "Neuer Ordner") }
            }
        }
    ) { paddingValues ->

        // Kein SharedTransitionLayout mehr -> Stabilität!
        AnimatedContent(
            targetState = screenState,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ScreenTransition",
            modifier = Modifier.padding(paddingValues)
        ) { targetState ->

            when (targetState) {
                ScreenState.DASHBOARD -> {
                    DashboardView(
                        modifier = Modifier,
                        externalStorages = externalStorages, onInternalStorageClick = { viewModel.openInternalStorage() }, onExternalStorageClick = { viewModel.openExternalStorage(it) },
                        onCategoryClick = { viewModel.openCategory(it) }, onRefresh = { viewModel.triggerManualRefresh() }, onClearTransfer = { viewModel.clearPcTransferFolder() },
                        onFavoritesClick = { viewModel.openFavorites() }, onPcTransferClick = { viewModel.openPcTransferFolder() }
                    )
                }

                ScreenState.BROWSER -> {
                    BrowserScreen(
                        browserItems = browserItems,
                        currentPathString = currentPathString, currentPathName = currentPathName, searchQuery = searchQuery, sortOption = sortOption, viewMode = viewMode, selectedItems = selectedItems, isLoading = isLoading, scannedCount = scannedCount, rootPath = viewModel.rootPath, currentDriveName = currentDriveName, currentDriveRoot = currentDriveRoot,
                        onBackClick = { viewModel.navigateBack() }, onSearchChange = { viewModel.updateSearchQuery(it) }, onSortChange = { viewModel.setSortOption(it) }, onViewModeChange = { viewModel.setViewMode(it) }, onBreadcrumbClick = { viewModel.openPath(it) }, onSelectAll = { viewModel.selectAll() }, onClearSelection = { viewModel.clearSelection() },
                        actions = actions, onDeleteSelected = { selectedItems.forEach { viewModel.deleteFile(it) } }, onMoveSelected = { viewModel.moveFile(selectedItems.first()) }, onCopySelected = { viewModel.copyFile(selectedItems.first()) }, onCompressSelected = { viewModel.compressFile(selectedItems.first()) },
                        formatDate = { viewModel.formatDate(it) }, formatSize = { viewModel.formatSize(it) },
                        onSaveScroll = { path, index, offset -> viewModel.saveScrollPosition(path, index, offset) }, getSavedScroll = { viewModel.getScrollPosition(it) },

                        // KEINE Scope Parameter mehr!
                        isPcTransferMode = currentPathString.endsWith("_PC_Transfer"),
                        includeFavoritesInTransfer = includeFavoritesInTransfer,
                        onToggleIncludeFavorites = { viewModel.toggleIncludeFavoritesInTransfer(it) },
                        isGroupedByDate = isGroupedByDate,
                        onToggleGroupByDate = { viewModel.toggleGroupByDate(it) },
                        onToggleGroupSelection = { items -> viewModel.toggleGroupSelection(items) }
                    )
                }

                ScreenState.MEDIA_VIEWER -> {
                    MediaViewerScreen(
                        files = fileList, initialIndex = initialMediaIndex, onBack = { viewModel.navigateBack() }, actions = actions, viewModel = viewModel
                        // KEINE Scope Parameter mehr!
                    )
                }
            }
        }
    }
}