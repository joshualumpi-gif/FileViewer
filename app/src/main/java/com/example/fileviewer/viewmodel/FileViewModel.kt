package com.example.fileviewer.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fileviewer.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

// --- DATENSTRUKTUR FÜR DIE LISTE ---
sealed interface BrowserItem {
    data class Header(val title: String, val date: Long, val items: List<FileItem>) : BrowserItem
    data class Content(val file: FileItem) : BrowserItem
}

class FileViewModel(application: Application) : AndroidViewModel(application) {

    private val TAG = "FileViewerDebug"
    private val context = application.applicationContext
    val rootPath = Environment.getExternalStorageDirectory().absolutePath

    // --- STATE FLOWS ---
    private val _screenState = MutableStateFlow(ScreenState.DASHBOARD)
    val screenState = _screenState.asStateFlow()

    private val _rawFiles = MutableStateFlow<List<FileItem>>(emptyList())
    private val _foundFiles = MutableStateFlow<List<FileItem>>(emptyList())

    private val _pendingDeleteFiles = MutableStateFlow<Set<FileItem>>(emptySet())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _includeFavoritesInTransfer = MutableStateFlow(false)
    val includeFavoritesInTransfer = _includeFavoritesInTransfer.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NAME_ASC)
    val sortOption = _sortOption.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.LIST)
    val viewMode = _viewMode.asStateFlow()

    private val _selectedItems = MutableStateFlow<Set<FileItem>>(emptySet())
    val selectedItems = _selectedItems.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _scannedCount = MutableStateFlow(0)
    val scannedCount = _scannedCount.asStateFlow()

    private val _currentPath = MutableStateFlow(rootPath)
    val currentPath = _currentPath.asStateFlow()

    private val _currentPathName = MutableStateFlow("Interner Speicher")
    val currentPathName = _currentPathName.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack = _canGoBack.asStateFlow()

    private val _initialMediaIndex = MutableStateFlow(0)
    val initialMediaIndex = _initialMediaIndex.asStateFlow()

    private val _externalStorages = MutableStateFlow<List<StorageInfo>>(emptyList())
    val externalStorages = _externalStorages.asStateFlow()

    private val _isGroupedByDate = MutableStateFlow(false)
    val isGroupedByDate = _isGroupedByDate.asStateFlow()

    private var searchJob: Job? = null
    private val transferFolderPath = "$rootPath/_PC_Transfer"
    private val prefs = context.getSharedPreferences("file_viewer_prefs", Context.MODE_PRIVATE)

    private val _favoritePaths = MutableStateFlow<Set<String>>(emptySet())
    val favoritePaths = _favoritePaths.asStateFlow()

    private val _systemFavoritePaths = MutableStateFlow<Set<String>>(emptySet())

    val allFavorites = combine(_favoritePaths, _systemFavoritePaths) { local, system ->
        local + system
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _pcTransferFileNames = MutableStateFlow<Set<String>>(emptySet())
    val pcTransferFileNames = _pcTransferFileNames.asStateFlow()

    private val _scrollStates = mutableMapOf<String, Pair<Int, Int>>()

    private var isFavoritesMode = false
    private var currentCategoryMode: CategoryType? = null
    private val VIRTUAL_PATH_PREFIX = "virtual_category:"

    val currentDriveName = combine(_currentPath, _externalStorages) { path, storages ->
        if (path.startsWith(rootPath)) "Intern"
        else storages.find { path.startsWith(it.path) }?.name ?: "USB"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Speicher")

    val currentDriveRoot = combine(_currentPath, _externalStorages) { path, storages ->
        if (path.startsWith(rootPath)) rootPath
        else storages.find { path.startsWith(it.path) }?.path ?: "/"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), rootPath)

    // --- LOGIK: DATEIEN UND GRUPPIERUNG ---

    // 1. Basis-Liste (Suche oder Rohdaten)
    private val _baseFiles = combine(_rawFiles, _foundFiles, _searchQuery) { raw, found, query ->
        if (query.isNotEmpty()) found else raw
    }

    // 2. Sortierte Liste (Berücksichtigt ViewMode für die Sortierung!)
    val files = combine(
        _baseFiles,
        _sortOption,
        _pendingDeleteFiles,
        _viewMode,
        _isGroupedByDate
    ) { list, sort, pending, viewMode, grouped ->
        val filtered = list.filter { !pending.contains(it) }

        // WICHTIG: Gruppierung (und damit Datums-Sortierung) NUR im GRID-Modus erzwingen
        val effectiveGrouped = grouped && viewMode == ViewMode.GRID
        val effectiveSort = if (effectiveGrouped) SortOption.DATE_NEWEST else sort

        val sortedList = when (effectiveSort) {
            SortOption.NAME_ASC -> filtered.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            SortOption.NAME_DESC -> filtered.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })).reversed()
            SortOption.DATE_NEWEST -> filtered.sortedByDescending { it.lastModified }
            SortOption.SIZE_LARGEST -> filtered.sortedByDescending { it.size }
        }

        // Ordner immer zuerst (außer bei Datum/Größe Sortierung, da ist Mischung oft gewünscht)
        if (effectiveSort == SortOption.SIZE_LARGEST || effectiveSort == SortOption.DATE_NEWEST)
            sortedList.sortedBy { !it.isDirectory }
        else
            sortedList
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 3. UI Items (Fügt Header nur im Grid-Modus hinzu)
    val browserItems = combine(files, _isGroupedByDate, _viewMode) { fileList, grouped, mode ->
        val effectiveGrouped = grouped && mode == ViewMode.GRID

        if (!effectiveGrouped) {
            // Listen-Modus oder Gruppierung aus -> Flache Liste
            fileList.map { BrowserItem.Content(it) }
        } else {
            // Grid-Modus mit Gruppierung -> Header einfügen
            val result = mutableListOf<BrowserItem>()
            val groupedMap = fileList.groupBy { getGroupTitle(it.lastModified) }

            groupedMap.forEach { (title, items) ->
                result.add(BrowserItem.Header(title, items.firstOrNull()?.lastModified ?: 0L, items))
                result.addAll(items.map { BrowserItem.Content(it) })
            }
            result
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Intent.ACTION_MEDIA_MOUNTED || action == Intent.ACTION_MEDIA_REMOVED || action == Intent.ACTION_MEDIA_EJECT) {
                scanExternalStorages()
            }
        }
    }

    init {
        scanExternalStorages()
        registerUsbReceiver()
        val saved = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
        _favoritePaths.value = saved
        refreshPcTransferList()
        refreshSystemFavoritesSet()
        _includeFavoritesInTransfer.value = prefs.getBoolean("include_fav_transfer", false)
        _isGroupedByDate.value = prefs.getBoolean("group_by_date", false)
    }

    private fun getGroupTitle(date: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - date
        val dayMillis = 24 * 60 * 60 * 1000L

        val sdfDate = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val d1 = sdfDate.format(Date(date))
        val dNow = sdfDate.format(Date(now))
        val dYesterday = sdfDate.format(Date(now - dayMillis))

        return when {
            d1 == dNow -> "Heute"
            d1 == dYesterday -> "Gestern"
            diff < 7 * dayMillis -> SimpleDateFormat("EEEE", Locale.GERMANY).format(Date(date))
            else -> SimpleDateFormat("EEE, d. MMM", Locale.GERMANY).format(Date(date))
        }
    }

    private fun isSameDay(t1: Long, t2: Long): Boolean {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        return sdf.format(Date(t1)) == sdf.format(Date(t2))
    }

    fun toggleGroupByDate(enable: Boolean) {
        _isGroupedByDate.value = enable
        prefs.edit().putBoolean("group_by_date", enable).apply()
        // Wir setzen hier nicht mehr automatisch die Sortierung um,
        // da das jetzt dynamisch im 'files' Flow passiert.
    }

    fun toggleGroupSelection(items: List<FileItem>) {
        val currentSelection = _selectedItems.value
        val allSelected = items.all { currentSelection.contains(it) }

        val newSelection = currentSelection.toMutableSet()
        if (allSelected) {
            newSelection.removeAll(items)
        } else {
            newSelection.addAll(items)
        }
        _selectedItems.value = newSelection
    }

    // --- RESTLICHE FUNKTIONEN ---

    fun saveScrollPosition(path: String, index: Int, offset: Int) { _scrollStates[path] = index to offset }
    fun getScrollPosition(path: String): Pair<Int, Int> = _scrollStates[path] ?: (0 to 0)

    private fun getCategoryRoots(type: CategoryType): List<File> {
        val paths = when (type) {
            CategoryType.IMAGES -> listOf("$rootPath/DCIM", "$rootPath/Pictures")
            CategoryType.VIDEO -> listOf("$rootPath/Movies", "$rootPath/DCIM", "$rootPath/Pictures")
            CategoryType.AUDIO -> listOf("$rootPath/Music", "$rootPath/Download", "$rootPath/Podcasts")
            CategoryType.DOCS -> listOf("$rootPath/Documents", "$rootPath/Download")
            CategoryType.DOWNLOADS -> listOf("$rootPath/Download")
            CategoryType.APPS -> listOf("$rootPath/Download", "$rootPath/Android/media")
        }
        return paths.map { File(it) }.filter { it.exists() }
    }

    private fun getCategoryTitle(type: CategoryType): String {
        return when (type) {
            CategoryType.IMAGES -> "Bilder-Ordner"
            CategoryType.VIDEO -> "Video-Ordner"
            CategoryType.AUDIO -> "Audio-Ordner"
            CategoryType.DOCS -> "Dokumente-Ordner"
            CategoryType.DOWNLOADS -> "Downloads"
            CategoryType.APPS -> "App-Dateien"
        }
    }

    fun openCategory(type: CategoryType) {
        if (!hasAllFilesPermission()) { requestAllFilesPermission(); return }
        currentCategoryMode = type
        isFavoritesMode = false
        val virtualPath = "$VIRTUAL_PATH_PREFIX${type.name}"
        _currentPath.value = virtualPath
        _currentPathName.value = getCategoryTitle(type)
        _canGoBack.value = true
        _searchQuery.value = ""
        _foundFiles.value = emptyList()
        _isLoading.value = false
        clearSelection()
        _screenState.value = ScreenState.BROWSER
        viewModelScope.launch(Dispatchers.IO) {
            val roots = getCategoryRoots(type)
            val virtualItems = roots.map { createFileItemFromFile(it) }
            withContext(Dispatchers.Main) { _rawFiles.value = virtualItems }
        }
    }

    private fun createFileItemFromFile(file: File): FileItem {
        return FileItem(Uri.fromFile(file), file.name, true, 0, file.lastModified(), null)
    }

    private fun loadPath(path: String) {
        if (path.startsWith(VIRTUAL_PATH_PREFIX)) {
            val typeName = path.removePrefix(VIRTUAL_PATH_PREFIX)
            try { val type = CategoryType.valueOf(typeName); openCategory(type) } catch (e: Exception) { openInternalStorage() }
            return
        }
        isFavoritesMode = false
        _currentPath.value = path
        _canGoBack.value = true
        _searchQuery.value = ""
        _foundFiles.value = emptyList()
        _isLoading.value = false
        clearSelection()
        _pendingDeleteFiles.value = emptySet()
        val file = File(path)
        val externalName = _externalStorages.value.find { it.path == path }?.name
        _currentPathName.value = externalName ?: if (path == rootPath) "Interner Speicher" else file.name
        viewModelScope.launch {
            val fileList = withContext(Dispatchers.IO) {
                val directory = File(path)
                val rawFiles = directory.listFiles()
                rawFiles?.map { fileItem ->
                    FileItem(Uri.fromFile(fileItem), fileItem.name, fileItem.isDirectory, if (!fileItem.isDirectory) fileItem.length() else 0, fileItem.lastModified(), getMimeType(fileItem))
                } ?: emptyList()
            }
            _rawFiles.value = fileList
        }
    }

    fun navigateBack() {
        if (_screenState.value == ScreenState.MEDIA_VIEWER) { _screenState.value = ScreenState.BROWSER; return }
        if (_selectedItems.value.isNotEmpty()) { clearSelection(); return }
        if (_currentPath.value.startsWith(VIRTUAL_PATH_PREFIX) || isFavoritesMode) { currentCategoryMode = null; isFavoritesMode = false; _screenState.value = ScreenState.DASHBOARD; return }
        val currentPath = _currentPath.value
        if (currentCategoryMode != null) { val roots = getCategoryRoots(currentCategoryMode!!); if (roots.any { it.absolutePath == currentPath }) { openCategory(currentCategoryMode!!); return } }
        val isRoot = (currentPath == rootPath) || _externalStorages.value.any { it.path == currentPath }
        if (isRoot) { currentCategoryMode = null; _screenState.value = ScreenState.DASHBOARD; _rawFiles.value = emptyList() }
        else { val parentFile = File(currentPath).parentFile; if (parentFile != null && parentFile.exists()) loadPath(parentFile.absolutePath) else _screenState.value = ScreenState.DASHBOARD }
    }

    private fun refreshSystemFavoritesSet() {
        viewModelScope.launch(Dispatchers.IO) {
            val paths = mutableSetOf<String>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val projection = arrayOf(MediaStore.MediaColumns.DATA)
                val selection = "${MediaStore.MediaColumns.IS_FAVORITE} = 1"
                try {
                    context.contentResolver.query(MediaStore.Files.getContentUri("external"), projection, selection, null, null)?.use { cursor ->
                        val dataCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                        while (cursor.moveToNext()) cursor.getString(dataCol)?.let { paths.add(it) }
                    }
                } catch (e: Exception) { e.printStackTrace() }
            }
            _systemFavoritePaths.value = paths
        }
    }

    private suspend fun getSystemFavorites(): List<FileItem> = withContext(Dispatchers.IO) {
        val systemFavs = mutableListOf<FileItem>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns.MIME_TYPE)
            val selection = "${MediaStore.MediaColumns.IS_FAVORITE} = 1"
            try {
                context.contentResolver.query(MediaStore.Files.getContentUri("external"), projection, selection, null, "${MediaStore.MediaColumns.DATE_MODIFIED} DESC")?.use { cursor ->
                    val pathCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                    while (cursor.moveToNext()) {
                        val path = cursor.getString(pathCol)
                        if (path != null) {
                            val file = File(path)
                            if (file.exists()) systemFavs.add(FileItem(Uri.fromFile(file), cursor.getString(nameCol) ?: file.name, false, cursor.getLong(sizeCol), cursor.getLong(dateCol) * 1000, cursor.getString(mimeCol)))
                        }
                    }
                }
            } catch (e: Exception) { Log.e(TAG, "Error fetching system favorites: ${e.message}") }
        }
        return@withContext systemFavs
    }

    private fun updateSystemFavorite(path: String, isFavorite: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_FAVORITE, if (isFavorite) 1 else 0) }
                    val rows = context.contentResolver.update(MediaStore.Files.getContentUri("external"), values, "${MediaStore.MediaColumns.DATA} = ?", arrayOf(path))
                    if (rows > 0) {
                        refreshSystemFavoritesSet()
                        if (isFavoritesMode) openFavorites()
                    }
                } catch (e: Exception) { Log.e(TAG, "Failed to update system favorite", e) }
            }
        }
    }

    fun openFavorites() {
        if (!hasAllFilesPermission()) { requestAllFilesPermission(); return }
        currentCategoryMode = null
        isFavoritesMode = true
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            val localFavs = _favoritePaths.value.mapNotNull { path -> val file = File(path); if (file.exists()) FileItem(Uri.fromFile(file), file.name, file.isDirectory, if (!file.isDirectory) file.length() else 0, file.lastModified(), getMimeType(file)) else null }
            val systemFavs = getSystemFavorites()
            val combined = (localFavs + systemFavs).distinctBy { it.uri.path }.sortedByDescending { it.lastModified }
            withContext(Dispatchers.Main) {
                _rawFiles.value = combined
                _currentPath.value = ""
                _currentPathName.value = "Favoriten (Alle)"
                if (_screenState.value != ScreenState.MEDIA_VIEWER) _screenState.value = ScreenState.BROWSER
                _canGoBack.value = true
                _isLoading.value = false
            }
        }
        refreshSystemFavoritesSet()
    }

    fun toggleFavorite(item: FileItem) {
        val path = item.uri.path ?: return
        val isLocalFav = _favoritePaths.value.contains(path)
        val isSystemFav = _systemFavoritePaths.value.contains(path)
        if (isLocalFav || isSystemFav) {
            if (isLocalFav) {
                val current = _favoritePaths.value.toMutableSet()
                current.remove(path)
                _favoritePaths.value = current
                prefs.edit().putStringSet("favorites", current).apply()
            }
            if (isSystemFav) updateSystemFavorite(path, false)
            if (isFavoritesMode && !isSystemFav) openFavorites()
        } else {
            val current = _favoritePaths.value.toMutableSet()
            current.add(path)
            _favoritePaths.value = current
            prefs.edit().putStringSet("favorites", current).apply()
        }
    }

    fun isFavorite(item: FileItem): Boolean {
        val path = item.uri.path
        return _favoritePaths.value.contains(path) || _systemFavoritePaths.value.contains(path)
    }

    private fun refreshPcTransferList() { viewModelScope.launch(Dispatchers.IO) { val dir = File(transferFolderPath); _pcTransferFileNames.value = if (dir.exists()) dir.list()?.toSet() ?: emptySet() else emptySet() } }
    fun isInPcTransfer(item: FileItem): Boolean = _pcTransferFileNames.value.contains(item.name)
    fun toggleIncludeFavoritesInTransfer(enabled: Boolean) { if (!hasAllFilesPermission()) { requestAllFilesPermission(); return }; _includeFavoritesInTransfer.value = enabled; prefs.edit().putBoolean("include_fav_transfer", enabled).apply(); viewModelScope.launch(Dispatchers.IO) { _isLoading.value = true; val target = File(transferFolderPath); if (!target.exists()) target.mkdirs(); val favs = _favoritePaths.value + _systemFavoritePaths.value; if (enabled) { favs.forEach { p -> try { val s = File(p); if (s.exists() && !s.isDirectory) { val t = File(target, s.name); if (!t.exists()) s.copyTo(t, true) } } catch (e: Exception) {} } } else { favs.forEach { p -> val t = File(target, File(p).name); if (t.exists()) t.delete() } }; withContext(Dispatchers.Main) { refreshPcTransferList(); if (_currentPath.value == transferFolderPath) loadPath(transferFolderPath); _isLoading.value = false } } }
    fun togglePcTransfer(files: List<FileItem>) { if (!hasAllFilesPermission()) { requestAllFilesPermission(); return }; viewModelScope.launch(Dispatchers.IO) { _isLoading.value = true; val t = File(transferFolderPath); if (!t.exists()) t.mkdirs(); files.forEach { f -> if (!f.isDirectory) { val tf = File(t, f.name); if (tf.exists()) tf.delete() else { try { File(f.uri.path ?: "").copyTo(tf) } catch (e: Exception) {} } } }; withContext(Dispatchers.Main) { _isLoading.value = false; refreshPcTransferList(); if (_currentPath.value == transferFolderPath) loadPath(transferFolderPath) } } }
    fun togglePcTransfer(item: FileItem) = togglePcTransfer(listOf(item))
    fun clearPcTransferFolder() { if (!hasAllFilesPermission()) return; viewModelScope.launch(Dispatchers.IO) { _isLoading.value = true; File(transferFolderPath).deleteRecursively(); File(transferFolderPath).mkdirs(); withContext(Dispatchers.Main) { _isLoading.value = false; refreshPcTransferList(); if (_currentPath.value == transferFolderPath) loadPath(transferFolderPath); Toast.makeText(context, "Transfer geleert", Toast.LENGTH_SHORT).show() } } }
    fun openPcTransferFolder() { if (!hasAllFilesPermission()) { requestAllFilesPermission(); return }; currentCategoryMode = null; File(transferFolderPath).mkdirs(); loadPath(transferFolderPath); isFavoritesMode = false; _currentPathName.value = "PC Transfer"; _screenState.value = ScreenState.BROWSER }
    fun markForDelete(item: FileItem) { val c = _pendingDeleteFiles.value.toMutableSet(); c.add(item); _pendingDeleteFiles.value = c }
    fun undoDelete(item: FileItem) { val c = _pendingDeleteFiles.value.toMutableSet(); c.remove(item); _pendingDeleteFiles.value = c }
    fun finalizeDelete(item: FileItem) { val c = _pendingDeleteFiles.value.toMutableSet(); c.remove(item); _pendingDeleteFiles.value = c; try { val f = File(item.uri.path ?: ""); if(f.isDirectory) f.deleteRecursively() else f.delete(); loadPath(_currentPath.value) } catch (e: Exception) { Log.e(TAG, "Delete error", e) } }
    fun isInternalFile(item: FileItem) = item.uri.path?.startsWith(rootPath) == true
    fun openItem(item: FileItem) { if (_selectedItems.value.isNotEmpty()) { toggleSelection(item); return }; if (item.isDirectory) loadPath(item.uri.path!!) else { val m = item.mimeType ?: ""; if (m.startsWith("image") || m.startsWith("video")) { val idx = files.value.indexOf(item); if (idx != -1) { _initialMediaIndex.value = idx; _screenState.value = ScreenState.MEDIA_VIEWER } } else { try { val i = Intent(Intent.ACTION_VIEW); i.setDataAndType(FileProvider.getUriForFile(context, "${context.packageName}.provider", File(item.uri.path!!)), m); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK); context.startActivity(i) } catch (e: Exception) { e.printStackTrace() } } } }
    fun deleteFile(item: FileItem) { val f = File(item.uri.path ?: ""); try { if (if(item.isDirectory) f.deleteRecursively() else f.delete()) { Toast.makeText(context, "Gelöscht", Toast.LENGTH_SHORT).show(); loadPath(_currentPath.value); clearSelection() } } catch (e: Exception) { Toast.makeText(context, "Fehler", Toast.LENGTH_SHORT).show() } }
    suspend fun getDetailedInfo(item: FileItem): DetailedFileInfo = withContext(Dispatchers.IO) { val f = File(item.uri.path ?: ""); var res: String? = null; if (item.mimeType?.startsWith("image") == true) { try { val e = ExifInterface(f.absolutePath); val w = e.getAttribute(ExifInterface.TAG_IMAGE_WIDTH); val h = e.getAttribute(ExifInterface.TAG_IMAGE_LENGTH); if (w != null) res = "$w x $h" } catch (e: Exception) {} }; DetailedFileInfo(f.absolutePath, formatDetailedDate(item.lastModified), formatSize(item.size), 0, 0, res, null, null, null, null, null, null) }
    fun updateSearchQuery(q: String) { _searchQuery.value = q; searchJob?.cancel(); if (q.isEmpty()) { _foundFiles.value = emptyList(); _isLoading.value = false; _scannedCount.value = 0; return }; searchJob = viewModelScope.launch(Dispatchers.IO) { delay(300); _isLoading.value = true; val r = mutableListOf<FileItem>(); File(_currentPath.value).walk().forEach { if(it.name.contains(q, true)) r.add(createFileItemFromFile(it)) }; _foundFiles.value = r; _isLoading.value = false } }
    private fun getMimeType(file: File) = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
    fun formatDate(t: Long) = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(t))
    fun formatDetailedDate(t: Long) = SimpleDateFormat("EEE, d. MMM yyyy • HH:mm", Locale.GERMANY).format(Date(t))
    fun formatSize(s: Long): String { val kb = s/1024.0; val mb = kb/1024.0; return if(mb>=1) "%.2f MB".format(mb) else "%.2f KB".format(kb) }
    fun toggleSelection(item: FileItem) { val s = _selectedItems.value.toMutableSet(); if(s.contains(item)) s.remove(item) else s.add(item); _selectedItems.value = s }
    fun selectAll() { viewModelScope.launch { _selectedItems.value = files.value.toSet() } }
    fun clearSelection() { _selectedItems.value = emptySet() }
    fun setSortOption(o: SortOption) { _sortOption.value = o }
    fun setViewMode(v: ViewMode) { _viewMode.value = v }
    fun createFolder(name: String) { File(_currentPath.value, name).mkdirs(); loadPath(_currentPath.value) }
    fun renameFile(item: FileItem, newName: String) { File(item.uri.path!!).renameTo(File(File(item.uri.path!!).parent, newName)); loadPath(_currentPath.value) }
    fun moveFile(item: FileItem) {}
    fun copyFile(item: FileItem) {}
    fun compressFile(item: FileItem) {}
    fun openInternalStorage() { openPath(rootPath) }
    fun openExternalStorage(path: String) { openPath(path) }
    fun openPath(path: String) { loadPath(path); _screenState.value = ScreenState.BROWSER }
    fun triggerManualRefresh() { scanExternalStorages() }
    fun hasAllFilesPermission() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true
    fun requestAllFilesPermission() { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun scanExternalStorages() { viewModelScope.launch(Dispatchers.IO) { val list = mutableListOf<StorageInfo>(); (context.getSystemService(Context.STORAGE_SERVICE) as StorageManager).storageVolumes.forEach { vol -> if (!vol.isPrimary && (vol.state == Environment.MEDIA_MOUNTED || vol.state == Environment.MEDIA_MOUNTED_READ_ONLY)) { val path = if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) vol.directory else null; val file = path ?: vol.uuid?.let { File("/storage/$it") }; if (file?.exists() == true) list.add(StorageInfo(vol.getDescription(context) ?: "USB", file.absolutePath, formatSize(file.freeSpace) + " frei", false)) } }; _externalStorages.value = list } }
    private fun registerUsbReceiver() { context.registerReceiver(usbReceiver, IntentFilter().apply { addAction(Intent.ACTION_MEDIA_MOUNTED); addAction(Intent.ACTION_MEDIA_REMOVED); addDataScheme("file") }) }
    override fun onCleared() { super.onCleared(); try { context.unregisterReceiver(usbReceiver) } catch (e: Exception) {} }
}