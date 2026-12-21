package ru.radiationx.data.datasource.remote.api

import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.di.providers.SimpleClientWrapper
import ru.radiationx.data.entity.response.shikimori.ShikimoriAnimeResponse
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Публичный клиент Shikimori API для обогащения метаданных Kodik-тайтлов.
 * Shikimori требует осмысленный User-Agent, поэтому запрос идёт через OkHttp
 * напрямую, а не через общий [ru.radiationx.data.datasource.remote.IClient].
 */
class ShikimoriApi constructor(
    private val clientWrapper: SimpleClientWrapper,
    private val moshi: Moshi,
    private val buildConfig: SharedBuildConfig,
) {

    companion object {
        val BASE_URLS = listOf("https://shikimori.one", "https://shikimori.me")
    }

    private val adapter by lazy { moshi.adapter(ShikimoriAnimeResponse::class.java) }

    /** Возвращает базовый URL ответившего зеркала и распарсенный ответ либо null при неудаче. */
    suspend fun getAnime(id: String): Pair<String, ShikimoriAnimeResponse>? = withContext(Dispatchers.IO) {
        val path = id.trim().trim('/')
        if (path.isEmpty()) return@withContext null
        for (base in BASE_URLS) {
            try {
                val request = Request.Builder()
                    .url("$base/api/animes/$path")
                    .header("User-Agent", userAgent())
                    .header("Accept", "application/json")
                    .build()
                val response = clientWrapper.get().newCall(request).await()
                response.use { res ->
                    if (res.isSuccessful) {
                        val parsed = adapter.fromJson(res.body.string())
                        if (parsed != null) {
                            return@withContext base to parsed
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // пробуем следующее зеркало
            }
        }
        null
    }

    private fun userAgent(): String {
        return "${buildConfig.applicationName}/${buildConfig.versionName} " +
            "(Android; +https://github.com/4isper/AnilibriaAppFork)"
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response)
            }

            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }
        })
    }
}
