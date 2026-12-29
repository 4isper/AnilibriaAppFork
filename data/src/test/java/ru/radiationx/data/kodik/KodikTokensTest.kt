package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.datasource.remote.NetworkResponse
import java.io.IOException

class KodikTokensTest {

    private class FakeClient : IClient {
        var calls = 0
        var handler: suspend (String) -> String = { "" }

        override suspend fun get(url: String, args: Map<String, String>): String {
            calls++
            return handler(url)
        }

        override suspend fun post(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun put(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun delete(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun getFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun postFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun putFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun deleteFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun getRaw(url: String, args: Map<String, String>): Response = error("unused")
        override suspend fun postRaw(url: String, args: Map<String, String>): Response = error("unused")
    }

    private val moshi = Moshi.Builder().build()

    @Test
    fun `encrypts and decrypts tokens like AnimeParsers tokens json`() {
        val token = "0123456789abcdef0123456789abcdef"
        val encrypted = KodikTokenCipher.encrypt(token)
        assertEquals(token, KodikTokenCipher.decrypt(encrypted))

        // Реальный зашифрованный stable-токен из kdk_tokns/tokens.json
        assertEquals(
            "56a768d08f43091901c44b54fe970049",
            KodikTokenCipher.decrypt("==QO0ADM3kTZmRTNiRDNjFDM==QOxkDMzQjZ4ADZ4YzNhZTN"),
        )
    }

    @Test
    fun `returns null for malformed encrypted values`() {
        assertNull(KodikTokenCipher.decrypt(""))
        assertNull(KodikTokenCipher.decrypt("short"))
        assertNull(KodikTokenCipher.decrypt("not-base64-not-base64"))
        assertNull(KodikTokenCipher.decrypt("!!!!!!!!@@@@@@@@"))
    }

    @Test
    fun `source builds candidates from defaults then decrypted remote tokens`() = runBlocking {
        val remoteA = "a".repeat(32)
        val remoteB = "b".repeat(32)
        val remoteC = "c".repeat(32)
        val remoteDead = "d".repeat(32)
        val json = """
            {
              "stable": [
                {"tokn": "${KodikTokenCipher.encrypt(remoteA)}", "last_checked": "2026-04-26"},
                {"tokn": "broken"}
              ],
              "unstable": [{"tokn": "${KodikTokenCipher.encrypt(remoteB)}"}],
              "legacy": [{"tokn": "${KodikTokenCipher.encrypt(remoteC)}"}],
              "dead": [{"tokn": "${KodikTokenCipher.encrypt(remoteDead)}"}]
            }
        """.trimIndent()
        val client = FakeClient()
        client.handler = { url ->
            assertEquals(KodikDefaults.TOKENS_URL, url)
            json
        }
        val source = KodikTokenSource(
            defaultTokens = listOf("default-1", remoteA),
            client = client,
            moshi = moshi,
        )

        assertEquals(listOf("default-1", remoteA), source.defaults())
        val candidates = source.candidateTokens(exclude = "default-1")
        assertEquals(listOf(remoteA, remoteB, remoteC), candidates)

        // Повторный вызов не ходит в сеть повторно
        source.candidateTokens(exclude = remoteA)
        assertEquals(1, client.calls)
    }

    @Test
    fun `source falls back to defaults when remote list is unavailable`() = runBlocking {
        val client = FakeClient()
        client.handler = { throw IOException("offline") }
        val source = KodikTokenSource(
            defaultTokens = listOf("default-1", "default-2"),
            client = client,
            moshi = moshi,
        )
        assertEquals(listOf("default-2"), source.candidateTokens(exclude = "default-1"))
        assertTrue(source.remoteTokens().isEmpty())
    }
}
