package com.example.fileviewer.data

import android.net.Uri

// Enums für den Status
enum class ScreenState { DASHBOARD, BROWSER, MEDIA_VIEWER }
enum class CategoryType { IMAGES, VIDEO, AUDIO, DOCS, DOWNLOADS, APPS }
enum class SortOption { NAME_ASC, NAME_DESC, DATE_NEWEST, SIZE_LARGEST }
enum class ViewMode { LIST, GRID }

// Das Haupt-Model für eine Datei
data class FileItem(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val mimeType: String?
)

// Info über Speicher (USB/Intern)
data class StorageInfo(
    val name: String,
    val path: String,
    val freeSpace: String,
    val isInternal: Boolean
)

// Für das Info-Sheet
data class DetailedFileInfo(
    val path: String,
    val date: String,
    val size: String,
    // Ordner Infos
    val folderCount: Int = 0,
    val fileCount: Int = 0,
    // Bild/Video Infos (Optional)
    val resolution: String? = null,     // z.B. "8160 x 6144"
    val cameraModel: String? = null,    // z.B. "Pixel 8 Pro"
    val aperture: String? = null,       // z.B. "f/1.7"
    val shutterSpeed: String? = null,   // z.B. "1/35"
    val iso: String? = null,            // z.B. "ISO 178"
    val focalLength: String? = null,    // z.B. "6.90mm"
    val coordinates: String? = null     // z.B. "54°29'0.9"N..."
)