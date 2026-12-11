package com.hisokadrip.spacegoat.core

import java.util.Locale

/** Rough kind of a file, from its extension. */
enum class Kind(val label: String) {
    Video("Videos"),
    Image("Pictures"),
    Audio("Music & audio"),
    Apk("App installers"),
    Archive("Archives"),
    Document("Documents"),
    Other("Other");

    companion object {
        private val map: Map<String, Kind> = buildMap {
            listOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "flv", "wmv", "ts").forEach { put(it, Video) }
            listOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "dng", "raw", "svg").forEach { put(it, Image) }
            listOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr", "wma").forEach { put(it, Audio) }
            listOf("apk", "xapk", "apks", "apkm").forEach { put(it, Apk) }
            listOf("zip", "rar", "7z", "tar", "gz", "xz", "bz2", "obb", "iso").forEach { put(it, Archive) }
            listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "csv", "odt").forEach { put(it, Document) }
        }

        fun of(name: String): Kind {
            val dot = name.lastIndexOf('.')
            if (dot < 0 || dot == name.length - 1) return Other
            return map[name.substring(dot + 1).lowercase(Locale.ROOT)] ?: Other
        }
    }
}

/** 1536 -> "1.5 KB". */
fun formatBytes(n: Long): String {
    if (n < 1024) return "$n B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = n / 1024.0
    var i = 0
    while (v >= 1024 && i < units.size - 1) {
        v /= 1024
        i++
    }
    return if (v >= 100) String.format(Locale.US, "%.0f %s", v, units[i])
    else String.format(Locale.US, "%.1f %s", v, units[i])
}

/** 1536 -> "1.5 kilobytes", for screen readers. */
fun spokenBytes(n: Long): String = formatBytes(n)
    .replace(" B", " bytes").replace(" KB", " kilobytes").replace(" MB", " megabytes")
    .replace(" GB", " gigabytes").replace(" TB", " terabytes")

fun plural(n: Int, word: String): String = "%,d %s%s".format(Locale.US, n, word, if (n == 1) "" else "s")
