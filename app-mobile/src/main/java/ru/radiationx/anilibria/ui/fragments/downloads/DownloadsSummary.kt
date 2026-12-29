package ru.radiationx.anilibria.ui.fragments.downloads

import ru.radiationx.anilibria.utils.Utils
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus
import java.util.Locale
import kotlin.math.roundToLong

/** Сводка по активным (в очереди/качающимся) загрузкам для индикатора в шапке. */
data class DownloadsSummary(
    val activeCount: Int,
    val percent: Int,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
)

/**
 * Собирает сводку по активным загрузкам (опционально отфильтрованным, например
 * по релизу). null — активных загрузок нет.
 */
fun buildDownloadsSummary(
    downloads: List<OfflineDownload>,
    metrics: Map<EpisodeId, DownloadMetrics> = emptyMap(),
    predicate: (OfflineDownload) -> Boolean = { true },
): DownloadsSummary? {
    val active = downloads.filter { it.isActive && predicate(it) }
    if (active.isEmpty()) return null
    val percent = active
        .map { it.progress.coerceIn(0, 100) }
        .average()
        .roundToLong()
        .toInt()
        .coerceIn(0, 100)
    val speed = active.sumOf { metrics[it.episodeId]?.speedBytesPerSec ?: 0L }
    val eta = if (speed > 0L) {
        active.mapNotNull { metrics[it.episodeId]?.etaSeconds }.maxOrNull()
    } else {
        null
    }
    return DownloadsSummary(
        activeCount = active.size,
        percent = percent,
        speedBytesPerSec = speed,
        etaSeconds = eta,
    )
}

/** Сколько скачано/занято на диске: релизы, серии и фактический объём файлов. */
data class DownloadsUsage(
    val releasesCount: Int = 0,
    val episodesCount: Int = 0,
    val totalBytes: Long = 0L,
) {
    val hasDownloads: Boolean
        get() = episodesCount > 0
}

/** Фактически занятые байты записи: готовые — весь объём, остальные — сколько уже скачано. */
fun OfflineDownload.occupiedBytes(): Long = when (status) {
    OfflineDownloadStatus.COMPLETED -> bytesTotal
    OfflineDownloadStatus.QUEUED -> 0L
    else -> bytesDownloaded
}.coerceAtLeast(0L)

fun buildDownloadsUsage(downloads: List<OfflineDownload>): DownloadsUsage = DownloadsUsage(
    releasesCount = downloads.map { it.releaseId }.distinct().size,
    episodesCount = downloads.size,
    totalBytes = downloads.sumOf { it.occupiedBytes() },
)

/** Русское склонение существительного после числа: 1 релиз, 2 релиза, 5 релизов, 11 релизов. */
fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val n = count.coerceAtLeast(0)
    val mod100 = n % 100
    val mod10 = n % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

fun formatReleasesCount(count: Int): String = "$count ${pluralRu(count, "релиз", "релиза", "релизов")}"

fun formatEpisodesCount(count: Int): String = "$count ${pluralRu(count, "серия", "серии", "серий")}"

/** Строка под шапкой «Загрузок»: «3 релиза · 7 серий · 1,8 ГБ»; null — загрузок нет. */
fun formatDownloadsUsageLine(usage: DownloadsUsage): String? {
    if (!usage.hasDownloads) return null
    return buildList {
        add(formatReleasesCount(usage.releasesCount))
        add(formatEpisodesCount(usage.episodesCount))
        if (usage.totalBytes > 0L) add(Utils.readableFileSize(usage.totalBytes))
    }.joinToString(" · ")
}

/** Подпись строки «Загрузки» в настройках: «7 серий · 1,8 ГБ» или «Нет загрузок». */
fun formatDownloadsStorageSummary(usage: DownloadsUsage): String {
    if (!usage.hasDownloads) return "Нет загрузок"
    val episodes = formatEpisodesCount(usage.episodesCount)
    return if (usage.totalBytes > 0L) {
        "$episodes · ${Utils.readableFileSize(usage.totalBytes)}"
    } else {
        episodes
    }
}

/**
 * Подпись группы релиза на «Загрузках»: «Серий: 3 • 1,2 ГБ • просмотрено 2»
 * (размер и просмотры скрыты, если их нет).
 */
fun formatDownloadsGroupSubtitle(items: List<OfflineDownload>, viewedCount: Int = 0): String {
    val size = items.sumOf { it.occupiedBytes() }
    return buildString {
        append("Серий: ${items.size}")
        if (size > 0L) append(" • ${Utils.readableFileSize(size)}")
        if (viewedCount > 0) append(" • просмотрено $viewedCount")
    }
}

/** Человекочитаемое оставшееся время: «<1 мин», «3 мин», «1 ч 5 мин». */
fun formatEta(seconds: Long): String {
    val total = seconds.coerceAtLeast(0L)
    return when {
        total < 60L -> "<1 мин"
        total < 3600L -> "${(total + 59L) / 60L} мин"
        else -> {
            val hours = total / 3600L
            val minutes = (total % 3600L) / 60L
            if (minutes == 0L) "$hours ч" else "$hours ч $minutes мин"
        }
    }
}

/** ETA с тильдой только для приблизительных значений: «~3 мин», но «<1 мин». */
fun formatEtaApprox(seconds: Long): String {
    val text = formatEta(seconds)
    return if (text.startsWith("<")) text else "~$text"
}

/** Скорость загрузки: «850 КБ/с» / «1.2 МБ/с». */
fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    val kb = bytesPerSec / 1024.0
    return if (kb < 1024.0) {
        String.format(Locale.US, "%.0f КБ/с", kb)
    } else {
        String.format(Locale.US, "%.1f МБ/с", kb / 1024.0)
    }
}

/** Строка скорости/ETA для подписи активной загрузки: « • 1.2 МБ/с • ~3 мин». */
fun formatDownloadMetricsSuffix(metrics: DownloadMetrics?): String {
    if (metrics == null || metrics.speedBytesPerSec <= 0L) return ""
    val parts = buildList {
        add(formatSpeed(metrics.speedBytesPerSec))
        metrics.etaSeconds?.let { add(formatEtaApprox(it)) }
    }.filter { it.isNotBlank() }
    if (parts.isEmpty()) return ""
    return " • " + parts.joinToString(" • ")
}
