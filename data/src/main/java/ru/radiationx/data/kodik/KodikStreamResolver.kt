package ru.radiationx.data.kodik

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.ByteString.Companion.decodeBase64
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikStreamException
import ru.radiationx.data.entity.response.kodik.KodikPlayerLinksResponse
import ru.radiationx.data.entity.response.kodik.KodikUrlParams
import java.io.IOException
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Превращает embed-ссылку плеера Kodik в прямые HLS-потоки по качествам.
 *
 * Схема получения потока:
 * 1. GET страницы плеера (`kodikplayer.com/seria|serial|video/...`) — из HTML берутся
 *    `urlParams` (d/d_sign/pd/pd_sign/ref_sign), `vInfo` (type/hash/id) и путь скрипта плеера.
 * 2. GET скрипта плеера — в нём находится endpoint для POST (в `$.ajax`, URL зашит через `atob`).
 * 3. POST формы (`hash`, `id`, `type`, подписи) на этот endpoint — в ответе `links` с ссылками
 *    на `*.mp4:hls:manifest.m3u8`, закодированными Caesar-сдвигом + base64.
 *
 * Результат кэшируется репозиторием на короткий TTL (подписанные ссылки живут часами).
 */
class KodikStreamResolver constructor(
    private val client: OkHttpClient,
    moshi: Moshi,
    private val buildConfig: SharedBuildConfig,
) {

    private val urlParamsAdapter by lazy { moshi.adapter(KodikUrlParams::class.java) }
    private val linksAdapter by lazy { moshi.adapter(KodikPlayerLinksResponse::class.java) }
    private val postPaths = ConcurrentHashMap<String, String>()

    suspend fun resolve(embedLink: String): KodikStream {
        val pageUrl = normalizeKodikPageUrl(embedLink)
            ?: throw KodikStreamException("Некорректная ссылка Kodik")
        val origin = originOf(pageUrl)
        val html = httpGet(pageUrl)
        Timber.d("KodikStream: page fetched, len=%d", html.length)
        val page = KodikPageParser.parse(html, urlParamsAdapter)
            ?: throw KodikStreamException("Не удалось разобрать страницу плеера Kodik")
        Timber.d("KodikStream: page parsed type=%s id=%s script=%s", page.videoType, page.videoId, page.scriptUrl)
        val scriptUrl = KodikPageParser.resolveUrl(origin, page.scriptUrl)
        val postPath = obtainPostPath(scriptUrl, pageUrl)
        Timber.d("KodikStream: post path=%s", postPath)

        val form = FormBody.Builder()
            .add("hash", page.videoHash)
            .add("id", page.videoId)
            .add("type", page.videoType)
            .add("d", page.urlParams.d.orEmpty())
            .add("d_sign", page.urlParams.dSign.orEmpty())
            .add("pd", page.urlParams.pd.orEmpty())
            .add("pd_sign", page.urlParams.pdSign.orEmpty())
            .add("ref", "")
            .add("ref_sign", page.urlParams.refSign.orEmpty())
            .add("bad_user", "true")
            .add("cdn_is_working", "true")
            .build()

        val body = try {
            httpPost(origin + postPath, form, pageUrl)
        } catch (e: KodikStreamException) {
            // endpoint в скрипте мог смениться — перечитаем скрипт при следующей попытке
            postPaths.remove(scriptUrl)
            throw e
        }
        Timber.d("KodikStream: links response len=%d", body.length)
        val parsed = runCatching { linksAdapter.fromJson(body) }.getOrNull()
            ?: throw KodikStreamException("Kodik вернул некорректный ответ плеера")

        val qualities = sortedMapOf<Int, String>()
        parsed.links.orEmpty().forEach { (qualityKey, links) ->
            val quality = qualityKey.toIntOrNull() ?: return@forEach
            val rawSrc = links.firstOrNull()?.src?.takeIf { it.isNotBlank() } ?: return@forEach
            val decoded = KodikLinkDecoder.decode(rawSrc) ?: return@forEach
            val streamUrl = normalizeKodikStreamUrl(decoded) ?: return@forEach
            qualities[quality] = streamUrl
        }
        if (qualities.isEmpty()) {
            throw KodikStreamException("Kodik не вернул доступные потоки")
        }
        Timber.d("KodikStream: resolved qualities=%s", qualities.keys)
        return KodikStream(qualities)
    }

    private suspend fun obtainPostPath(scriptUrl: String, referer: String): String {
        postPaths[scriptUrl]?.let { return it }
        val js = httpGet(scriptUrl, referer)
        val path = KodikScriptParser.parsePostPath(js)
            ?: throw KodikStreamException("Не удалось определить endpoint плеера Kodik")
        postPaths[scriptUrl] = path
        return path
    }

    private suspend fun httpGet(url: String, referer: String? = null): String {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent())
            .header("Accept-Language", ACCEPT_LANGUAGE)
        if (referer != null) {
            builder.header("Referer", referer)
        }
        return execute(builder.build())
    }

    private suspend fun httpPost(url: String, body: FormBody, referer: String): String {
        val request = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", userAgent())
            .header("Referer", referer)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        return execute(request)
    }

    private suspend fun execute(request: Request): String {
        val response = try {
            client.newCall(request).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw KodikStreamException("Нет соединения с плеером Kodik")
        }
        response.use { res ->
            val body = res.body.string()
            if (!res.isSuccessful) {
                throw KodikStreamException("Плеер Kodik ответил ошибкой ${res.code}")
            }
            return body
        }
    }

    private fun userAgent(): String {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 " +
            "${buildConfig.applicationName}/${buildConfig.versionName}"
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

    companion object {
        private const val ACCEPT_LANGUAGE = "ru-RU,ru;q=0.9,en;q=0.8"
    }
}

internal data class KodikPlayerPage(
    val urlParams: KodikUrlParams,
    val videoType: String,
    val videoHash: String,
    val videoId: String,
    val scriptUrl: String,
)

/** Разбор HTML страницы плеера Kodik. */
internal object KodikPageParser {

    private val URL_PARAMS_REGEX = Regex(
        """urlParams\s*=\s*'\s*(\{.*?\})\s*'\s*;""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val V_INFO_REGEX = Regex("""vInfo\.(\w+)\s*=\s*['"]([^'"]*)['"]""")
    private val SCRIPT_SRC_REGEX = Regex("""<script[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    fun parse(html: String, urlParamsAdapter: JsonAdapter<KodikUrlParams>): KodikPlayerPage? {
        val rawParams = URL_PARAMS_REGEX.find(html)?.groupValues?.getOrNull(1) ?: return null
        val params = runCatching { urlParamsAdapter.fromJson(rawParams) }.getOrNull() ?: return null
        if (params.dSign.isNullOrBlank() || params.pdSign.isNullOrBlank() || params.refSign.isNullOrBlank()) {
            return null
        }
        val info = linkedMapOf<String, String>()
        V_INFO_REGEX.findAll(html).forEach { match ->
            info[match.groupValues[1]] = match.groupValues[2]
        }
        val videoType = info["type"]?.takeIf { it.isNotBlank() } ?: return null
        val videoHash = info["hash"]?.takeIf { it.isNotBlank() } ?: return null
        val videoId = info["id"]?.takeIf { it.isNotBlank() } ?: return null
        val scripts = SCRIPT_SRC_REGEX.findAll(html).map { it.groupValues[1] }.toList()
        val scriptUrl = scripts.firstOrNull { it.contains("/assets/js/app.") }
            ?: scripts.firstOrNull { it.contains("/assets/js/") && it.endsWith(".js") }
            ?: return null
        return KodikPlayerPage(
            urlParams = params,
            videoType = videoType,
            videoHash = videoHash,
            videoId = videoId,
            scriptUrl = scriptUrl,
        )
    }

    fun resolveUrl(origin: String, raw: String): String {
        val value = raw.trim()
        return when {
            value.startsWith("http://") || value.startsWith("https://") -> value
            value.startsWith("//") -> "https:$value"
            value.startsWith("/") -> origin + value
            else -> "$origin/$value"
        }
    }
}

/** Достаёт путь POST-endpoint'а из минифицированного скрипта плеера Kodik. */
internal object KodikScriptParser {

    private val AJAX_URL_ATOB_REGEX = Regex(
        """\$\s*\.ajax\s*\(\s*\{[^{}]{0,300}?url\s*:\s*atob\(\s*["']([^"']+)["']\s*\)""",
    )
    private val AJAX_URL_PLAIN_REGEX = Regex(
        """\$\s*\.ajax\s*\(\s*\{[^{}]{0,300}?url\s*:\s*["']([^"']+)["']""",
    )

    fun parsePostPath(js: String): String? {
        val encoded = AJAX_URL_ATOB_REGEX.find(js)?.groupValues?.getOrNull(1)
        if (encoded != null) {
            val decoded = decodeBase64Text(encoded)
            if (!decoded.isNullOrEmpty() && decoded.startsWith("/")) return decoded
        }
        AJAX_URL_PLAIN_REGEX.find(js)?.groupValues?.getOrNull(1)
            ?.takeIf { it.startsWith("/") }
            ?.let { return it }

        // Фолбэк как в AnimeParsers: фрагмент между "$.ajax" и "cache:!1" (это atob("..."))
        val ajaxIndex = js.indexOf("$.ajax")
        val cacheIndex = js.indexOf("cache:!1", startIndex = if (ajaxIndex >= 0) ajaxIndex else 0)
        if (ajaxIndex >= 0 && cacheIndex > ajaxIndex + 30) {
            val fragment = js.substring(ajaxIndex + 30, cacheIndex - 3).trim()
            val decoded = decodeBase64Text(fragment)
            if (!decoded.isNullOrEmpty() && decoded.startsWith("/")) return decoded
        }
        return null
    }

    private fun decodeBase64Text(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        val padded = trimmed + "=".repeat((4 - trimmed.length % 4) % 4)
        return padded.decodeBase64()?.utf8()
    }
}

/**
 * Декодер ссылок из ответа плеера: строка — base64 от ссылки, повёрнутый
 * Caesar-сдвигом по латинскому алфавиту (с сохранением регистра). Сдвиг ищем перебором.
 */
internal object KodikLinkDecoder {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val MARKER = "mp4:hls:manifest"

    @Volatile
    private var knownShift: Int? = null

    fun decode(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (value.contains(MARKER)) return value
        val shiftOrder = buildList {
            knownShift?.let { add(it) }
            for (shift in 0..25) {
                if (shift != knownShift) add(shift)
            }
        }
        for (shift in shiftOrder) {
            val rotated = rotate(value, shift)
            val padded = rotated + "=".repeat((4 - rotated.length % 4) % 4)
            val decoded = padded.decodeBase64()?.utf8() ?: continue
            if (decoded.contains(MARKER)) {
                knownShift = shift
                return decoded
            }
        }
        return null
    }

    internal fun rotate(value: String, shift: Int): String {
        val normalized = ((shift % 26) + 26) % 26
        if (normalized == 0) return value
        val result = StringBuilder(value.length)
        value.forEach { char ->
            val upper = char.uppercaseChar()
            val index = ALPHABET.indexOf(upper)
            if (index >= 0) {
                val shifted = ALPHABET[(index + normalized) % 26]
                result.append(if (char.isLowerCase()) shifted.lowercaseChar() else shifted)
            } else {
                result.append(char)
            }
        }
        return result.toString()
    }
}

internal fun normalizeKodikPageUrl(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    return when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://") -> "https://" + value.removePrefix("http://")
        value.startsWith("https://") -> value
        else -> null
    }
}

internal fun normalizeKodikStreamUrl(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    return when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://") -> "https://" + value.removePrefix("http://")
        value.startsWith("https://") -> value
        else -> null
    }
}

private fun originOf(url: String): String {
    val parsed = url.toHttpUrlOrNull() ?: return "https://kodikplayer.com"
    val defaultPort = HttpUrl.defaultPort(parsed.scheme)
    val portPart = if (parsed.port > 0 && parsed.port != defaultPort) ":${parsed.port}" else ""
    return "${parsed.scheme}://${parsed.host}$portPart"
}
