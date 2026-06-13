package com.example.fileviewer.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileFormatters {
    fun formatDate(t: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date(t))

    fun formatDetailedDate(t: Long): String =
        SimpleDateFormat("EEE, d. MMM yyyy • HH:mm", Locale.GERMANY).format(Date(t))

    fun formatSize(size: Long): String {
        if (size <= 0) return "0 B"
        val kb = size / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1 -> String.format("%.2f GB", gb)
            mb >= 1 -> String.format("%.2f MB", mb)
            kb >= 1 -> String.format("%.2f KB", kb)
            else -> "$size B"
        }
    }
}