package ru.radiationx.data.entity.mapper

import ru.radiationx.data.entity.domain.kodik.KodikEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPage
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikSeason
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikTranslation
import ru.radiationx.data.entity.domain.kodik.ShikimoriMeta
import ru.radiationx.data.entity.response.kodik.KodikItemResponse
import ru.radiationx.data.entity.response.kodik.KodikSearchResponse
import ru.radiationx.data.entity.response.shikimori.ShikimoriAnimeResponse
import ru.radiationx.data.entity.domain.release.QualityInfo

private val BB_TAG_REGEX = Regex("\\[/?[a-zA-Z][a-zA-Z0-9_-]*(=[^\\]]*)?]")
private val BB_IMAGE_REGEX = Regex("\\[img].*?\\[/img]", RegexOption.IGNORE_CASE)
private val HTML_TAG_REGEX = Regex("<[^>]+>")
private val MULTI_NEWLINES_REGEX = Regex("\n{3,}")

internal fun String?.toKodikEmbedUrl(): String? {
    val value = this?.trim().orEmpty()
    if (value.isEmpty()) return null
    return when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://") -> "https://" + value.removePrefix("http://")
        else -> value
    }
}

internal fun String?.toKodikImageUrl(): String? {
    val value = this?.trim().orEmpty()
    if (value.isEmpty()) return null
    return when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("/") -> "https://shikimori.one$value"
        else -> value
    }
}

fun KodikSearchResponse.toDomainPage(): KodikPage = KodikPage(
    items = results.orEmpty().mapNotNull { it.toDomain() },
    nextPage = nextPage?.takeIf { it.isNotBlank() },
    total = total ?: 0,
)

fun KodikItemResponse.toDomain(): KodikRelease? {
    val embedLink = link.toKodikEmbedUrl() ?: return null
    val meta = materialData

    val domainSeasons = seasons?.seasons.orEmpty()
        .mapNotNull { (seasonKey, season) ->
            val seasonNumber = seasonKey.toIntOrNull() ?: return@mapNotNull null
            val episodes = season.episodes.mapNotNull { (episodeKey, episode) ->
                val episodeLink = episode.link.toKodikEmbedUrl() ?: return@mapNotNull null
                KodikEpisode(
                    season = seasonNumber,
                    number = episodeKey,
                    title = episode.title?.takeIf { it.isNotBlank() },
                    link = episodeLink,
                )
            }.sortedWith(compareBy({ it.number.toIntOrNull() ?: Int.MAX_VALUE }, { it.number }))
            KodikSeason(
                number = seasonNumber,
                title = season.title?.takeIf { it.isNotBlank() },
                link = season.link.toKodikEmbedUrl(),
                episodes = episodes,
            )
        }
        .sortedBy { it.number }

    val flatEpisodes = domainSeasons.flatMap { it.episodes }

    val genres = meta?.animeGenres?.takeIf { it.isNotEmpty() }
        ?: meta?.genres?.takeIf { it.isNotEmpty() }
        ?: meta?.allGenres?.takeIf { it.isNotEmpty() }
        ?: emptyList()

    return KodikRelease(
        id = id?.takeIf { it.isNotBlank() },
        type = type,
        link = embedLink,
        title = title?.takeIf { it.isNotBlank() }
            ?: meta?.title?.takeIf { it.isNotBlank() }
            ?: meta?.animeTitle?.takeIf { it.isNotBlank() }
            ?: "Без названия",
        titleOrig = titleOrig?.takeIf { it.isNotBlank() }
            ?: meta?.titleEn?.takeIf { it.isNotBlank() },
        otherTitle = otherTitle?.takeIf { it.isNotBlank() },
        year = year ?: meta?.year,
        translation = translation?.let {
            KodikTranslation(
                id = it.id ?: 0,
                title = it.title.orEmpty().trim(),
                type = it.type,
            )
        },
        quality = quality?.takeIf { it.isNotBlank() },
        shikimoriId = shikimoriId?.takeIf { it.isNotBlank() },
        kinopoiskId = kinopoiskId?.takeIf { it.isNotBlank() },
        imdbId = imdbId?.takeIf { it.isNotBlank() },
        episodesCount = episodesCount ?: meta?.episodesTotal,
        lastSeason = lastSeason,
        lastEpisode = lastEpisode,
        poster = meta?.posterUrl.toKodikImageUrl(),
        description = (meta?.description ?: meta?.animeDescription)?.trim()?.takeIf { it.isNotEmpty() },
        genres = genres,
        rating = meta?.shikimoriRating ?: meta?.kinopoiskRating ?: meta?.imdbRating,
        ageRating = meta?.minimalAge?.let { "$it+" } ?: meta?.ratingMpaa,
        kind = meta?.animeKind,
        status = meta?.animeStatus,
        studios = meta?.animeStudios.orEmpty(),
        seasons = domainSeasons,
        episodes = flatEpisodes,
    )
}

/**
 * Разбор ответа Shikimori: описание приходит с BB-кодом, поэтому чистим его
 * и превращаем в простой HTML (абзацы через `<br>`), который умеет рисовать UI.
 */
fun ShikimoriAnimeResponse.toMeta(baseUrl: String): ShikimoriMeta {
    val imageUrl = (image?.original ?: image?.preview)?.let { raw ->
        if (raw.startsWith("http")) raw
        else "$baseUrl/${raw.trimStart('/')}"
    }
    val cleanDescription = description
        ?.replace(BB_IMAGE_REGEX, "")
        ?.replace(BB_TAG_REGEX, "")
        ?.replace("&nbsp;", " ")
        ?.replace("&quot;", "\"")
        ?.replace("&laquo;", "«")
        ?.replace("&raquo;", "»")
        ?.replace("&mdash;", "—")
        ?.replace("&ndash;", "–")
        ?.replace("\r\n", "\n")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { plain ->
            plain
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace(MULTI_NEWLINES_REGEX, "\n\n")
                .replace("\n", "<br>")
        }
    val genres = genres.orEmpty().mapNotNull { genre ->
        (genre.russian ?: genre.name)?.takeIf { it.isNotBlank() }
    }
    val studios = studios.orEmpty()
        .filter { it.real != false }
        .mapNotNull { it.name?.takeIf { name -> name.isNotBlank() } }
    return ShikimoriMeta(
        poster = imageUrl,
        description = cleanDescription,
        genres = genres,
        rating = score?.trim()?.replace(',', '.')?.toDoubleOrNull(),
        year = airedOn?.take(4)?.toIntOrNull(),
        episodesCount = episodes?.takeIf { it > 0 },
        kind = kind,
        status = status,
        studios = studios,
    )
}

/** Удаляет HTML-теги из описания (используется для краткого описания в карточках). */
fun String?.stripHtmlTags(): String? {
    return this
        ?.replace(HTML_TAG_REGEX, " ")
        ?.replace("&nbsp;", " ")
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

fun List<KodikRelease>.applyShikimoriMeta(meta: ShikimoriMeta?): List<KodikRelease> {
    if (meta == null) return this
    return map { release ->
        release.copy(
            poster = meta.poster ?: release.poster,
            description = meta.description ?: release.description,
            genres = meta.genres.ifEmpty { release.genres },
            rating = meta.rating ?: release.rating,
            year = meta.year ?: release.year,
            episodesCount = meta.episodesCount ?: release.episodesCount,
            kind = meta.kind ?: release.kind,
            status = meta.status ?: release.status,
            studios = meta.studios.ifEmpty { release.studios },
        )
    }
}

/**
 * Раскладывает потоки Kodik (360/480/720/1080...) по слотам качества плеера:
 * SD -> 480 (или 360), HD -> 720, FULLHD -> 1080. Лишние качества игнорируются,
 * отсутствующие слоты остаются null — QualityInfo сам подберёт ближайшее доступное.
 */
fun KodikStream.toQualityInfo(): QualityInfo {
    val sd = qualities[480]
        ?: qualities[360]
        ?: qualities[720]
        ?: qualities[1080]
        ?: qualities.values.firstOrNull()
    val hd = qualities[720]?.takeIf { it != sd }
    val fullHd = qualities[1080]?.takeIf { it != sd && it != hd }
    return QualityInfo(urlSd = sd, urlHd = hd, urlFullHd = fullHd)
}

/**
 * Подбирает поток Kodik под предпочтение пользователя (для офлайн-загрузки):
 * SD -> 480/360, HD -> 720 (иначе ближайшее меньшее), FULLHD -> 1080 (иначе лучшее доступное).
 */
fun KodikStream.urlForPlayerQuality(quality: PlayerQuality): String? {
    val sorted = qualities.toSortedMap()
    return when (quality) {
        PlayerQuality.SD -> sorted[480] ?: sorted[360] ?: sorted.values.firstOrNull()
        PlayerQuality.HD -> sorted[720] ?: sorted[480] ?: sorted[360] ?: sorted.values.lastOrNull()
        PlayerQuality.FULLHD -> sorted[1080] ?: sorted[720] ?: sorted[480] ?: sorted.values.lastOrNull()
    }
}
