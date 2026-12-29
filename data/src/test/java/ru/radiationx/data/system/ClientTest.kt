package ru.radiationx.data.system

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.radiationx.data.SharedBuildConfig
import javax.inject.Provider

class ClientTest {

    private var lastRequest: Request? = null

    private fun client(debug: Boolean, status: Int = 200, body: String = "ok"): Client {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                lastRequest = request
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(status)
                    .message(if (status == 200) "OK" else "Error")
                    .header("Remote-Address", "1.2.3.4")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val config = mockk<SharedBuildConfig>(relaxed = true)
        every { config.debug } returns debug
        return Client(ClientWrapper(Provider { okHttp }), config)
    }

    @Test
    fun `get always sends args as query parameters and parses network response`() = runBlocking {
        val client = client(debug = false)
        val response = client.getFull("https://api.example/release", mapOf("id" to "42", "q" to "test"))

        assertEquals("https://api.example/release?id=42&q=test", lastRequest?.url.toString())
        assertEquals("GET", lastRequest?.method)
        assertEquals(200, response.code)
        assertEquals("OK", response.message)
        assertEquals("1.2.3.4", response.hostIp)
        assertEquals("ok", response.body)
        assertEquals("https://api.example/release?id=42&q=test", response.url)
        assertEquals("https://api.example/release?id=42&q=test", response.redirect)
    }

    @Test
    fun `post sends args as form body in release and query plus body in debug`() = runBlocking {
        val release = client(debug = false)
        release.post("https://api.example/login", mapOf("a" to "1", "b" to "2"))
        assertEquals("https://api.example/login", lastRequest?.url.toString())
        val releaseForm = lastRequest!!.body as FormBody
        assertEquals(setOf("a", "b"), (0 until releaseForm.size).map { releaseForm.name(it) }.toSet())
        assertEquals("1", releaseForm.value(0))
        assertEquals("2", releaseForm.value(1))

        val debug = client(debug = true)
        debug.post("https://api.example/login", mapOf("a" to "1", "b" to "2"))
        val url = lastRequest!!.url.toString()
        assertTrue(url, url.contains("a=1") && url.contains("b=2"))
        val debugForm = lastRequest!!.body as FormBody
        assertEquals(setOf("a", "b"), (0 until debugForm.size).map { debugForm.name(it) }.toSet())
    }

    @Test
    fun `put and delete use appropriate methods`() = runBlocking {
        val client = client(debug = true)
        client.put("https://api.example/item", mapOf("x" to "y"))
        assertEquals("PUT", lastRequest?.method)
        assertTrue(lastRequest!!.body is FormBody)

        client.delete("https://api.example/item", mapOf("id" to "5"))
        assertEquals("DELETE", lastRequest?.method)
        assertTrue(lastRequest!!.url.toString().contains("id=5"))
    }

    @Test
    fun `http error throws HttpException with code and body`() = runBlocking {
        val client = client(debug = true, status = 404, body = """{"error":"not found"}""")
        try {
            client.get("https://api.example/missing", emptyMap())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(404, e.code)
            assertEquals("""{"error":"not found"}""", e.response.body.string())
        }
    }

    @Test
    fun `invalid url fails fast`() = runBlocking {
        val client = client(debug = true)
        try {
            client.get("not a url", emptyMap())
            fail("expected exception")
        } catch (e: Exception) {
            assertTrue(e.message.orEmpty().contains("URL incorrect"))
        }
    }
}
