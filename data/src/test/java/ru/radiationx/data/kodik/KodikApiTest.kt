package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.datasource.remote.NetworkResponse
import ru.radiationx.data.datasource.remote.api.KodikApi
import ru.radiationx.data.entity.domain.kodik.KodikApiException
import ru.radiationx.data.entity.response.kodik.KodikSeasonsAdapter
import ru.radiationx.data.system.HttpException
import java.io.IOException

class KodikApiTest {

    private class FakeClient : IClient {
        val calls = mutableListOf<Pair<String, Map<String, String>>>()
        var handler: suspend (String, Map<String, String>) -> String = { _, _ -> "" }

        override suspend fun get(url: String, args: Map<String, String>): String {
            calls.add(url to args)
            return handler(url, args)
        }

        override suspend fun put(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun delete(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun post(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun getFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun postFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun putFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun deleteFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun getRaw(url: String, args: Map<String, String>): Response = error("unused")
        override suspend fun postRaw(url: String, args: Map<String, String>): Response = error("unused")
    }

    private val moshi = Moshi.Builder().add(KodikSeasonsAdapter()).build()
    private val okBody = """{"total":1,"results":[{"id":"serial-1","type":"anime-serial","link":"//kodik.info/serial/1/h/720p","title":"Тайтл"}]}"""

    @Test
    fun `falls back to second mirror on network error and passes token`() = runBlocking {
        val client = FakeClient()
        client.handler = { url, _ ->
            if (url.contains("kodik-api.com")) throw IOException("no route")
            okBody
        }
        val api = KodikApi(client, moshi)
        val response = api.search("secret-token", mapOf("title" to "Naruto"))

        assertEquals(2, client.calls.size)
        assertEquals("https://kodik-api.com/search", client.calls[0].first)
        assertEquals("https://kodikapi.com/search", client.calls[1].first)
        assertEquals("secret-token", client.calls[1].second["token"])
        assertEquals("Naruto", client.calls[1].second["title"])
        assertEquals("Тайтл", response.results?.single()?.title)
    }

    @Test
    fun `does not retry other mirrors on api error and throws readable message`() = runBlocking {
        val client = FakeClient()
        client.handler = { _, _ -> """{"error":"Отсутствует или неверный токен"}""" }
        val api = KodikApi(client, moshi)
        try {
            api.search("bad", emptyMap())
            fail("Expected KodikApiException")
        } catch (e: KodikApiException) {
            assertEquals("Отсутствует или неверный токен", e.message)
        }
        assertEquals(1, client.calls.size)
    }

    @Test
    fun `extracts error message from http error body`() = runBlocking {
        val client = FakeClient()
        client.handler = { _, _ ->
            val response = Response.Builder()
                .request(Request.Builder().url("https://kodik-api.com/list").build())
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .body("""{"error":"Неверный токен"}""".toResponseBody("application/json".toMediaType()))
                .build()
            throw HttpException(401, "Unauthorized", response)
        }
        val api = KodikApi(client, moshi)
        try {
            api.list("bad", emptyMap())
            fail("Expected KodikApiException")
        } catch (e: KodikApiException) {
            assertEquals("Неверный токен", e.message)
        }
        assertEquals(1, client.calls.size)
    }

    @Test
    fun `requests next page url directly`() = runBlocking {
        val client = FakeClient()
        client.handler = { _, _ -> okBody }
        val api = KodikApi(client, moshi)
        val nextUrl = "https://kodik-api.com/search?token=secret-token&next_page=2"
        api.search("secret-token", mapOf("title" to "Naruto"), nextPage = nextUrl)

        assertEquals(1, client.calls.size)
        assertEquals(nextUrl, client.calls[0].first)
        assertTrue(client.calls[0].second.isEmpty())

        val clientWithoutToken = FakeClient()
        clientWithoutToken.handler = { _, _ -> okBody }
        KodikApi(clientWithoutToken, moshi).search(
            "secret-token",
            emptyMap(),
            nextPage = "https://kodikapi.com/search?next_page=2",
        )
        assertEquals(mapOf("token" to "secret-token"), clientWithoutToken.calls[0].second)
    }

    @Test
    fun `throws when all mirrors are unreachable`() = runBlocking {
        val client = FakeClient()
        client.handler = { _, _ -> throw IOException("offline") }
        val api = KodikApi(client, moshi)
        try {
            api.search("token", emptyMap())
            fail("Expected KodikApiException")
        } catch (e: KodikApiException) {
            assertEquals("offline", e.message)
        }
        assertEquals(2, client.calls.size)
    }
}
