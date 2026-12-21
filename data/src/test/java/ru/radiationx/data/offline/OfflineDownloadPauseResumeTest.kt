package ru.radiationx.data.offline

import com.squareup.moshi.Moshi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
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
import java.io.IOException
import java.nio.file.Files

class OfflineDownloadPauseResumeTest {

    private class SlowBody(
        private val data: ByteArray,
        private val chunkSize: Int = 16 * 1024,
        private val delayMs: Long = 25L,
    ) : ResponseBody() {
        override fun contentType() = "video/mp2t".toMediaType()
        override fun contentLength() = data.size.toLong()
        override fun source(): BufferedSource {
            val source = object : Source {
                private var position = 0
                override fun read(sink: Buffer, byteCount: Long): Long {
                    if (position >= data.size) return -1L
                    if (delayMs > 0) Thread.sleep(delayMs)
                    val count = minOf(byteCount, (data.size - position).toLong(), chunkSize.toLong()).toInt()
                    sink.write(data, position, count)
                    position += count
                    return count.toLong()
                }

                override fun timeout(): Timeout = Timeout.NONE
                override fun close() = Unit
            }
            return source.buffer()
        }
    }

    private class FakeClient(
        private val playlist: String,
        private val segmentSize: Int = 64 * 1024,
        private val slow: Boolean = false,
    ) : IClient {
        val segmentRequests = mutableListOf<String>()
        @Volatile
        var failingPaths: Set<String> = emptySet()
        private val data = ByteArray(segmentSize) { index -> index.toByte() }

        override suspend fun get(url: String, args: Map<String, String>): String = playlist

        override suspend fun getRaw(url: String, args: Map<String, String>): Response {
            if (failingPaths.any { url.contains(it) }) {
                throw IOException("Сеть недоступна")
            }
            segmentRequests += url
            val body: ResponseBody = if (slow) {
                SlowBody(data)
            } else {
                SlowBody(data, chunkSize = data.size.coerceAtMost(16 * 1024), delayMs = 0L)
            }
            return Response.Builder()
                .request(Request.Builder().url(url).build())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body)
                .build()
        }

        override suspend fun post(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun put(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun delete(url: String, args: Map<String, String>): String = error("unused")
        override suspend fun getFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun postFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun putFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun deleteFull(url: String, args: Map<String, String>): NetworkResponse = error("unused")
        override suspend fun postRaw(url: String, args: Map<String, String>): Response = error("unused")
    }

    private fun playlist(segments: Int): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#EXT-X-VERSION:3")
        appendLine("#EXT-X-TARGETDURATION:6")
        appendLine("#EXT-X-PLAYLIST-TYPE:VOD")
        repeat(segments) { index ->
            appendLine("#EXTINF:6.000,")
            appendLine("./720.mp4:hls:seg-${index + 1}-v1-a1.ts")
        }
        appendLine("#EXT-X-ENDLIST")
    }

    private val request = OfflineDownloadRequest(
        episodeId = EpisodeId("42.1", ReleaseId(7)),
        releaseId = ReleaseId(7),
        releaseTitle = "Тестовый релиз",
        releasePoster = null,
        episodeTitle = "Серия 1",
        quality = PlayerQuality.HD,
        sourceUrl = "https://cdn.example/720.mp4:hls:manifest.m3u8",
    )

    private fun manager(
        client: FakeClient,
        tempDir: File,
        onSave: (String?) -> Unit = {},
    ): OfflineDownloadManager {
        val moshi = Moshi.Builder().build()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it; onSave(it) })
        return OfflineDownloadManager(client, storage, OfflineDownloadsRoot { tempDir })
    }

    @Test
    fun `pause keeps partial files and resume continues without re-downloading segments`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-pause").toFile()
        val client = FakeClient(playlist(6), segmentSize = 64 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(request)

        // дожидаемся, пока скачаются первые сегменты
        withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.DOWNLOADING && it.progress >= 30 } }
                .first()
        }
        manager.pause(request.episodeId)

        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.PAUSED } }
                .first()
        }
        val paused = manager.downloads.value.first { it.episodeId == request.episodeId }
        assertTrue("progress should be preserved", paused.progress >= 30)
        assertTrue("downloaded bytes should be preserved", paused.bytesDownloaded > 0)
        assertNull(paused.error)
        assertTrue("metrics cleared on pause", paused.let { manager.metrics.value[it.episodeId] } == null)

        val dir = File(tempDir, "7/42.1_hd")
        withTimeout(3_000) {
            while (dir.listFiles()?.any { it.name.endsWith(".part") } == true) {
                delay(20)
            }
        }
        val filesAtPause = dir.listFiles()?.map { it.name }.orEmpty()
        assertTrue("partial segments kept: $filesAtPause", filesAtPause.any { it == "seg_00000.ts" })
        assertTrue("no .part files left after pause", filesAtPause.none { it.endsWith(".part") })

        manager.resume(request.episodeId)
        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals(100, completed.progress)
        assertEquals(6 * 64L * 1024L, completed.bytesTotal)

        for (index in 0 until 6) {
            val segment = File(dir, "seg_0000$index.ts")
            assertTrue("segment $index exists", segment.exists())
            assertEquals(64L * 1024L, segment.length())
        }
        val playlistFile = manager.localPlaylistFile(completed)
        assertNotNull(playlistFile)
        assertTrue(playlistFile!!.readText().contains("seg_00005.ts"))

        // сегменты, скачанные до паузы, повторно не качались
        val firstUrlSegments = client.segmentRequests.filter { it.contains("seg-1-v1-a1.ts") }
        assertEquals(1, firstUrlSegments.size)
        // и вообще повторных запросов готовых сегментов не больше, чем был один незавершённый
        val allRequests = client.segmentRequests.size
        assertTrue("requests=$allRequests", allRequests <= 7)
        tempDir.deleteRecursively()
    }

    @Test
    fun `reports speed and eta metrics while downloading and clears them on finish`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-metrics").toFile()
        val client = FakeClient(playlist(4), segmentSize = 256 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(request)

        val metrics = withTimeout(10_000) {
            manager.metrics
                .filter { it[request.episodeId]?.let { m -> m.speedBytesPerSec > 0 && m.etaSeconds != null } == true }
                .first()[request.episodeId]
        }
        assertNotNull(metrics)
        assertTrue(metrics!!.speedBytesPerSec > 0)
        assertTrue(metrics.etaSeconds!! >= 0)

        withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
        }
        assertNull(manager.metrics.value[request.episodeId])
        tempDir.deleteRecursively()
    }

    @Test
    fun `failed download keeps completed segments and retry resumes from them`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-retry").toFile()
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = false)
        client.failingPaths = setOf("seg-3-v1-a1.ts")
        val manager = manager(client, tempDir)
        manager.enqueue(request)

        val failed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertTrue(failed.progress > 0)
        assertTrue(failed.bytesDownloaded > 0)
        assertEquals("Ошибка сети", failed.error)

        val dir = File(tempDir, "7/42.1_hd")
        val filesAfterFail = dir.listFiles()?.map { it.name }.orEmpty()
        assertTrue(filesAfterFail.contains("seg_00000.ts"))
        assertTrue(filesAfterFail.contains("seg_00001.ts"))
        assertTrue("no .part left after failure", filesAfterFail.none { it.endsWith(".part") })

        client.failingPaths = emptySet()
        manager.retry(request.episodeId)
        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals(4, dir.listFiles()?.count { it.name.endsWith(".ts") })
        assertEquals(4 * 64L * 1024L, completed.bytesTotal)
        // первые два сегмента не перекачивались
        assertEquals(1, client.segmentRequests.count { it.contains("seg-1-v1-a1.ts") })
        assertEquals(1, client.segmentRequests.count { it.contains("seg-2-v1-a1.ts") })
        tempDir.deleteRecursively()
    }
}
