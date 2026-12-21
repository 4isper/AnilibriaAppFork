package ru.radiationx.data.kodik

import kotlinx.coroutines.CancellationException
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.entity.response.kodik.KodikTokensResponse

/**
 * Публичные токены Kodik из списка github.com/YaNesyTortiK/AnimeParsers
 * (`kdk_tokns/tokens.json`): stable, затем unstable. Используются по умолчанию,
 * пока пользователь не задал свой токен в настройках.
 */
object KodikDefaults {
    val TOKENS: List<String> = listOf(
        "56a768d08f43091901c44b54fe970049",
        "41dd95f84c21719b09d6c71182237a25",
        "77b567ec164db6ca9162d2f3dc4948c3",
    )

    const val TOKENS_URL =
        "https://raw.githubusercontent.com/YaNesyTortiK/AnimeParsers/main/kdk_tokns/tokens.json"
}

/**
 * Шифрование токенов из tokens.json: первая и вторая половины токена
 * кодируются в base64, затем переворачиваются и склеиваются как p2 + p1.
 */
object KodikTokenCipher {

    fun decrypt(encrypted: String): String? {
        val value = encrypted.trim()
        if (value.length < 8 || value.length % 2 != 0) return null
        val half = value.length / 2
        val first = value.substring(0, half).reversed().decodeBase64() ?: return null
        val second = value.substring(half).reversed().decodeBase64() ?: return null
        val plain = (second.toByteArray() + first.toByteArray()).toByteString().utf8()
        if (plain.isBlank()) return null
        val printable = plain.all { it.code in 33..126 }
        return plain.takeIf { printable }
    }

    fun encrypt(token: String): String {
        val half = token.length / 2
        val first = token.substring(0, half).encodeUtf8().base64()
        val second = token.substring(half).encodeUtf8().base64()
        return second.reversed() + first.reversed()
    }
}

/**
 * Источник запасных токенов: встроенные значения + расшифрованный список
 * из публичного репозитория AnimeParsers (кэшируется в памяти).
 */
class KodikTokenSource constructor(
    private val defaultTokens: List<String>,
    private val client: IClient,
    private val moshi: com.squareup.moshi.Moshi,
) {

    private val adapter by lazy { moshi.adapter(KodikTokensResponse::class.java) }

    @Volatile
    private var remoteCache: List<String>? = null

    fun defaults(): List<String> = defaultTokens

    /** Кандидаты на замену нерабочего токена: встроенные, затем токены из tokens.json. */
    suspend fun candidateTokens(exclude: String): List<String> {
        val result = linkedSetOf<String>()
        defaultTokens.forEach { token ->
            val trimmed = token.trim()
            if (trimmed.isNotEmpty() && trimmed != exclude) result.add(trimmed)
        }
        remoteTokens().forEach { token ->
            if (token != exclude) result.add(token)
        }
        return result.toList()
    }

    suspend fun remoteTokens(): List<String> {
        remoteCache?.let { return it }
        val body = try {
            client.get(KodikDefaults.TOKENS_URL, emptyMap())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
        val parsed = runCatching { adapter.fromJson(body) }.getOrNull() ?: return emptyList()
        val entries = buildList {
            addAll(parsed.stable.orEmpty())
            addAll(parsed.unstable.orEmpty())
            addAll(parsed.legacy.orEmpty())
        }
        val decrypted = entries
            .mapNotNull { entry -> entry.tokn?.let(KodikTokenCipher::decrypt) }
            .filter { it.isNotBlank() }
            .distinct()
        if (decrypted.isNotEmpty()) {
            remoteCache = decrypted
        }
        return decrypted
    }
}
