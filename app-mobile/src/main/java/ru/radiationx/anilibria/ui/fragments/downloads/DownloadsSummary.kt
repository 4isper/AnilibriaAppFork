package ru.radiationx.anilibria.ui.fragments.downloads

import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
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
