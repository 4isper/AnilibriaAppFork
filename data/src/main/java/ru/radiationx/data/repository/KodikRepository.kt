package ru.radiationx.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.remote.api.KodikApi
import ru.radiationx.data.datasource.remote.api.ShikimoriApi
import ru.radiationx.data.entity.domain.kodik.KodikApiException
import ru.radiationx.data.entity.domain.kodik.KodikPage
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikTokenMissingException
import ru.radiationx.data.entity.domain.kodik.ShikimoriMeta
import ru.radiationx.data.entity.mapper.applyShikimoriMeta
import ru.radiationx.data.entity.mapper.toDomainPage
import ru.radiationx.data.entity.mapper.toMeta
import ru.radiationx.data.kodik.KodikCacheStats
import ru.radiationx.data.kodik.KodikCatalogCache
import ru.radiationx.data.kodik.KodikMemoryCache
import ru.radiationx.data.kodik.KodikMatcher
import ru.radiationx.data.kodik.KodikStreamResolver
import ru.radiationx.data.kodik.KodikTokenSource
import java.util.concurrent.ConcurrentHashMap

class KodikRepository constructor(
    private val kodikApi: KodikApi,
    private val shikimoriApi: ShikimoriApi,
    private val preferencesHolder: PreferencesHolder,
    private val tokenSource: KodikTokenSource,
    private val streamResolver: KodikStreamResolver,
) {

    companion object {
        private const val CATALOG_LIMIT = "40"
        // У Kodik /search нет пагинации (next_page только у /list) и лимит не больше 100,
        // а при меньшем limit выдача усекается и часть совпадений теряется (например,
        // для «Записки аптекаря» 3-й сезон не попадал в 40/50 результатов). Поэтому все
        // поисковые запросы идут с максимальным limit.
        private const val SEARCH_LIMIT = "100"
        private const val DETAIL_LIMIT = SEARCH_LIMIT
        private const val SHIKIMORI_TIMEOUT_MS = 3500L
        private const val STREAM_CACHE_TTL_MS = 15 * 60 * 1000L
        private const val CATALOG_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val TRANSLATIONS_CACHE_TTL_MS = 30 * 60 * 1000L
        private const val SHIKIMORI_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
        private const val TOKEN_PARAM_REGEX = "([?&]token=)[^&]*"
        private val TOKEN_PARAM_PATTERN = Regex(TOKEN_PARAM_REGEX)
    }

    private val translationsCache = KodikMemoryCache<Int, List<KodikRelease>>(
        ttlMs = TRANSLATIONS_CACHE_TTL_MS,
        maxEntries = 100,
    )
    private val shikimoriCache = KodikMemoryCache<String, ShikimoriMeta>(
        ttlMs = SHIKIMORI_CACHE_TTL_MS,
        maxEntries = 200,
    )
    private val streamCache = KodikMemoryCache<String, KodikStream>(
        ttlMs = STREAM_CACHE_TTL_MS,
        maxEntries = 100,
    )
    private val catalogCache = KodikCatalogCache(CATALOG_CACHE_TTL_MS)

    /** Очистка всех in-memory кэшей Kodik (каталог, потоки, озвучки, Shikimori). */
    fun clearMemoryCaches() {
        catalogCache.clear()
        streamCache.clear()
        translationsCache.clear()
        shikimoriCache.clear()
    }

    fun cacheStats(): KodikCacheStats = KodikCacheStats(
        catalog = catalogCache.stats(),
        streams = streamCache.stats(),
        translations = translationsCache.stats(),
        shikimori = shikimoriCache.stats(),
    )

    private fun effectiveToken(saved: String): String {
        val value = saved.trim()
        if (value.isNotEmpty()) return value
        return tokenSource.defaults().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    }

    /** Поток актуального токена: сохранённый в настройках или встроенный по умолчанию. */
    fun observeToken(): Flow<String> {
        return preferencesHolder.kodikToken
            .map { effectiveToken(it) }
            .distinctUntilChanged()
    }

    fun observeTokenAvailable(): Flow<Boolean> = observeToken().map { it.isNotBlank() }

    fun hasToken(): Boolean = effectiveToken(preferencesHolder.kodikToken.value).isNotBlank()

    private fun currentToken(): String {
        val token = effectiveToken(preferencesHolder.kodikToken.value)
        if (token.isEmpty()) throw KodikTokenMissingException()
        return token
    }

    private fun animeTypes(): String = KodikMatcher.ANIME_TYPES.joinToString(",")

    /**
     * Выполняет запрос с текущим токеном; если Kodik сообщил о неверном токене —
     * подбирает рабочий из встроенных/публичного списка, сохраняет его и повторяет запрос.
     */
    private suspend fun <T> withToken(block: suspend (String) -> T): T {
        val token = currentToken()
        return try {
            block(token)
        } catch (e: KodikApiException) {
            if (!e.isTokenError()) throw e
            val recovered = recoverToken(token) ?: throw e
            block(recovered)
        }
    }

    private suspend fun recoverToken(failedToken: String): String? {
        val candidates = try {
            tokenSource.candidateTokens(failedToken)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        for (candidate in candidates) {
            val works = try {
                val response = kodikApi.search(
                    candidate,
                    mapOf(
                        "limit" to "1",
                        "types" to animeTypes(),
                        "title" to "a",
                    ),
                )
                response.error.isNullOrBlank()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (works) {
                preferencesHolder.kodikToken.value = candidate
                return candidate
            }
        }
        return null
    }

    private fun substituteToken(url: String, token: String): String {
        return if (TOKEN_PARAM_PATTERN.containsMatchIn(url)) {
            TOKEN_PARAM_PATTERN.replace(url, "$1$token")
        } else {
            url
        }
    }

    /**
     * Каталог Kodik: пустой запрос — свежие тайтлы через `/list`,
     * непустой — поиск по названию через `/search`.
     */
    suspend fun catalog(
        query: String,
        nextPage: String? = null,
        force: Boolean = false,
    ): KodikPage {
        if (!force) {
            catalogCache.get(query, nextPage)?.let { return it }
        }
        val result = withToken { token ->
            val params = mutableMapOf(
                "limit" to CATALOG_LIMIT,
                "types" to animeTypes(),
                "with_material_data" to "true",
            )
            val page = nextPage?.let { substituteToken(it, token) }
            val response = if (query.isBlank()) {
                params["sort"] = "updated_at"
                params["order"] = "desc"
                kodikApi.list(token, params, page)
            } else {
                params["limit"] = SEARCH_LIMIT
                params["title"] = query.trim()
                kodikApi.search(token, params, page)
            }
            if (!response.error.isNullOrBlank()) {
                throw KodikApiException(response.error)
            }
            response.toDomainPage()
        }
        catalogCache.put(query, nextPage, result)
        return result
    }

    /**
     * Подбирает озвучки Kodik для релиза AniLiberty по его названиям и году.
     * Возвращает пустой список, если токен не задан или совпадений нет.
     */
    suspend fun findTranslations(
        releaseId: Int,
        names: List<String>,
        year: Int?,
    ): List<KodikRelease> {
        if (!hasToken()) return emptyList()
        translationsCache.get(releaseId)?.let { return it }
        return withToken { token ->
            findTranslationsInternal(token, releaseId, names, year)
        }
    }

    private suspend fun findTranslationsInternal(
        token: String,
        releaseId: Int,
        names: List<String>,
        year: Int?,
    ): List<KodikRelease> {
        val variants = KodikMatcher.titleQueryVariants(names)
        val baseParams = mapOf(
            "limit" to SEARCH_LIMIT,
            "types" to animeTypes(),
            "with_seasons" to "true",
            "with_episodes" to "true",
        )
        var selected: List<KodikRelease> = emptyList()
        for (query in variants.take(4)) {
            val response = kodikApi.search(token, baseParams + ("title" to query))
            if (!response.error.isNullOrBlank()) {
                throw KodikApiException(response.error)
            }
            val page = response.toDomainPage()
            selected = KodikMatcher.selectTranslations(page.items, names, year)
            if (selected.isNotEmpty()) break
        }
        translationsCache.put(releaseId, selected)
        return selected
    }

    /**
     * Загружает все озвучки тайтла с сезонами и сериями для экрана деталей.
     * Пытается найти тайтл последовательно по id, shikimori/kinopoisk id и оригинальному названию.
     * Метаданные обогащаются из Shikimori (если доступен), с фолбэком на данные Kodik.
     */
    suspend fun loadTitle(
        id: String?,
        shikimoriId: String?,
        kinopoiskId: String?,
        titleOrig: String?,
        year: Int?,
    ): List<KodikRelease> = withToken { token ->
        loadTitleInternal(token, id, shikimoriId, kinopoiskId, titleOrig, year)
    }

    private suspend fun loadTitleInternal(
        token: String,
        id: String?,
        shikimoriId: String?,
        kinopoiskId: String?,
        titleOrig: String?,
        year: Int?,
    ): List<KodikRelease> {
        val byTranslation = linkedMapOf<String, KodikRelease>()

        suspend fun query(extra: Map<String, String>) {
            val params = mutableMapOf(
                "limit" to DETAIL_LIMIT,
                "types" to animeTypes(),
                "with_seasons" to "true",
                "with_episodes" to "true",
                "with_material_data" to "true",
            )
            params.putAll(extra)
            val response = kodikApi.search(token, params)
            if (!response.error.isNullOrBlank()) {
                throw KodikApiException(response.error)
            }
            val items = response.toDomainPage().items
                .filter { KodikMatcher.isAllowedType(it.type) }
            val filtered = if (year != null) {
                items.filter { it.year == year }.ifEmpty { items }
            } else {
                items
            }
            filtered.forEach { item ->
                val key = item.translation?.id?.toString() ?: item.translationTitle.lowercase()
                val existed = byTranslation[key]
                if (existed == null || !item.poster.isNullOrBlank() && existed.poster.isNullOrBlank()) {
                    byTranslation[key] = item
                }
            }
        }

        // Сначала id (озвучка тайтла), затем shikimori/kinopoisk id для полноты списка озвучек
        val primary = buildList {
            if (!id.isNullOrBlank()) add(mapOf("id" to id))
            if (!shikimoriId.isNullOrBlank()) add(mapOf("shikimori_id" to shikimoriId))
        }
        for (extra in primary) {
            query(extra)
            if (byTranslation.isNotEmpty() && (shikimoriId.isNullOrBlank() || extra.containsKey("shikimori_id"))) {
                break
            }
        }
        if (byTranslation.isEmpty()) {
            val fallbacks = buildList {
                if (!kinopoiskId.isNullOrBlank()) add(mapOf("kinopoisk_id" to kinopoiskId))
                if (!titleOrig.isNullOrBlank()) add(mapOf("title_orig" to titleOrig))
            }
            for (extra in fallbacks) {
                query(extra)
                if (byTranslation.isNotEmpty()) break
            }
        }

        val result = byTranslation.values.toList()
        val resolvedShikimoriId = shikimoriId?.takeIf { it.isNotBlank() }
            ?: result.firstNotNullOfOrNull { it.shikimoriId }
        if (resolvedShikimoriId == null) return result
        val meta = loadShikimoriMeta(resolvedShikimoriId) ?: return result
        return result.applyShikimoriMeta(meta)
    }

    /**
     * Прямые HLS-потоки Kodik для embed-ссылки (кеш на 15 минут: подписанные ссылки
     * в путях `:YYYYMMDDHH` живут часами).
     */
    suspend fun resolveStream(embedLink: String, force: Boolean = false): KodikStream {
        val key = embedLink.trim()
        if (!force) {
            streamCache.get(key)?.let { return it }
        }
        val stream = streamResolver.resolve(key)
        streamCache.put(key, stream)
        return stream
    }

    private suspend fun loadShikimoriMeta(shikimoriId: String): ShikimoriMeta? {
        shikimoriCache.get(shikimoriId)?.let { return it }
        // Shikimori — необязательное обогащение: не даём ему задерживать экран тайтла
        val result = withTimeoutOrNull(SHIKIMORI_TIMEOUT_MS) {
            shikimoriApi.getAnime(shikimoriId)
        } ?: return null
        val (baseUrl, response) = result
        val meta = response.toMeta(baseUrl)
        val hasData = meta.poster != null || meta.description != null ||
            meta.genres.isNotEmpty() || meta.rating != null
        if (hasData) {
            shikimoriCache.put(shikimoriId, meta)
        }
        return meta
    }
}

private fun KodikApiException.isTokenError(): Boolean {
    val text = message?.lowercase().orEmpty()
    return "токен" in text || "token" in text || "unauthorized" in text || "401" in text
}
