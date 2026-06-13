package com.example.fileviewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fileviewer.data.CategoryType
import com.example.fileviewer.data.StorageInfo
import com.example.fileviewer.ui.theme.*

data class CategoryItemUI(
    val name: String,
    val icon: ImageVector,
    val color: Color,
    val type: CategoryType
)

@Composable
fun DashboardView(
    modifier: Modifier = Modifier,
    externalStorages: List<StorageInfo>,
    onInternalStorageClick: () -> Unit,
    onExternalStorageClick: (String) -> Unit,
    onCategoryClick: (CategoryType) -> Unit,
    onRefresh: () -> Unit,
    onClearTransfer: () -> Unit,
    onFavoritesClick: () -> Unit,
    onPcTransferClick: () -> Unit
) {
    // HAUPTÄNDERUNG: LazyColumn statt Column für Scrollbarkeit
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp) // Padding direkt an der Liste für schöneres Scrollen
    ) {

        // 1. HEADER & BUTTONS
        item {
            Button(
                onClick = onClearTransfer,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CleaningServices, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("PC Transfer beenden (Ordner leeren)")
            }

            Text(
                "Meine Dateien",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 16.dp)
            )

            Text("Schnellzugriff", color = Color.Gray, modifier = Modifier.padding(bottom = 12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpecialTile(
                    title = "Favoriten",
                    icon = Icons.Outlined.FavoriteBorder,
                    color = Color(0xFFE91E63),
                    modifier = Modifier.weight(1f),
                    onClick = onFavoritesClick
                )
                SpecialTile(
                    title = "PC Transfer",
                    icon = Icons.Outlined.Computer,
                    color = Color(0xFF2196F3),
                    modifier = Modifier.weight(1f),
                    onClick = onPcTransferClick
                )
            }

            Spacer(Modifier.height(24.dp))
            Text("Kategorien", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
        }

        // 2. KATEGORIEN (Manuelles Grid, damit es in der LazyColumn funktioniert)
        item {
            val categories = listOf(
                CategoryItemUI("Bilder", Icons.Default.Image, Color(0xFFEF9A9A), CategoryType.IMAGES),
                CategoryItemUI("Videos", Icons.Default.PlayCircle, Color(0xFFCE93D8), CategoryType.VIDEO),
                CategoryItemUI("Audio", Icons.Default.AudioFile, Color(0xFF9FA8DA), CategoryType.AUDIO),
                CategoryItemUI("Docs", Icons.Default.Description, Color(0xFFA5D6A7), CategoryType.DOCS),
                CategoryItemUI("Download", Icons.Default.Download, Color(0xFFFFCC80), CategoryType.DOWNLOADS),
                CategoryItemUI("Apps", Icons.Default.Apps, Color(0xFF80DEEA), CategoryType.APPS)
            )

            // Wir teilen die Liste in 2er-Päckchen auf und bauen Zeilen
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                categories.chunked(2).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { cat ->
                            Box(modifier = Modifier.weight(1f)) {
                                CategoryCard(cat, onClick = { onCategoryClick(cat.type) })
                            }
                        }
                        // Falls ungerade Anzahl, leeren Platzhalter einfügen
                        if (rowItems.size < 2) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. SPEICHER HEADER
        item {
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Alle Speicher",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Aktualisieren",
                        tint = AccentMint
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // Interner Speicher Karte
            StorageCard(
                "Interner Speicher",
                "Auf Gerät zugreifen",
                Icons.Default.Smartphone,
                AccentOrange,
                onInternalStorageClick
            )
        }

        // 4. EXTERNE SPEICHER (Dynamische Liste)
        items(externalStorages) { storage ->
            Spacer(Modifier.height(12.dp))
            StorageCard(
                storage.name,
                storage.freeSpace,
                Icons.Default.Usb,
                Color(0xFFFFCC80)
            ) { onExternalStorageClick(storage.path) }
        }

        // 5. EMPTY STATE / FOOTER
        item {
            if (externalStorages.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Kein externes Laufwerk erkannt? Tippe auf das Refresh-Icon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 24.dp)
                )
            } else {
                Spacer(Modifier.height(24.dp)) // Platz am Ende
            }
        }
    }
}

// --- Hilfs-Composables (unverändert, nur zur Vollständigkeit) ---

@Composable
fun CategoryCard(item: CategoryItemUI, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(80.dp).fillMaxWidth() // fillMaxWidth wichtig für Grid
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(item.icon, contentDescription = null, tint = item.color)
            Spacer(Modifier.width(16.dp))
            Text(item.name, color = TextPrimary, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun StorageCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(color.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.KeyboardArrowRight, null, tint = Color.Gray)
        }
    }
}

@Composable
fun SpecialTile(title: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(100.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}