package ru.radiationx.data.offline

import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.datasource.remote.NetworkResponse
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import java.io.File
import java.nio.file.Files

class OfflineDownloadKodikRefreshTest {

    private class FakeHlsClient(
        private val playlist: String,
    ) : IClient {
        val playlistRequests = mutableListOf<String>()
        val segmentRequests = mutableListOf<String>()

        override suspend fun get(url: String, args: Map<String, String>): String {
            playlistRequests += url
            return playlist
        }

        override suspend fun getRaw(url: String, args: Map<String, String>): Response {
            segmentRequests += url
            val request = Request.Builder().url(url).build()
            val body = ByteArray(1024) { index -> index.toByte() }
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("video/mp2t".toMediaType()))
                .build()
        }

        override suspend fun put(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun delete(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun post(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun getFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun postFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun putFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun deleteFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun postRaw(url: String, args: Map<String, String>): Response = error("unused")
    }

    private val kodikPlaylist = """
        #EXTM3U
        #EXT-X-VERSION:3
        #EXT-X-TARGETDURATION:6
        #EXT-X-PLAYLIST-TYPE:VOD
        #EXTINF:6.000,
        ./720.mp4:hls:seg-1-v1-a1.ts
        #EXTINF:6.000,
        ./720.mp4:hls:seg-2-v1-a1.ts
        #EXT-X-ENDLIST
    """.trimIndent()

    private val moshi = Moshi.Builder().build()

    private fun request(embedLink: String? = "https://kodikplayer.com/seria/1674715/53a35dd/720p") = OfflineDownloadRequest(
        episodeId = EpisodeId("kodik:abcdef", ReleaseId(10289)),
        releaseId = ReleaseId(10289),
        releaseTitle = "Ведьма и любовное зелье",
        releasePoster = "https://static/poster.jpg",
        episodeTitle = "Серия 1",
        quality = PlayerQuality.HD,
        sourceUrl = "https://old.example/useruploads/uuid/hash:2026122100/720.mp4:hls:manifest.m3u8",
        embedLink = embedLink,
        qualityLabel = "720p",
    )

    @Test
    fun `refreshes kodik signed url before download and completes`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-kodik").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val client = FakeHlsClient(kodikPlaylist)
        val refreshedCalls = mutableListOf<Pair<String, PlayerQuality>>()
        val freshUrl = "https://cloud2.solodcdn.com/useruploads/uuid/hash:2026122201/720.mp4:hls:manifest.m3u8"
        val refresher = OfflineStreamRefresher { embedLink, quality ->
            refreshedCalls += embedLink to quality
            freshUrl
        }
        val manager = OfflineDownloadManager(
            client = client,
            storage = storage,
            root = OfflineDownloadsRoot { tempDir },
            streamRefresher = refresher,
        )
        val request = request()
        manager.enqueue(request)

        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }

        assertEquals(listOf(request.embedLink to PlayerQuality.HD), refreshedCalls)
        assertEquals(listOf(freshUrl), client.playlistRequests)
        assertEquals(
            listOf(
                "https://cloud2.solodcdn.com/useruploads/uuid/hash:2026122201/720.mp4:hls:seg-1-v1-a1.ts",
                "https://cloud2.solodcdn.com/useruploads/uuid/hash:2026122201/720.mp4:hls:seg-2-v1-a1.ts",
            ),
            client.segmentRequests,
        )
        assertEquals(100, completed.progress)
        assertEquals(freshUrl, completed.sourceUrl)
        assertEquals(request.embedLink, completed.embedLink)
        assertEquals("720p", completed.qualityLabel)
        assertEquals(2048L, completed.bytesTotal)

        val playlistFile = manager.localPlaylistFile(completed)
        assertNotNull(playlistFile)
        assertTrue(playlistFile!!.exists())
        val localPlaylist = playlistFile.readText()
        assertTrue(localPlaylist.contains("seg_00000.ts"))
        assertTrue(localPlaylist.contains("seg_00001.ts"))
        assertTrue(!localPlaylist.contains("solodcdn.com"))

        // embedLink сохраняется в хранилище для будущих ретраев
        val restored = storage.load().single()
        assertEquals(request.embedLink, restored.embedLink)
        assertEquals("720p", restored.qualityLabel)
        assertEquals(freshUrl, restored.sourceUrl)

        tempDir.deleteRecursively()
    }

    @Test
    fun `falls back to stored url when refresher fails`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-kodik-fallback").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val client = FakeHlsClient(kodikPlaylist)
        val manager = OfflineDownloadManager(
            client = client,
            storage = storage,
            root = OfflineDownloadsRoot { tempDir },
            streamRefresher = OfflineStreamRefresher { _, _ -> null },
        )
        val request = request()
        manager.enqueue(request)

        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }

        assertEquals(listOf(request.sourceUrl), client.playlistRequests)
        assertEquals(request.sourceUrl, completed.sourceUrl)
        assertTrue(completed.embedLink == request.embedLink)
        tempDir.deleteRecursively()
    }

    @Test
    fun `legacy storage records without embed link load with null`() {
        val legacyJson = """
            [{"episodeId":"15","releaseId":10289,"releaseTitle":"R","releasePoster":null,"episodeTitle":"E",
              "quality":"SD","sourceUrl":"https://x/y.m3u8","status":"COMPLETED","progress":100,
              "bytesDownloaded":10,"bytesTotal":10,"error":null,"playlistFile":"10289/15_sd/index.m3u8","createdAt":1}]
        """.trimIndent()
        val storage = MoshiOfflineDownloadStorage(moshi, { legacyJson }, { })
        val loaded = storage.load().single()
        assertEquals("10289/15_sd/index.m3u8", loaded.playlistFile)
        assertNull(loaded.embedLink)
    }

    @Test
    fun `batch kodik request with blank source url resolves stream at queue start`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-kodik-batch").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val client = FakeHlsClient(kodikPlaylist)
        val freshUrl = "https://cloud2.solodcdn.com/useruploads/uuid/hash:2026122201/720.mp4:hls:manifest.m3u8"
        val manager = OfflineDownloadManager(
            client = client,
            storage = storage,
            root = OfflineDownloadsRoot { tempDir },
            streamRefresher = OfflineStreamRefresher { _, _ -> freshUrl },
        )
        val batchRequest = request().copy(sourceUrl = "")
        manager.enqueue(batchRequest)

        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == batchRequest.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == batchRequest.episodeId }
        }
        assertEquals(100, completed.progress)
        assertEquals(freshUrl, completed.sourceUrl)
        assertEquals(listOf(freshUrl), client.playlistRequests)
        assertEquals(2, client.segmentRequests.size)
        tempDir.deleteRecursively()
    }

    @Test
    fun `failed kodik stream refresh retries with backoff and stays auto-resumable`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-kodik-refresh-fail").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val client = FakeHlsClient(kodikPlaylist)
        val manager = OfflineDownloadManager(
            client = client,
            storage = storage,
            root = OfflineDownloadsRoot { tempDir },
            streamRefresher = OfflineStreamRefresher { _, _ -> null },
            retryDelaysMs = listOf(30L),
        )
        manager.enqueue(request().copy(sourceUrl = ""))

        val failed = withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request().episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == request().episodeId }
        }
        assertEquals("Ошибка сети", failed.error)
        assertTrue(failed.autoResume)
        assertTrue(client.playlistRequests.isEmpty())
        tempDir.deleteRecursively()
    }
}
