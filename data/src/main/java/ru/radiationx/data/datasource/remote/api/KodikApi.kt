package ru.radiationx.data.datasource.remote.api

import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.entity.domain.kodik.KodikApiException
import ru.radiationx.data.entity.response.kodik.KodikErrorResponse
import ru.radiationx.data.entity.response.kodik.KodikSearchResponse
import ru.radiationx.data.system.HttpException
import java.io.IOException

/**
 * Клиент Kodik API (`/search`, `/list`). Токен передаётся параметром запроса.
 * Основной домен — `kodik-api.com`, резервный — `kodikapi.com`.
 */
class KodikApi constructor(
    private val client: IClient,
    private val moshi: Moshi,
) {

    companion object {
        val BASE_URLS = listOf("https://kodik-api.com", "https://kodikapi.com")
    }

    private val responseAdapter by lazy { moshi.adapter(KodikSearchResponse::class.java) }
    private val errorAdapter by lazy { moshi.adapter(KodikErrorResponse::class.java) }

    suspend fun search(
        token: String,
        params: Map<String, String>,
        nextPage: String? = null,
    ): KodikSearchResponse = execute("search", token, params, nextPage)

    suspend fun list(
        token: String,
        params: Map<String, String>,
        nextPage: String? = null,
    ): KodikSearchResponse = execute("list", token, params, nextPage)

    private suspend fun execute(
        path: String,
        token: String,
        params: Map<String, String>,
        nextPage: String?,
    ): KodikSearchResponse {
        val attempts = buildAttempts(path, token, params, nextPage)
        var lastNetworkError: Throwable? = null
        var apiError: String? = null
        for ((url, args) in attempts) {
            try {
                val body = client.get(url, args)
                val parsed = responseAdapter.fromJson(body)
                    ?: throw KodikApiException("Пустой ответ Kodik")
                if (!parsed.error.isNullOrBlank()) {
                    apiError = parsed.error
                    break
                }
                return parsed
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                apiError = extractHttpError(e)
                break
            } catch (e: KodikApiException) {
                throw e
            } catch (e: IOException) {
                lastNetworkError = e
            } catch (e: Exception) {
                lastNetworkError = e
            }
        }
        throw KodikApiException(
            apiError ?: lastNetworkError?.message ?: "Не удалось связаться с Kodik"
        )
    }

    private fun buildAttempts(
        path: String,
        token: String,
        params: Map<String, String>,
        nextPage: String?,
    ): List<Pair<String, Map<String, String>>> {
        if (!nextPage.isNullOrBlank()) {
            val normalized = when {
                nextPage.startsWith("//") -> "https:$nextPage"
                else -> nextPage
            }
            if (normalized.startsWith("http://") || normalized.startsWith("https://")) {
                val hasToken = normalized.contains("token=", ignoreCase = true)
                val args = if (hasToken) emptyMap() else mapOf("token" to token)
                return listOf(normalized to args)
            }
            return BASE_URLS.map { base ->
                "$base/$path" to (params + mapOf("token" to token, "next_page" to normalized))
            }
        }
        val args = params + mapOf("token" to token)
        return BASE_URLS.map { base -> "$base/$path" to args }
    }

    private fun extractHttpError(e: HttpException): String? {
        val body = runCatching { e.response.body.string() }.getOrNull()
        return body
            ?.let { raw -> runCatching { errorAdapter.fromJson(raw)?.error }.getOrNull() }
            ?: e.message
    }
}
