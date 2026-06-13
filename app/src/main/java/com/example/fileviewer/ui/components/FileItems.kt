package com.example.fileviewer.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fileviewer.data.FileItem
import com.example.fileviewer.ui.theme.AccentOrange
import com.example.fileviewer.ui.theme.SurfaceDark
import com.example.fileviewer.ui.theme.SurfaceLighter
import com.example.fileviewer.ui.theme.TextPrimary
import com.example.fileviewer.ui.theme.TextSecondary
import java.io.File

// --- Wrapper Klasse für Callbacks ---
data class FileItemActions(
    val onClick: (FileItem) -> Unit,
    val onLongClick: (FileItem) -> Unit,
    val onSelect: (FileItem) -> Unit,
    val onDelete: (FileItem) -> Unit,
    val onRename: (FileItem) -> Unit,
    val onMove: (FileItem) -> Unit,
    val onCopy: (FileItem) -> Unit,
    val onCompress: (FileItem) -> Unit,
    val onInfo: (FileItem) -> Unit,
    val isInternal: (FileItem) -> Boolean,
    val onPrepareTransfer: (List<FileItem>) -> Unit,
    val onToggleFavorite: (FileItem) -> Unit,
    val isFavorite: (FileItem) -> Boolean,
    val isInTransfer: (FileItem) -> Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemRow(
    item: FileItem,
    isSelected: Boolean,
    isSearching: Boolean,
    isInternal: Boolean,
    isSelectionMode: Boolean,
    actions: FileItemActions,
    formatDate: (Long) -> String,
    formatSize: (Long) -> String
) {
    var showMenu by remember { mutableStateOf(false) }

    val emoji = when {
        item.isDirectory -> "📁"; item.mimeType?.startsWith("image") == true -> "🖼️"; item.mimeType?.startsWith(
            "video"
        ) == true -> "🎬"; item.mimeType?.startsWith("audio") == true -> "🎵"; item.name.endsWith(
            ".pdf",
            true
        ) -> "📄"; item.name.endsWith(".apk", true) -> "🤖"; else -> "💾"
    }

    val subtitle = if (isSearching) {
        val p =
            File(item.uri.path ?: "").parent ?: ""; if (p.length > 25) "...${p.takeLast(25)}" else p
    } else formatDate(item.lastModified)

    val isFav = actions.isFavorite(item)
    val inTransfer = actions.isInTransfer(item)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .combinedClickable(
                onClick = { actions.onClick(item) },
                onLongClick = { actions.onLongClick(item) })
            .then(
                if (isSelected) Modifier.border(
                    2.dp,
                    AccentOrange,
                    RoundedCornerShape(20.dp)
                ) else Modifier
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF3E2C10) else SurfaceDark),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(SurfaceLighter, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) Icon(
                    Icons.Outlined.CheckCircle,
                    null,
                    tint = AccentOrange
                ) else Text(emoji, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Name Zeile
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) AccentOrange else TextPrimary,
                        maxLines = 1,
                        modifier = Modifier.weight(
                            1f,
                            fill = false
                        ) // Damit Text nicht Icons verdrängt
                    )

                    // --- NEU: STATUS ICONS NEBEN DEM NAMEN ---
                    if (isFav) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Outlined.Favorite,
                            null,
                            tint = Color(0xFFE91E63),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (inTransfer) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Outlined.Computer,
                            null,
                            tint = Color(0xFF2196F3),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isSelectionMode) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            null,
                            tint = Color.Gray
                        )
                    }
                    FileItemMenu(showMenu, { showMenu = false }, item, isInternal, actions)
                }
            } else {
                RadioButton(
                    selected = isSelected,
                    onClick = { actions.onSelect(item) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentOrange,
                        unselectedColor = Color.Gray
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemGrid(
    item: FileItem, isSelected: Boolean, isInternal: Boolean, isSelectionMode: Boolean,
    actions: FileItemActions
) {
    var showMenu by remember { mutableStateOf(false) }
    val emoji = when {
        item.isDirectory -> "📁"; item.mimeType?.startsWith("image") == true -> "🖼️"; item.mimeType?.startsWith(
            "video"
        ) == true -> "🎬"; item.mimeType?.startsWith("audio") == true -> "🎵"; item.name.endsWith(
            ".pdf",
            true
        ) -> "📄"; item.name.endsWith(".apk", true) -> "🤖"; else -> "💾"
    }
    val isMedia =
        item.mimeType?.startsWith("image") == true || item.mimeType?.startsWith("video") == true

    val isFav = actions.isFavorite(item)
    val inTransfer = actions.isInTransfer(item)

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                modifier = Modifier
                    .aspectRatio(1f)
                    .combinedClickable(
                        onClick = { actions.onClick(item) },
                        onLongClick = { actions.onLongClick(item) })
                    .then(
                        if (isSelected) Modifier.border(
                            3.dp,
                            AccentOrange,
                            RoundedCornerShape(16.dp)
                        ) else Modifier
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isMedia && !item.isDirectory) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(item.uri)
                                .crossfade(true).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (item.mimeType?.startsWith("video") == true) Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PlayCircle,
                                null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    } else {
                        Text(text = emoji, style = MaterialTheme.typography.displaySmall)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        if (isFav) {
                            Icon(
                                Icons.Outlined.Favorite,
                                null,
                                tint = Color(0xFFE91E63),
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(Color.Black.copy(alpha=0.3f), CircleShape)
                                    .padding(2.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        if (inTransfer) {
                            Icon(
                                Icons.Outlined.Computer,
                                null,
                                tint = Color(0xFF2196F3),
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(Color.Black.copy(alpha=0.3f), CircleShape)
                                    .padding(2.dp)
                            )
                        }
                    }
                    if (isSelected) Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AccentOrange.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            null,
                            tint = AccentOrange,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(24.dp)
                        )
                    }

                }
            }
            if (!isSelectionMode) {
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            null,
                            tint = Color.White,
                            modifier = Modifier
                                .background(
                                    Color.Black.copy(alpha = 0.3f),
                                    CircleShape
                                )
                                .padding(2.dp)
                        )
                    }
                    FileItemMenu(showMenu, { showMenu = false }, item, isInternal, actions)
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodySmall,
            color = if (isSelected) AccentOrange else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}