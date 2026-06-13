package com.example.fileviewer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fileviewer.ui.theme.AccentOrange
import com.example.fileviewer.ui.theme.TextSecondary

@Composable
fun BreadcrumbsBar(
    currentPath: String,
    driveRootPath: String, // z.B. /storage/1234-5678
    driveName: String,     // z.B. "T7"
    onBreadcrumbClick: (String) -> Unit
) {
    val segments = remember(currentPath, driveRootPath, driveName) {
        val list = mutableListOf<Pair<String, String>>()

        // 1. Das erste Element ist immer der Name des Laufwerks (z.B. "T7")
        // Es zeigt auf den Root-Pfad dieses Laufwerks
        list.add(driveName to driveRootPath)

        // 2. Den Rest des Pfades berechnen (alles HINTER dem Root)
        if (currentPath.startsWith(driveRootPath) && currentPath != driveRootPath) {
            val relativePath = currentPath.removePrefix(driveRootPath).removePrefix("/")
            if (relativePath.isNotEmpty()) {
                val parts = relativePath.split("/")
                var builtPath = driveRootPath

                parts.forEach { part ->
                    builtPath = if (builtPath == "/") "/$part" else "$builtPath/$part"
                    list.add(part to builtPath)
                }
            }
        }
        list
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(segments.size) { index ->
            val (name, path) = segments[index]
            val isLast = index == segments.size - 1

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clickable(enabled = !isLast) { onBreadcrumbClick(path) }
                        .background(
                            if (isLast) AccentOrange.copy(alpha = 0.2f) else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = name,
                        color = if (isLast) AccentOrange else TextSecondary,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 14.sp
                    )
                }

                if (!isLast) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}