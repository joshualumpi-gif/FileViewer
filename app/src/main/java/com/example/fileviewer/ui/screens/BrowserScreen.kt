package com.example.fileviewer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fileviewer.data.FileItem
import com.example.fileviewer.data.SortOption
import com.example.fileviewer.data.ViewMode
import com.example.fileviewer.ui.components.*
import com.example.fileviewer.ui.theme.*
import com.example.fileviewer.viewmodel.BrowserItem
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    browserItems: List<BrowserItem>,
    currentPathString: String,
    currentPathName: String,
    searchQuery: String,
    sortOption: SortOption,
    viewMode: ViewMode,
    selectedItems: Set<FileItem>,
    isLoading: Boolean,
    scannedCount: Int,
    rootPath: String,
    currentDriveName: String,
    currentDriveRoot: String,
    onBackClick: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onViewModeChange: (ViewMode) -> Unit,
    onBreadcrumbClick: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    actions: FileItemActions,
    formatDate: (Long) -> String,
    formatSize: (Long) -> String,
    onDeleteSelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onCompressSelected: () -> Unit,
    onSaveScroll: (String, Int, Int) -> Unit,
    getSavedScroll: (String) -> Pair<Int, Int>,

    isPcTransferMode: Boolean = false,
    includeFavoritesInTransfer: Boolean = false,
    onToggleIncludeFavorites: (Boolean) -> Unit = {},

    isGroupedByDate: Boolean,
    onToggleGroupByDate: (Boolean) -> Unit,
    onToggleGroupSelection: (List<FileItem>) -> Unit
) {
    var isSearchActive by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()

    LaunchedEffect(currentPathString, viewMode, isGroupedByDate) {
        val (index, offset) = getSavedScroll(currentPathString)
        if (viewMode == ViewMode.LIST) listState.scrollToItem(index, offset)
        else gridState.scrollToItem(index, offset)
    }

    LaunchedEffect(listState, gridState, currentPathString, viewMode) {
        snapshotFlow<Pair<Int, Int>> {
            if (viewMode == ViewMode.LIST) listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            else gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        }.collect { (index, offset) -> onSaveScroll(currentPathString, index, offset) }
    }

    LaunchedEffect(searchQuery) { if (searchQuery.isNotEmpty()) isSearchActive = true }

    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }, containerColor = Color(0xFF1E1E1E), dragHandle = { BottomSheetDefaults.DragHandle() }) {
            Column(modifier = Modifier.padding(bottom = 32.dp)) {
                Text("Ansicht & Sortierung", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp), color = TextPrimary)

                // Gruppierung nur im Grid Mode erlauben/anzeigen? Oder global?
                // Hier global, wirkt sich aber nur visuell auf Grid aus (nach unserer Änderung)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onToggleGroupByDate(!isGroupedByDate) }.padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Nach Datum gruppieren (nur Raster)", color = TextPrimary, fontSize = 16.sp)
                    Switch(checked = isGroupedByDate, onCheckedChange = onToggleGroupByDate, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AccentOrange))
                }

                Divider(color = Color.Gray.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 8.dp))

                @Composable fun SortRow(text: String, option: SortOption) {
                    val enabled = !isGroupedByDate
                    Row(modifier = Modifier.fillMaxWidth().clickable(enabled = enabled) { onSortChange(option); showSortSheet = false }.padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(text, color = if(enabled) TextPrimary else Color.Gray, fontSize = 16.sp)
                        if (enabled) {
                            RadioButton(selected = sortOption == option, onClick = { onSortChange(option); showSortSheet = false }, colors = RadioButtonDefaults.colors(selectedColor = AccentOrange, unselectedColor = Color.Gray))
                        }
                    }
                }
                SortRow("Neueste zuerst", SortOption.DATE_NEWEST); SortRow("Größte zuerst", SortOption.SIZE_LARGEST); SortRow("Name (A → Z)", SortOption.NAME_ASC); SortRow("Name (Z → A)", SortOption.NAME_DESC)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selectedItems.isNotEmpty()) {
            TopAppBar(
                title = { Text("${selectedItems.size} ausgewählt", color = TextPrimary, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = onClearSelection) { Icon(Icons.Outlined.Close, "Abbrechen", tint = TextPrimary) } },
                actions = {
                    IconButton(onClick = { onDeleteSelected(); onClearSelection() }) { Icon(Icons.Outlined.Delete, "Löschen", tint = TextPrimary) }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) { Icon(Icons.Outlined.MoreVert, "Mehr", tint = TextPrimary) }
                        MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(12.dp))) {
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }, modifier = Modifier.background(DropdownBackground)) {
                                DropdownMenuItem(text = { Text("Alle auswählen", color = TextPrimary) }, onClick = { onSelectAll(); showMoreMenu = false })
                                DropdownMenuItem(text = { Text("Transfer Status ändern", color = AccentOrange) }, onClick = { actions.onPrepareTransfer(selectedItems.toList()); showMoreMenu = false })
                                DropdownMenuItem(text = { Text("Verschieben", color = TextPrimary) }, onClick = { onMoveSelected(); showMoreMenu = false })
                                DropdownMenuItem(text = { Text("Kopieren", color = TextPrimary) }, onClick = { onCopySelected(); showMoreMenu = false })
                                DropdownMenuItem(text = { Text("Komprimieren", color = TextPrimary) }, onClick = { onCompressSelected(); showMoreMenu = false })
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) { Icon(Icons.Default.ArrowBack, "Zurück", tint = TextPrimary) }
                Spacer(modifier = Modifier.width(8.dp))
                if (isSearchActive) {
                    BasicTextField(value = searchQuery, onValueChange = onSearchChange, modifier = Modifier.weight(1f).background(SurfaceLighter, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 8.dp), textStyle = TextStyle(color = TextPrimary, fontSize = 16.sp), singleLine = true, cursorBrush = SolidColor(AccentOrange), decorationBox = { inner -> if (searchQuery.isEmpty()) Text("Suchen...", color = Color.Gray); inner() })
                    IconButton(onClick = { isSearchActive = false; onSearchChange("") }) { Icon(Icons.Default.Close, "Schließen", tint = Color.Gray) }
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentPathName, style = MaterialTheme.typography.titleMedium, color = AccentOrange, maxLines = 1)
                        // Zählung: Nur Content Items zählen
                        val count = browserItems.count { it is BrowserItem.Content }
                        Text("$count Objekte", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    IconButton(onClick = { isSearchActive = true }) { Icon(Icons.Default.Search, "Suchen", tint = TextPrimary) }
                }
                IconButton(onClick = { onViewModeChange(if (viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST) }) { Icon(if (viewMode == ViewMode.LIST) Icons.Outlined.GridView else Icons.Outlined.List, "Ansicht", tint = TextPrimary) }
                Box {
                    IconButton(onClick = { showMoreMenu = true }) { Icon(Icons.Outlined.MoreVert, "Mehr", tint = TextPrimary) }
                    MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(12.dp))) {
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }, modifier = Modifier.background(DropdownBackground)) {
                            DropdownMenuItem(text = { Text("Alle auswählen", color = TextPrimary) }, onClick = { onSelectAll(); showMoreMenu = false })
                            DropdownMenuItem(text = { Text("Sortieren / Gruppieren", color = TextPrimary) }, onClick = { showSortSheet = true; showMoreMenu = false })
                        }
                    }
                }
            }
        }

        if (isPcTransferMode) {
            Surface(color = SurfaceLighter, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Favoriten synchronisieren", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Kopiert alle Favoriten automatisch hierher", style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 10.sp)
                    }
                    Switch(checked = includeFavoritesInTransfer, onCheckedChange = onToggleIncludeFavorites, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AccentOrange, uncheckedThumbColor = Color.Gray, uncheckedTrackColor = SurfaceDark), modifier = Modifier.scale(0.8f))
                }
            }
            Divider(color = BackgroundDark, thickness = 1.dp)
        }

        if (isLoading) {
            Column {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp), color = AccentOrange, trackColor = SurfaceLighter)
                Text(text = "$scannedCount Elemente durchsucht...", style = MaterialTheme.typography.labelSmall, color = AccentOrange, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
            }
        }

        if (!isSearchActive && selectedItems.isEmpty()) {
            BreadcrumbsBar(currentPath = currentPathString, driveRootPath = currentDriveRoot, driveName = currentDriveName, onBreadcrumbClick = onBreadcrumbClick)
        }
        Divider(color = SurfaceLighter, thickness = 1.dp)

        if (browserItems.isEmpty() && !isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(if (searchQuery.isNotEmpty()) "Keine Ergebnisse" else "Ordner ist leer", color = Color.Gray) }
        } else {
            val isSelectionMode = selectedItems.isNotEmpty()

            // --- LISTEN ANSICHT (LIST) ---
            if (viewMode == ViewMode.LIST) {
                // HIER IST DIE ÄNDERUNG: Wir filtern die Header raus!
                val listItems = remember(browserItems) {
                    browserItems.filterIsInstance<BrowserItem.Content>()
                }

                LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 80.dp)) {
                    items(listItems) { item ->
                        FileItemRow(
                            item = item.file,
                            isSelected = selectedItems.contains(item.file),
                            isSearching = searchQuery.isNotEmpty(),
                            isInternal = actions.isInternal(item.file),
                            isSelectionMode = isSelectionMode,
                            actions = actions,
                            formatDate = formatDate,
                            formatSize = formatSize
                        )
                    }
                }
            }
            // --- RASTER ANSICHT (GRID) - Mit Headern ---
            else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 100.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = browserItems,
                        span = { item -> if (item is BrowserItem.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) }
                    ) { item ->
                        when (item) {
                            is BrowserItem.Header -> {
                                val isGroupSelected = item.items.all { selectedItems.contains(it) }
                                DateHeader(
                                    title = item.title,
                                    isGroupSelected = isGroupSelected,
                                    onToggleGroup = { onToggleGroupSelection(item.items) },
                                    showSelectionButton = true // Im Grid zeigen wir den Button
                                )
                            }
                            is BrowserItem.Content -> {
                                FileItemGrid(
                                    item = item.file,
                                    isSelected = selectedItems.contains(item.file),
                                    isInternal = actions.isInternal(item.file),
                                    isSelectionMode = isSelectionMode,
                                    actions = actions
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// HEADER COMPOSABLE
@Composable
fun DateHeader(
    title: String,
    isGroupSelected: Boolean,
    onToggleGroup: () -> Unit,
    showSelectionButton: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp, start = 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )

        if (showSelectionButton) {
            IconButton(onClick = onToggleGroup, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = if (isGroupSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Gruppe auswählen",
                    tint = if (isGroupSelected) AccentOrange else Color.Gray
                )
            }
        }
    }
}