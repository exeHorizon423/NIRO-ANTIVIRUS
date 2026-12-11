package com.niro.antivirus.core

import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Small, dependency-free formatting helpers shared by all screens. */
object Formatters {
    /** Human readable file size, e.g. `3.4 MB`. Returns "Unknown" for negative values. */
    fun bytes(size: Long): String {
        if (size < 0) return "Unknown"
        if (size < 1024) return "$size B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = size / 1024.0
        var index = 0
        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }
        return String.format(Locale.US, "%.1f %s", value, units[index])
    }

    /** Formats epoch seconds in the user's locale. */
    fun dateTime(epochSeconds: Long): String {
        if (epochSeconds <= 0) return "Unknown"
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        return format.format(Date(epochSeconds * 1000))
    }

    /** Formats epoch seconds as a short date only. */
    fun date(epochSeconds: Long): String {
        if (epochSeconds <= 0) return "Unknown"
        return DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochSeconds * 1000))
    }

    /** Extension of a file name in lower case without the dot, or an empty string. */
    fun extension(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot in 1 until name.lastIndex) name.substring(dot + 1).lowercase(Locale.ROOT) else ""
    }

    /** Two-letter initials for vendor fallbacks, e.g. "Trend Micro" -> "TM", "ESET-NOD32" -> "EN". */
    fun initials(name: String): String {
        val parts = name.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.ROOT)
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.ROOT)
        }
    }
}
