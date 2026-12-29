package ru.radiationx.data.entity.common

/**
 * Настройка качества офлайн-загрузок:
 * [ASK] — каждый раз показывать выбор качества, иначе скачивать сразу в выбранном.
 */
enum class DownloadQualityMode {
    ASK,
    SD,
    HD,
    FULLHD,
}

/** Предпочитаемое качество для автоматического скачивания (null — спрашивать каждый раз). */
fun DownloadQualityMode.preferredQuality(): PlayerQuality? = when (this) {
    DownloadQualityMode.ASK -> null
    DownloadQualityMode.SD -> PlayerQuality.SD
    DownloadQualityMode.HD -> PlayerQuality.HD
    DownloadQualityMode.FULLHD -> PlayerQuality.FULLHD
}
