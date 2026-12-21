package ru.radiationx.data.cache

import java.io.File

/** Суммарный размер файлов в директории (рекурсивно); для отсутствующей — 0. */
fun calculateDirSize(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return runCatching { dir.length() }.getOrDefault(0L)
    var total = 0L
    val children = dir.listFiles() ?: return 0L
    for (child in children) {
        total += if (child.isDirectory) {
            calculateDirSize(child)
        } else {
            runCatching { child.length() }.getOrDefault(0L)
        }
    }
    return total
}
