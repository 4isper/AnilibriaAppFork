package ru.radiationx.anilibria.ui.fragments.downloads

import ru.radiationx.data.entity.common.PlayerQuality

/** Вариант качества для скачивания Kodik-серии (реальные разрешения из потока). */
data class KodikDownloadOption(
    val qualityValue: Int,
    val quality: PlayerQuality,
    val label: String,
    val url: String,
)

/**
 * Для онлайн-серий AniLibria: ближайшее доступное качество под предпочтение
 * пользователя. null — у серии вообще нет доступных потоков.
 */
fun chooseOnlineDownloadQuality(
    preferred: PlayerQuality,
    hasSd: Boolean,
    hasHd: Boolean,
    hasFullHd: Boolean,
): PlayerQuality? = when (preferred) {
    PlayerQuality.SD -> when {
        hasSd -> PlayerQuality.SD
        hasHd -> PlayerQuality.HD
        hasFullHd -> PlayerQuality.FULLHD
        else -> null
    }

    PlayerQuality.HD -> when {
        hasHd -> PlayerQuality.HD
        hasSd -> PlayerQuality.SD
        hasFullHd -> PlayerQuality.FULLHD
        else -> null
    }

    PlayerQuality.FULLHD -> when {
        hasFullHd -> PlayerQuality.FULLHD
        hasHd -> PlayerQuality.HD
        hasSd -> PlayerQuality.SD
        else -> null
    }
}

/**
 * Выбирает поток Kodik под предпочтение: SD -> 480/360, HD -> 720/480/360,
 * FULLHD -> 1080/720/480; если точного совпадения нет — ближайшее доступное.
 */
fun List<KodikDownloadOption>.pickDownloadOption(preferred: PlayerQuality): KodikDownloadOption? {
    if (isEmpty()) return null
    val sorted = sortedBy { it.qualityValue }
    val exactOrder = when (preferred) {
        PlayerQuality.SD -> listOf(480, 360)
        PlayerQuality.HD -> listOf(720, 480, 360)
        PlayerQuality.FULLHD -> listOf(1080, 720, 480)
    }
    for (qualityValue in exactOrder) {
        sorted.firstOrNull { it.qualityValue == qualityValue }?.let { return it }
    }
    return when (preferred) {
        PlayerQuality.SD -> sorted.first()
        PlayerQuality.HD, PlayerQuality.FULLHD -> sorted.last()
    }
}
