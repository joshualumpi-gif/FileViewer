package com.example.fileviewer.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fileviewer.data.DetailedFileInfo
import com.example.fileviewer.data.FileItem
import com.example.fileviewer.ui.theme.*
import java.io.File

// WICHTIG: Kein ModalBottomSheet mehr, nur noch der Inhalt
// scrollState wird von außen übergeben, damit NestedScroll funktioniert
@Composable
fun FileInfoContent(
    item: FileItem,
    details: DetailedFileInfo,
    onDismiss: () -> Unit,
    scrollState: ScrollState
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState) // Nutzt den State vom Parent
            .padding(horizontal = 20.dp)
            .padding(bottom = 50.dp)
    ) {
        // Drag Handle (Visuell)
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.width(40.dp).height(4.dp).background(Color.DarkGray, CircleShape))
        }

        Spacer(Modifier.height(4.dp))

        // HEADER
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                details.date,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Outlined.Close, null, tint = Color.Gray)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Bildunterschrift hinzufügen...", color = Color.Gray, fontSize = 14.sp)

        Spacer(Modifier.height(24.dp))

        // STANDORT
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Standort", color = TextPrimary, fontWeight = FontWeight.Bold)
            Text("In Google Maps öffnen", color = AccentOrange, fontSize = 14.sp)
        }
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF2A3744))
        ) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                Icon(Icons.Default.LocationOn, null, tint = AccentOrange, modifier = Modifier.size(32.dp))
            }
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text("Beratzhausen", color = Color.White, fontWeight = FontWeight.Bold)
                if(details.coordinates != null) {
                    Text("GPS Koordinaten vorhanden", color = Color.LightGray, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Beratzhausen", color = TextPrimary, fontSize = 14.sp)
        Text("49,089, 11,833", color = Color.Gray, fontSize = 12.sp)

        Spacer(Modifier.height(24.dp))

        // DETAILS
        Text("Details", color = TextPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        if (details.cameraModel != null || details.aperture != null) {
            DetailRow(
                icon = Icons.Default.CameraAlt,
                title = details.cameraModel ?: "Kamera",
                subtitle = listOfNotNull(details.aperture, details.shutterSpeed, details.focalLength, details.iso).joinToString(" • ")
            )
            Spacer(Modifier.height(16.dp))
        }

        DetailRow(
            icon = Icons.Default.Image,
            title = item.name,
            subtitle = "${details.resolution ?: "Unbekannt"} • ${details.size}"
        )

        Spacer(Modifier.height(16.dp))

        DetailRow(
            icon = Icons.Default.Smartphone,
            title = "Auf dem Gerät (${details.size})",
            subtitle = details.path
        )
    }
}

@Composable
fun DetailRow(icon: ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = Color.Gray, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color.Gray, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

// ... CreateFolderDialog, RenameDialog, FileItemMenu bleiben bestehen ...
@Composable
fun CreateFolderDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neuer Ordner", color = TextPrimary) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Name") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, cursorColor = AccentOrange, focusedBorderColor = AccentOrange, unfocusedBorderColor = Color.Gray)) },
        confirmButton = { Button(onClick = { if(text.isNotBlank()) onConfirm(text) }, colors = ButtonDefaults.buttonColors(containerColor = AccentOrange)) { Text("Erstellen", color = Color.Black) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen", color = AccentOrange) } },
        containerColor = SurfaceDark, shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun RenameDialog(initialName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if(File(initialName).extension.isEmpty()) "Ordner umbenennen" else "Datei umbenennen", color = TextPrimary) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Name") }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, cursorColor = AccentOrange, focusedBorderColor = AccentOrange, unfocusedBorderColor = Color.Gray), modifier = Modifier.fillMaxWidth()) },
        confirmButton = { Button(onClick = { if(text.isNotBlank() && text != initialName) onConfirm(text) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E3E3E), contentColor = AccentOrange)) { Text("Ok") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen", color = AccentOrange) } },
        containerColor = Color(0xFF1E1E1E), shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun FileItemMenu(expanded: Boolean, onDismiss: () -> Unit, item: FileItem, isInternal: Boolean, actions: FileItemActions) {
    MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(12.dp))) {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.background(DropdownBackground)) {
            val isFav = actions.isFavorite(item)
            DropdownMenuItem(
                text = { Text(if(isFav) "Aus Favoriten entfernen" else "Zu Favoriten hinzufügen", color = TextPrimary) },
                onClick = { actions.onToggleFavorite(item); onDismiss() }
            )
            DropdownMenuItem(text = { Text("Auswählen", color = TextPrimary) }, onClick = { actions.onSelect(item); onDismiss() })
            DropdownMenuItem(text = { Text("Verschieben nach", color = TextPrimary) }, onClick = { actions.onMove(item); onDismiss() })
            DropdownMenuItem(text = { Text("Kopieren nach", color = TextPrimary) }, onClick = { actions.onCopy(item); onDismiss() })
            DropdownMenuItem(text = { Text("Umbenennen", color = TextPrimary) }, onClick = { actions.onRename(item); onDismiss() })
            DropdownMenuItem(text = { Text("Ordnerinformationen", color = TextPrimary) }, onClick = { actions.onInfo(item); onDismiss() })
        }
    }
}