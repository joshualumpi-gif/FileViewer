package com.example.fileviewer.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.fileviewer.data.DetailedFileInfo
import com.example.fileviewer.data.FileItem
import com.example.fileviewer.ui.components.FileInfoContent
import com.example.fileviewer.ui.components.FileItemActions
import com.example.fileviewer.ui.components.VideoPlayer
import com.example.fileviewer.ui.components.ZoomableImage
import com.example.fileviewer.ui.theme.AccentOrange
import com.example.fileviewer.ui.theme.BackgroundDark
import com.example.fileviewer.ui.theme.DropdownBackground
import com.example.fileviewer.ui.theme.TextPrimary
import com.example.fileviewer.viewmodel.FileViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaViewerScreen(
    files: List<FileItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    actions: FileItemActions,
    viewModel: FileViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val configuration = LocalConfiguration.current
    val screenHeight = with(LocalDensity.current) { configuration.screenHeightDp.dp.toPx() }

    val allFavoritePaths by viewModel.allFavorites.collectAsState()
    val pcTransferFiles by viewModel.pcTransferFileNames.collectAsState()

    // --- OVERLAY LOGIK ---
    var showOverlay by remember { mutableStateOf(true) }
    var interactionTrigger by remember { mutableLongStateOf(0L) }

    fun resetOverlayTimer() {
        interactionTrigger = System.currentTimeMillis()
        showOverlay = true
    }

    LaunchedEffect(showOverlay, interactionTrigger) {
        if (showOverlay) {
            delay(4000)
            showOverlay = false
        }
    }

    val barAlpha by animateFloatAsState(
        targetValue = if (showOverlay) 1f else 0f,
        animationSpec = tween(150),
        label = "BarAlpha"
    )

    val activity = context.findActivity()
    val window = activity?.window

    DisposableEffect(Unit) {
        if (window != null) {
            // 1. Edge-to-Edge aktivieren (Vollbild)
            WindowCompat.setDecorFitsSystemWindows(window, false)

            // 2. Navigation Bar und Status Bar auf Transparent zwingen
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }

            // 3. System Bars initial verstecken
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            if (window != null) {
                // KORREKTUR: Wir müssen hier FALSE übergeben!
                // Wenn wir 'true' übergeben, schrumpft das Systemfenster auf den Bereich ZWISCHEN den Bars.
                // Da deine App aber Edge-to-Edge (Scaffold) nutzt, würde das zu doppeltem Padding führen.
                WindowCompat.setDecorFitsSystemWindows(window, false) // <-- HIER GEÄNDERT (war true)

                // Bars wieder anzeigen
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val mediaFiles = remember(files) { files.filter { it.mimeType?.startsWith("image") == true || it.mimeType?.startsWith("video") == true } }

    if (mediaFiles.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val startPage = mediaFiles.indexOfFirst { it == files.getOrNull(initialIndex) }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = startPage, pageCount = { mediaFiles.size })
    val currentFile = mediaFiles.getOrNull(pagerState.currentPage)

    var lastListSize by remember { mutableIntStateOf(mediaFiles.size) }
    LaunchedEffect(mediaFiles.size) {
        if (mediaFiles.size < lastListSize) {
            if (mediaFiles.isEmpty()) {
                onBack()
            } else {
                val currentIndex = pagerState.currentPage
                if (currentIndex > 0) {
                    pagerState.scrollToPage(currentIndex - 1)
                }
            }
        }
        lastListSize = mediaFiles.size
    }

    var showMenu by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var detailedInfo by remember { mutableStateOf<DetailedFileInfo?>(null) }

    val offsetY = remember { Animatable(0f) }
    val sheetScrollState = rememberScrollState()
    val sheetHeightPx = screenHeight * 0.7f
    val openTarget = -sheetHeightPx

    LaunchedEffect(currentFile) { if (offsetY.value == 0f) detailedInfo = null }
    fun loadDetails() { if (currentFile != null && detailedInfo == null) scope.launch { detailedInfo = viewModel.getDetailedInfo(currentFile) } }
    fun snapToState(open: Boolean) {
        scope.launch {
            if (open) {
                loadDetails()
                offsetY.animateTo(openTarget, tween(300))
                showOverlay = true
                resetOverlayTimer()
            } else {
                offsetY.animateTo(0f, tween(300))
            }
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { if (available.y > 0 && sheetScrollState.value == 0) { val newOffset = (offsetY.value + available.y).coerceAtMost(0f); scope.launch { offsetY.snapTo(newOffset) }; return available }; return Offset.Zero }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity { if (offsetY.value > openTarget / 2) snapToState(false) else snapToState(true); return super.onPostFling(consumed, available) }
        }
    }

    fun getFormattedDate(timestamp: Long) = SimpleDateFormat("d. MMM.", Locale.GERMANY).format(Date(timestamp))
    fun getFormattedTime(timestamp: Long) = SimpleDateFormat("HH:mm", Locale.GERMANY).format(Date(timestamp))

    Scaffold(
        containerColor = Color.Black,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) { data -> Snackbar(snackbarData = data, containerColor = Color(0xFF333333), contentColor = Color.White, actionColor = AccentOrange) } }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {

            // 1. INHALT
            if (mediaFiles.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = offsetY.value; val progress = (abs(offsetY.value)/abs(openTarget)).coerceIn(0f, 1f); val scale = 1f - (progress * 0.15f); scaleX = scale; scaleY = scale }
                        .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = { if (offsetY.value < -100f) snapToState(true) else snapToState(false) }, onVerticalDrag = { change, dragAmount -> change.consume(); if(offsetY.value == 0f || dragAmount < 0) { val newOffset = (offsetY.value + dragAmount).coerceAtMost(0f); scope.launch { offsetY.snapTo(newOffset) }; if (dragAmount < 0) loadDetails() } }) }
                ) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        val item = mediaFiles.getOrNull(page)
                        if (item != null) {
                            if (item.mimeType?.startsWith("video") == true) {
                                VideoPlayer(uri = item.uri, onTap = { showOverlay = !showOverlay })
                            } else {
                                ZoomableImage(
                                    uri = item.uri, contentDescription = item.name, onTap = { showOverlay = !showOverlay }
                                )
                            }
                        }
                    }
                }
            }

            // 2. OVERLAYS (Bars)
            if (barAlpha > 0f) {
                // TOP BAR
                Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().graphicsLayer { alpha = barAlpha }.background(Brush.verticalGradient(colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent), startY = 0f, endY = 300f))) {

                    val statusBarTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = statusBarTopInset + 4.dp,
                                start = 12.dp,
                                end = 12.dp,
                                bottom = 8.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Zurück", tint = Color.White) }
                        if (currentFile != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(getFormattedDate(currentFile.lastModified), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Text(getFormattedTime(currentFile.lastModified), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            }
                        }
                        Box {
                            IconButton(onClick = { resetOverlayTimer(); showMenu = true }) { Icon(Icons.Default.MoreVert, "Mehr", tint = Color.White) }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, modifier = Modifier.background(DropdownBackground)) {
                                DropdownMenuItem(text = { Text("Details", color = TextPrimary) }, onClick = { showMenu = false; snapToState(true) })
                            }
                        }
                    }
                }

                // BOTTOM BAR
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = barAlpha }
                        .background(Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)), startY = 0f, endY = 400f))
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(vertical = 24.dp)
                ) {
                    if (currentFile != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(onClick = { resetOverlayTimer(); shareFile(context, currentFile) }) { Icon(Icons.Outlined.Share, null, tint = Color.White) }
                                Text("Teilen", color = Color.White, fontSize = 10.sp)
                            }

                            val inTransfer = pcTransferFiles.contains(currentFile.name)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(onClick = { resetOverlayTimer(); viewModel.togglePcTransfer(currentFile) }) {
                                    Icon(Icons.Outlined.Computer, null, tint = if (inTransfer) Color(0xFF2196F3) else Color.White)
                                }
                                Text("PC", color = if (inTransfer) Color(0xFF2196F3) else Color.White, fontSize = 10.sp)
                            }

                            val isFav = allFavoritePaths.contains(currentFile.uri.path)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(onClick = { resetOverlayTimer(); viewModel.toggleFavorite(currentFile) }) {
                                    Icon(if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, null, tint = if (isFav) Color(0xFFE91E63) else Color.White)
                                }
                                Text("Favorit", color = if (isFav) Color(0xFFE91E63) else Color.White, fontSize = 10.sp)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(onClick = { resetOverlayTimer(); showDeleteDialog = true }) { Icon(Icons.Outlined.Delete, null, tint = Color.White) }
                                Text("Löschen", color = Color.White, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            // 3. DETAILS SHEET
            if (currentFile != null) {
                val sheetTranslationY = screenHeight + offsetY.value
                Box(modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { sheetHeightPx.toDp() }).graphicsLayer { translationY = sheetTranslationY }.background(Color.Black, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).nestedScroll(nestedScrollConnection)) {
                    if (detailedInfo != null) FileInfoContent(item = currentFile, details = detailedInfo!!, onDismiss = { snapToState(false) }, scrollState = sheetScrollState)
                    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AccentOrange) }
                }
            }
        }
    }

    if (showDeleteDialog && currentFile != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Löschen", color = TextPrimary) },
            text = { Text("In den Papierkorb verschieben?", color = Color.Gray) },
            containerColor = Color(0xFF1E1E1E),
            confirmButton = {
                Button(onClick = {
                    showDeleteDialog = false
                    viewModel.markForDelete(currentFile)
                    scope.launch {
                        val result = snackbarHostState.showSnackbar("Datei gelöscht", "Rückgängig")
                        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(currentFile)
                        else viewModel.finalizeDelete(currentFile)
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)) { Text("Löschen", color = Color.Black) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Abbrechen", color = AccentOrange) } }
        )
    }
}

private fun shareFile(context: Context, fileItem: FileItem) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", File(fileItem.uri.path!!))
        val intent = Intent(Intent.ACTION_SEND).apply { type = fileItem.mimeType ?: "*/*"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        context.startActivity(Intent.createChooser(intent, "Teilen mit"))
    } catch (e: Exception) { e.printStackTrace() }
}