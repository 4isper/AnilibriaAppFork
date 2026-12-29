package ru.radiationx.data.kodik

import ru.radiationx.data.entity.domain.kodik.KodikCatalogItem
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikTranslation

/**
 * Чистые функции сопоставления тайтлов Kodik с релизами AniLiberty
 * и группировки каталога. Вынесены отдельно, чтобы покрывать тестами.
 */
object KodikMatcher {

    val ANIME_TYPES = setOf("anime", "anime-serial")

    private val NON_WORD = Regex("[^\\p{L}\\p{Nd}]+")
    private val SPACES = Regex("\\s+")
    private val ANILIBRIA = Regex("ani\\s*li[bv]e?r(ia|ty)", RegexOption.IGNORE_CASE)

    fun normalizeTitle(raw: String?): String {
        return raw.orEmpty()
            .lowercase()
            .replace('ё', 'е')
            .replace(NON_WORD, " ")
            .replace(SPACES, " ")
            .trim()
    }

    /**
     * Варианты поисковых запросов по названиям релиза: сначала латиница
     * (совпадает с `title_orig` Kodik), затем кириллица; для каждого названия
     * также пробуем часть до тире («X — новая озвучка» -> «X»).
     */
    fun titleQueryVariants(names: List<String>): List<String> {
        val latin = mutableListOf<String>()
        val other = mutableListOf<String>()
        names.forEach { rawName ->
            val name = rawName.trim()
            val cleaned = name
                .substringBefore(" — ")
                .substringBefore(" – ")
                .substringBefore(" - ")
                .trim()
            listOf(name, cleaned).forEach { variant ->
                if (variant.length < 2) return@forEach
                if (variant.any { it in 'a'..'z' || it in 'A'..'Z' }) {
                    latin.add(variant)
                } else {
                    other.add(variant)
                }
            }
        }
        return (latin + other).distinct()
    }

    fun isAniLibriaTranslation(title: String?): Boolean = ANILIBRIA.containsMatchIn(title.orEmpty())

    fun isAllowedType(type: String?): Boolean = type?.lowercase() in ANIME_TYPES

    /** 3 — точное совпадение, 2 — вхождение, 1 — совпадение по значимым словам, 0 — мимо. */
    fun titleScore(release: KodikRelease, normalizedNames: List<String>): Int {
        val titles = listOfNotNull(release.titleOrig, release.title, release.otherTitle)
            .map(::normalizeTitle)
            .filter { it.isNotEmpty() }
        var best = 0
        for (candidate in titles) {
            for (name in normalizedNames) {
                if (candidate == name) return 3
                if (name.length >= 4 && candidate.length >= 4 &&
                    (candidate.contains(name) || name.contains(candidate))
                ) {
                    best = maxOf(best, 2)
                    continue
                }
                val candidateWords = candidate.split(' ').filter { it.length >= 3 }
                val nameWords = name.split(' ').filter { it.length >= 3 }
                if (candidateWords.isNotEmpty() && nameWords.isNotEmpty() &&
                    (candidateWords.all { it in nameWords } || nameWords.all { it in candidateWords })
                ) {
                    best = maxOf(best, 1)
                }
            }
        }
        return best
    }

    private fun qualityRank(release: KodikRelease): Int {
        val quality = release.quality ?: return 0
        return when {
            quality.contains("2160", true) -> 4
            quality.contains("1080", true) -> 3
            quality.contains("720", true) -> 2
            quality.contains("480", true) -> 1
            else -> 0
        }
    }

    /**
     * Из результатов поиска Kodik выбирает озвучки того же тайтла, что и релиз
     * AniLiberty: аниме-тип, совпадение названия, при наличии — тот же год,
     * доминирующий `shikimori_id`, без дублей озвучек и без AniLibria
     * (она уже есть в основном плеере приложения).
     */
    fun selectTranslations(
        results: List<KodikRelease>,
        releaseNames: List<String>,
        releaseYear: Int?,
    ): List<KodikRelease> {
        val normalizedNames = releaseNames
            .map(::normalizeTitle)
            .filter { it.length >= 2 }
            .distinct()
        if (normalizedNames.isEmpty()) return emptyList()

        var scored = results
            .filter { isAllowedType(it.type) }
            .map { it to titleScore(it, normalizedNames) }
            .filter { it.second > 0 }
            .map { it.first }
        if (scored.isEmpty()) return emptyList()

        if (releaseYear != null) {
            val sameYear = scored.filter { it.year == releaseYear }
            if (sameYear.isNotEmpty()) {
                scored = sameYear
            }
        }

        val dominantShikimori = scored
            .mapNotNull { it.shikimoriId }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        scored = if (dominantShikimori != null) {
            scored.filter { it.shikimoriId == dominantShikimori }
        } else {
            val groupKey = scored.first().groupKey
            scored.filter { it.groupKey == groupKey }
        }

        val byTranslation = linkedMapOf<String, KodikRelease>()
        scored.forEach { item ->
            val key = item.translation?.id?.toString()
                ?: item.translationTitle.lowercase()
            val existing = byTranslation[key]
            if (existing == null || qualityRank(item) > qualityRank(existing)) {
                byTranslation[key] = item
            }
        }
        return byTranslation.values
            .filterNot { isAniLibriaTranslation(it.translation?.title) }
            .take(8)
    }

    /**
     * Схлопывает разные озвучки одного тайтла в одну карточку каталога,
     * сохраняя порядок первого появления.
     */
    fun groupForCatalog(items: List<KodikRelease>): List<KodikCatalogItem> {
        val groups = linkedMapOf<String, MutableList<KodikRelease>>()
        items.forEach { item ->
            groups.getOrPut(item.groupKey) { mutableListOf() }.add(item)
        }
        return groups.map { (key, group) ->
            val withPoster = group.firstOrNull { !it.poster.isNullOrBlank() } ?: group.first()
            val withDescription = group.firstOrNull { !it.description.isNullOrBlank() } ?: withPoster
            val translations = linkedMapOf<String, KodikTranslation>()
            group.forEach { item ->
                item.translation?.let { translation ->
                    val translationKey = translation.id.toString()
                    if (!translations.containsKey(translationKey)) {
                        translations[translationKey] = translation
                    }
                }
            }
            KodikCatalogItem(
                key = key,
                id = withPoster.id,
                shikimoriId = group.firstNotNullOfOrNull { it.shikimoriId },
                kinopoiskId = group.firstNotNullOfOrNull { it.kinopoiskId },
                title = withPoster.title,
                titleOrig = withPoster.titleOrig,
                year = group.firstNotNullOfOrNull { it.year },
                poster = group.firstNotNullOfOrNull { it.poster },
                description = withDescription.description,
                genres = group.firstNotNullOfOrNull { it.genres.takeIf { genres -> genres.isNotEmpty() } }.orEmpty(),
                rating = group.firstNotNullOfOrNull { it.rating },
                episodesCount = group.firstNotNullOfOrNull { it.episodesCount },
                quality = group.firstNotNullOfOrNull { it.quality },
                translations = translations.values.toList(),
                sample = withPoster,
            )
        }
    }
}
