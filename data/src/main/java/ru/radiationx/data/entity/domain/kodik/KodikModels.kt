package ru.radiationx.data.entity.domain.kodik

data class KodikTranslation(
    val id: Int,
    val title: String,
    val type: String?,
)

data class KodikEpisode(
    val season: Int?,
    val number: String,
    val title: String?,
    val link: String,
)

data class KodikSeason(
    val number: Int,
    val title: String?,
    val link: String?,
    val episodes: List<KodikEpisode>,
)

data class KodikRelease(
    val id: String?,
    val type: String?,
    val link: String,
    val title: String,
    val titleOrig: String?,
    val otherTitle: String?,
    val year: Int?,
    val translation: KodikTranslation?,
    val quality: String?,
    val shikimoriId: String?,
    val kinopoiskId: String?,
    val imdbId: String?,
    val episodesCount: Int?,
    val lastSeason: Int?,
    val lastEpisode: Int?,
    val poster: String?,
    val description: String?,
    val genres: List<String>,
    val rating: Double?,
    val ageRating: String?,
    val kind: String?,
    val status: String?,
    val studios: List<String>,
    val seasons: List<KodikSeason>,
    val episodes: List<KodikEpisode>,
) {
    val isSeries: Boolean
        get() = episodes.isNotEmpty() || type?.contains("serial", ignoreCase = true) == true

    val translationTitle: String
        get() = translation?.title?.takeIf { it.isNotBlank() } ?: "Озвучка"

    /** Ключ группировки дублей (разные озвучки одного тайтла) в каталоге. */
    val groupKey: String
        get() = shikimoriId?.let { "shikimori:$it" }
            ?: kinopoiskId?.let { "kinopoisk:$it" }
            ?: imdbId?.let { "imdb:$it" }
            ?: "title:${(titleOrig ?: title).lowercase().trim()}|${year ?: 0}"

    /** Ссылка для воспроизведения: первая серия, либо сам ролик (фильм). */
    val firstPlayableLink: String?
        get() = episodes.firstOrNull()?.link ?: link.takeIf { it.isNotBlank() }
}

data class KodikPage(
    val items: List<KodikRelease>,
    val nextPage: String?,
    val total: Int,
)

/** Сгруппированная карточка каталога: один тайтл и список его озвучек. */
data class KodikCatalogItem(
    val key: String,
    val id: String?,
    val shikimoriId: String?,
    val kinopoiskId: String?,
    val title: String,
    val titleOrig: String?,
    val year: Int?,
    val poster: String?,
    val description: String?,
    val genres: List<String>,
    val rating: Double?,
    val episodesCount: Int?,
    val quality: String?,
    val translations: List<KodikTranslation>,
    val sample: KodikRelease,
)

/** Метаданные Shikimori, которыми обогащаются тайтлы Kodik по `shikimori_id`. */
data class ShikimoriMeta(
    val poster: String?,
    val description: String?,
    val genres: List<String>,
    val rating: Double?,
    val year: Int?,
    val episodesCount: Int?,
    val kind: String?,
    val status: String?,
    val studios: List<String>,
)

/** Прямые HLS-потоки Kodik: качество (360/480/720/1080...) -> абсолютный URL m3u8. */
data class KodikStream(
    val qualities: Map<Int, String>,
) {
    val maxQuality: Int?
        get() = qualities.keys.maxOrNull()
}

class KodikApiException(message: String) : Exception(message)

class KodikStreamException(message: String) : Exception(message)

class KodikTokenMissingException : Exception("Не задан API-токен Kodik")
