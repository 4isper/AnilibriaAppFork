package ru.radiationx.data.kodik

import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikStreamException
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.mapper.toQualityInfo
import ru.radiationx.data.entity.mapper.urlForPlayerQuality

class KodikStreamResolverTest {

    private val pageUrl = "https://kodikplayer.com/seria/169378/039e39eb7467c01cc8d9b4647bb1d3ab/720p"
    private val scriptPath = "/assets/js/app.player_single.deadbeef.js"

    private val pageHtml = """
        <!doctype html>
        <html><head>
        <script>var x = 1;</script>
        <script type="text/javascript" src="$scriptPath"></script>
        <script src="/adsbygoogle.js"></script>
        <script>
            var urlParams = '{"d":"kodikplayer.com","d_sign":"D_SIGN:2612230118","pd":"kodikplayer.com","pd_sign":"PD_SIGN:2612230118","ref":"","ref_sign":"REF_SIGN:2612230118","min_age":16,"first_url":false}';
        </script>
        <script>
            var vInfo = {};
            vInfo.type = 'seria';
            vInfo.hash = '039e39eb7467c01cc8d9b4647bb1d3ab';
            vInfo.id = '169378';
        </script>
        </head></html>
    """.trimIndent()

    private val scriptJs =
        """!function(){var t=atob("aGVsbG8=");$.ajax({type:"POST",url:atob("L2Z0b3I="),cache:!1,dataType:"json",data:e})}();"""

    private val plain360 = "//cloud2.solodcdn.com/useruploads/uuid-a/hash360:2026122201/360.mp4:hls:manifest.m3u8"
    private val plain480 = "//cloud2.solodcdn.com/useruploads/uuid-a/hash480:2026122201/480.mp4:hls:manifest.m3u8"
    private val plain720 = "//cloud2.solodcdn.com/useruploads/uuid-a/hash720:2026122201/720.mp4:hls:manifest.m3u8"

    private fun obfuscate(plain: String, shift: Int): String {
        val encoded = plain.encodeUtf8().base64()
        return KodikLinkDecoder.rotate(encoded, (26 - shift) % 26)
    }

    private fun linksJson(
        src360: String,
        src480: String,
        src720: String,
    ): String = """
        {"advert_script":"","domain":"kodikplayer.com","default":360,"links":{
          "360":[{"src":"$src360","type":"application/x-mpegURL"}],
          "480":[{"src":"$src480","type":"application/x-mpegURL"}],
          "720":[{"src":"$src720","type":"application/x-mpegURL"}]
        }}
    """.trimIndent()

    private val buildConfig = object : SharedBuildConfig {
        override val applicationName: String = "TestApp"
        override val applicationId: String = "test.app"
        override val versionName: String = "1.0"
        override val versionCode: Int = 1
        override val buildDate: String = "today"
        override val debug: Boolean = true
    }

    private class FakeServer(
        private val pageUrl: String,
        private val scriptUrl: String,
        var pageBody: String,
        var scriptBody: String,
        var linksBody: String,
    ) {
        val requests = mutableListOf<Request>()
        var overrideStatus: ((Request) -> Int)? = null

        val client: OkHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                requests += request
                val forcedCode = overrideStatus?.invoke(request)
                val body = when {
                    forcedCode != null -> ""
                    request.url.toString() == pageUrl -> pageBody
                    request.url.toString() == scriptUrl -> scriptBody
                    request.url.encodedPath == "/ftor" && request.method == "POST" -> linksBody
                    else -> null
                }
                val code = forcedCode ?: if (body != null) 200 else 404
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Error")
                    .body((body ?: "not found").toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()
    }

    private fun fakeServer(
        linksBody: String = linksJson(
            src360 = obfuscate(plain360, 0),
            src480 = obfuscate(plain480, 7),
            src720 = obfuscate(plain720, 13),
        ),
        pageBody: String = pageHtml,
        scriptBody: String = scriptJs,
    ) = FakeServer(
        pageUrl = pageUrl,
        scriptUrl = "https://kodikplayer.com$scriptPath",
        pageBody = pageBody,
        scriptBody = scriptBody,
        linksBody = linksBody,
    )

    private fun resolver(server: FakeServer) = KodikStreamResolver(
        client = server.client,
        moshi = Moshi.Builder().build(),
        buildConfig = buildConfig,
    )

    @Test
    fun `resolves embed page to direct hls links for all qualities`() = runBlocking {
        val server = fakeServer()
        val stream = resolver(server).resolve(pageUrl)

        assertEquals(listOf(360, 480, 720), stream.qualities.keys.toList())
        assertEquals(720, stream.maxQuality)
        assertEquals("https://cloud2.solodcdn.com/useruploads/uuid-a/hash360:2026122201/360.mp4:hls:manifest.m3u8", stream.qualities[360])
        assertEquals("https://cloud2.solodcdn.com/useruploads/uuid-a/hash480:2026122201/480.mp4:hls:manifest.m3u8", stream.qualities[480])
        assertEquals("https://cloud2.solodcdn.com/useruploads/uuid-a/hash720:2026122201/720.mp4:hls:manifest.m3u8", stream.qualities[720])

        assertEquals(3, server.requests.size)
        val pageRequest = server.requests[0]
        assertEquals("GET", pageRequest.method)
        assertEquals(pageUrl, pageRequest.url.toString())
        assertTrue(pageRequest.header("User-Agent")!!.contains("TestApp/1.0"))

        val scriptRequest = server.requests[1]
        assertEquals("https://kodikplayer.com$scriptPath", scriptRequest.url.toString())
        assertEquals(pageUrl, scriptRequest.header("Referer"))

        val post = server.requests[2]
        assertEquals("POST", post.method)
        assertEquals("https://kodikplayer.com/ftor", post.url.toString())
        assertEquals(pageUrl, post.header("Referer"))
        val form = post.body as FormBody
        val fields = (0 until form.size).associate { form.name(it) to form.value(it) }
        assertEquals(
            mapOf(
                "hash" to "039e39eb7467c01cc8d9b4647bb1d3ab",
                "id" to "169378",
                "type" to "seria",
                "d" to "kodikplayer.com",
                "d_sign" to "D_SIGN:2612230118",
                "pd" to "kodikplayer.com",
                "pd_sign" to "PD_SIGN:2612230118",
                "ref" to "",
                "ref_sign" to "REF_SIGN:2612230118",
                "bad_user" to "true",
                "cdn_is_working" to "true",
            ),
            fields,
        )
    }

    @Test
    fun `accepts protocol relative embed links and already clear stream links`() = runBlocking {
        val server = fakeServer(
            linksBody = linksJson(
                src360 = "https://cdn.example.com/360.mp4:hls:manifest.m3u8",
                src480 = "//cdn.example.com/480.mp4:hls:manifest.m3u8",
                src720 = "broken-not-base64!",
            )
        )
        val stream = resolver(server).resolve("//kodikplayer.com/seria/169378/039e39eb7467c01cc8d9b4647bb1d3ab/720p")
        assertEquals(
            mapOf(
                360 to "https://cdn.example.com/360.mp4:hls:manifest.m3u8",
                480 to "https://cdn.example.com/480.mp4:hls:manifest.m3u8",
            ),
            stream.qualities,
        )
    }

    @Test
    fun `fails with readable message when page is not a kodik player page`() = runBlocking {
        val server = fakeServer(pageBody = "<html><body>no player here</body></html>")
        try {
            resolver(server).resolve(pageUrl)
            fail("Expected KodikStreamException")
        } catch (e: KodikStreamException) {
            assertEquals("Не удалось разобрать страницу плеера Kodik", e.message)
        }
    }

    @Test
    fun `fails when script endpoint cannot be determined`() = runBlocking {
        val server = fakeServer(scriptBody = "var nothing = 1;")
        try {
            resolver(server).resolve(pageUrl)
            fail("Expected KodikStreamException")
        } catch (e: KodikStreamException) {
            assertEquals("Не удалось определить endpoint плеера Kodik", e.message)
        }
    }

    @Test
    fun `fails when kodik returns empty links`() = runBlocking {
        val server = fakeServer(linksBody = """{"links":{}}""")
        try {
            resolver(server).resolve(pageUrl)
            fail("Expected KodikStreamException")
        } catch (e: KodikStreamException) {
            assertEquals("Kodik не вернул доступные потоки", e.message)
        }
    }

    @Test
    fun `fails with http status when server rejects request`() = runBlocking {
        val server = fakeServer()
        server.overrideStatus = { 403 }
        try {
            resolver(server).resolve(pageUrl)
            fail("Expected KodikStreamException")
        } catch (e: KodikStreamException) {
            assertEquals("Плеер Kodik ответил ошибкой 403", e.message)
        }
    }

    @Test
    fun `decoder handles rotations and rejects garbage`() {
        val plain = "//cloud3.solodcdn.com/useruploads/uuid/hash:2026122201/720.mp4:hls:manifest.m3u8"
        for (shift in 0..25) {
            assertEquals(plain, KodikLinkDecoder.decode(obfuscate(plain, shift)))
        }
        assertNull(KodikLinkDecoder.decode("!!!!"))
        assertNull(KodikLinkDecoder.decode("aGVsbG8gd29ybGQ="))
    }

    @Test
    fun `maps kodik streams to player quality slots`() {
        val full = KodikStream(
            mapOf(360 to "u360", 480 to "u480", 720 to "u720", 1080 to "u1080")
        ).toQualityInfo()
        assertEquals("u480", full.urlSd)
        assertEquals("u720", full.urlHd)
        assertEquals("u1080", full.urlFullHd)
        assertEquals(setOf(PlayerQuality.SD, PlayerQuality.HD, PlayerQuality.FULLHD), full.available)

        // только 720 — играет в любом качестве (QualityInfo подбирает ближайшее)
        val only720 = KodikStream(mapOf(720 to "u720")).toQualityInfo()
        assertEquals("u720", only720.urlSd)
        assertNull(only720.urlHd)
        assertNull(only720.urlFullHd)
        assertEquals("u720", only720.getSafeUrlFor(PlayerQuality.SD))
        assertEquals("u720", only720.getSafeUrlFor(PlayerQuality.HD))
        assertEquals("u720", only720.getSafeUrlFor(PlayerQuality.FULLHD))

        // 480 + 1080 без 720
        val mix = KodikStream(mapOf(480 to "u480", 360 to "u360", 1080 to "u1080")).toQualityInfo()
        assertEquals("u480", mix.urlSd)
        assertNull(mix.urlHd)
        assertEquals("u1080", mix.urlFullHd)
        assertEquals("u480", mix.getSafeUrlFor(PlayerQuality.HD))
        assertEquals("u1080", mix.getSafeUrlFor(PlayerQuality.FULLHD))
    }

    @Test
    fun `picks download stream url for preferred player quality`() {
        val full = KodikStream(mapOf(360 to "u360", 480 to "u480", 720 to "u720", 1080 to "u1080"))
        assertEquals("u480", full.urlForPlayerQuality(PlayerQuality.SD))
        assertEquals("u720", full.urlForPlayerQuality(PlayerQuality.HD))
        assertEquals("u1080", full.urlForPlayerQuality(PlayerQuality.FULLHD))

        val only360 = KodikStream(mapOf(360 to "u360"))
        assertEquals("u360", only360.urlForPlayerQuality(PlayerQuality.SD))
        assertEquals("u360", only360.urlForPlayerQuality(PlayerQuality.HD))
        assertEquals("u360", only360.urlForPlayerQuality(PlayerQuality.FULLHD))

        val mix = KodikStream(mapOf(480 to "u480", 1080 to "u1080"))
        assertEquals("u480", mix.urlForPlayerQuality(PlayerQuality.SD))
        assertEquals("u480", mix.urlForPlayerQuality(PlayerQuality.HD))
        assertEquals("u1080", mix.urlForPlayerQuality(PlayerQuality.FULLHD))

        assertNull(KodikStream(emptyMap()).urlForPlayerQuality(PlayerQuality.HD))
    }

    @Test
    fun `builds deterministic pseudo ids for kodik downloads`() {
        val releaseA = KodikPlayIds.detailReleaseId("13759")
        val releaseB = KodikPlayIds.detailReleaseId("13759")
        val releaseC = KodikPlayIds.detailReleaseId("5114")
        assertEquals(releaseA, releaseB)
        assertTrue(releaseA.id != KodikPlayIds.STANDALONE_RELEASE_ID)
        assertTrue(releaseA.id != releaseC.id)
        assertTrue(releaseA.id != 0)
        // не пересекается с реальными положительными id AniLiberty
        assertTrue(releaseA.id < 0)

        val link = "https://kodikplayer.com/seria/169378/039e39eb/720p"
        val otherLink = "https://kodikplayer.com/seria/169379/039e39eb/720p"
        val ep1 = KodikPlayIds.episodeId(link, releaseA)
        val ep2 = KodikPlayIds.episodeId(link, releaseA)
        assertEquals(ep1, ep2)
        assertTrue(ep1.id.startsWith("kodik:"))
        assertEquals(releaseA, ep1.releaseId)
        assertTrue(ep1 != KodikPlayIds.episodeId(otherLink, releaseA))
        assertTrue(ep1 != KodikPlayIds.episodeId(link, releaseC))
        assertTrue(KodikPlayIds.episodeId(link, ReleaseId(KodikPlayIds.STANDALONE_RELEASE_ID)) != ep1)
    }
}
