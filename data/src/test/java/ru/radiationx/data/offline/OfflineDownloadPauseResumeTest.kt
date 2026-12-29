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

        @Volatile
        var failingAll: Boolean = false

        @Volatile
        var failureMessage: String = "Сеть недоступна"

        @Volatile
        var httpErrorCode: Int? = null
        private val data = ByteArray(segmentSize) { index -> index.toByte() }

        override suspend fun get(url: String, args: Map<String, String>): String = playlist

        override suspend fun getRaw(url: String, args: Map<String, String>): Response {
            if (failingAll || failingPaths.any { url.contains(it) }) {
                throw IOException(failureMessage)
            }
            httpErrorCode?.let { code ->
                throw ru.radiationx.data.system.HttpException(
                    code,
                    "server error",
                    Response.Builder()
                        .request(Request.Builder().url(url).build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(code)
                        .message("server error")
                        .build(),
                )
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
        retryDelaysMs: List<Long> = listOf(30L, 30L),
        onSave: (String?) -> Unit = {},
    ): OfflineDownloadManager {
        val moshi = Moshi.Builder().build()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it; onSave(it) })
        return OfflineDownloadManager(
            client = client,
            storage = storage,
            root = OfflineDownloadsRoot { tempDir },
            retryDelaysMs = retryDelaysMs,
        )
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

        assertTrue("network failure should be auto-resumable", failed.autoResume)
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

    private fun downloadRequest(episode: String) = request.copy(
        episodeId = EpisodeId(episode, ReleaseId(7)),
        episodeTitle = "Серия $episode",
    )

    @Test
    fun `auto resumes interrupted downloads after restart without re-downloading segments`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-autoresume").toFile()
        val moshi = Moshi.Builder().build()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })

        // имитация падения процесса на середине: запись DOWNLOADING + первый сегмент уже скачан
        val partialDir = File(tempDir, "7/42.1_hd").apply { mkdirs() }
        File(partialDir, "seg_00000.ts").writeBytes(ByteArray(64 * 1024) { it.toByte() })
        storage.save(
            listOf(
                OfflineDownload(
                    episodeId = request.episodeId,
                    releaseId = request.releaseId,
                    releaseTitle = request.releaseTitle,
                    releasePoster = null,
                    episodeTitle = request.episodeTitle,
                    quality = request.quality,
                    sourceUrl = request.sourceUrl,
                    status = OfflineDownloadStatus.DOWNLOADING,
                    progress = 25,
                    bytesDownloaded = 64L * 1024,
                    bytesTotal = 0L,
                    error = null,
                    playlistFile = null,
                    createdAt = 1L,
                )
            )
        )
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = false)
        val manager = OfflineDownloadManager(client, storage, OfflineDownloadsRoot { tempDir })

        // после рестарта запись на паузе с флагом авто-возобновления
        val restored = manager.downloads.value.single()
        assertEquals(OfflineDownloadStatus.PAUSED, restored.status)
        assertTrue(restored.autoResume)
        assertEquals(25, restored.progress)

        manager.autoResumePending()
        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertTrue(!completed.autoResume)
        assertEquals(4 * 64L * 1024L, completed.bytesTotal)
        // уже скачанный сегмент (seg_00000.ts) не перекачивался, остальные скачаны по разу
        assertEquals(0, client.segmentRequests.count { it.contains("seg-1-v1-a1.ts") })
        assertEquals(1, client.segmentRequests.count { it.contains("seg-2-v1-a1.ts") })
        assertEquals(3, client.segmentRequests.size)
        tempDir.deleteRecursively()
    }

    @Test
    fun `retries network errors with backoff and resumes automatically when network returns`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-backoff").toFile()
        val client = FakeClient(playlist(3), segmentSize = 64 * 1024, slow = false)
        client.failingAll = true
        val manager = manager(client, tempDir, retryDelaysMs = listOf(120L, 120L))
        manager.enqueue(request)

        // во время backoff запись снова в очереди с сообщением о повторе
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.QUEUED && it.error == "Ошибка сети, повторяем…" } }
                .first()
        }
        val failed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals("Ошибка сети", failed.error)
        assertTrue("network failure should stay auto-resumable", failed.autoResume)

        client.failingAll = false
        manager.onNetworkAvailable()
        val completed = withTimeout(10_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertTrue(!completed.autoResume)
        assertEquals(3, client.segmentRequests.size)
        tempDir.deleteRecursively()
    }

    @Test
    fun `network return speeds up waiting backoff retry`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-backoff-expedite").toFile()
        val client = FakeClient(playlist(2), segmentSize = 64 * 1024, slow = false)
        client.failingAll = true
        val manager = manager(client, tempDir, retryDelaysMs = listOf(30_000L))
        manager.enqueue(request)

        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.QUEUED && it.error == "Ошибка сети, повторяем…" } }
                .first()
        }
        client.failingAll = false
        manager.onNetworkAvailable()
        withTimeout(3_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun `parallel limit runs configured number of downloads concurrently`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-parallel").toFile()
        val client = FakeClient(playlist(4), segmentSize = 32 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.setParallelLimit(2)
        val requests = listOf(downloadRequest("1"), downloadRequest("2"), downloadRequest("3"))
        requests.forEach { manager.enqueue(it) }

        withTimeout(5_000) {
            manager.downloads
                .filter { list ->
                    list.count { it.status == OfflineDownloadStatus.DOWNLOADING } == 2 &&
                        list.count { it.status == OfflineDownloadStatus.QUEUED } == 1
                }
                .first()
        }
        withTimeout(30_000) {
            manager.downloads
                .filter { list -> list.count { it.status == OfflineDownloadStatus.COMPLETED } == 3 }
                .first()
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun `default parallel limit runs downloads one by one`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-sequential").toFile()
        val client = FakeClient(playlist(4), segmentSize = 32 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(downloadRequest("1"))
        manager.enqueue(downloadRequest("2"))

        withTimeout(5_000) {
            manager.downloads
                .filter { list ->
                    list.count { it.status == OfflineDownloadStatus.DOWNLOADING } == 1 &&
                        list.count { it.status == OfflineDownloadStatus.QUEUED } == 1
                }
                .first()
        }
        withTimeout(30_000) {
            manager.downloads
                .filter { list -> list.count { it.status == OfflineDownloadStatus.COMPLETED } == 2 }
                .first()
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun `batch pauseAll and resumeAll work for active and queued downloads`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-batch-pause").toFile()
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(downloadRequest("1"))
        manager.enqueue(downloadRequest("2"))
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.status == OfflineDownloadStatus.DOWNLOADING && it.progress >= 25 } }
                .first()
        }
        manager.pauseAllActive()
        val paused = manager.downloads.value
        assertEquals(2, paused.size)
        assertTrue(paused.all { it.status == OfflineDownloadStatus.PAUSED && !it.autoResume })

        manager.resumeAllPaused()
        try {
            withTimeout(15_000) {
                manager.downloads
                    .filter { list -> list.count { it.status == OfflineDownloadStatus.COMPLETED } == 2 }
                    .first()
            }
        } catch (e: Throwable) {
            val state = manager.downloads.value.map { "${it.episodeTitle}:${it.status}:${it.progress}:${it.error}" }
            throw AssertionError("timeout, downloads=$state", e)
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun `cancelAllActive removes active and queued downloads with files`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-batch-cancel").toFile()
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(downloadRequest("1"))
        manager.enqueue(downloadRequest("2"))
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.status == OfflineDownloadStatus.DOWNLOADING } }
                .first()
        }
        manager.cancelAllActive()
        assertTrue(manager.downloads.value.isEmpty())
        withTimeout(3_000) {
            while (File(tempDir, "7").exists() && File(tempDir, "7").listFiles()?.isNotEmpty() == true) {
                delay(20)
            }
        }
        assertTrue(File(tempDir, "7").listFiles().isNullOrEmpty())
        tempDir.deleteRecursively()
    }

    @Test
    fun `blank source url fails with readable message without retries`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-blank-url").toFile()
        val client = FakeClient(playlist(2), segmentSize = 64 * 1024, slow = false)
        val manager = manager(client, tempDir, retryDelaysMs = listOf(5_000L, 5_000L))
        val batchRequest = request.copy(sourceUrl = "", embedLink = null)
        manager.enqueue(batchRequest)

        val failed = withTimeout(2_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == batchRequest.episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == batchRequest.episodeId }
        }
        assertEquals("Не удалось получить ссылку на поток", failed.error)
        assertTrue(!failed.autoResume)
        assertTrue(client.segmentRequests.isEmpty())
        tempDir.deleteRecursively()
    }

    @Test
    fun `no space error fails immediately and is not auto-resumable`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-nospace").toFile()
        val client = FakeClient(playlist(2), segmentSize = 64 * 1024, slow = false)
        client.failingAll = true
        client.failureMessage = "No space left on device"
        val manager = manager(client, tempDir, retryDelaysMs = listOf(5_000L, 5_000L))
        manager.enqueue(request)

        val failed = withTimeout(2_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals("Недостаточно места на устройстве", failed.error)
        assertTrue(!failed.autoResume)
        tempDir.deleteRecursively()
    }

    @Test
    fun `immediate pauseAll after enqueue then resumeAll still downloads everything`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-pause-immediate").toFile()
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(downloadRequest("1"))
        manager.enqueue(downloadRequest("2"))
        // пауза сразу после постановки в очередь (часть задач ещё не стартовала)
        manager.pauseAllActive()
        assertTrue(manager.downloads.value.all { it.status == OfflineDownloadStatus.PAUSED })

        manager.resumeAllPaused()
        try {
            withTimeout(15_000) {
                manager.downloads
                    .filter { list -> list.count { it.status == OfflineDownloadStatus.COMPLETED } == 2 }
                    .first()
            }
        } catch (e: Throwable) {
            val state = manager.downloads.value.map { "${it.episodeTitle}:${it.status}:${it.progress}:${it.error}" }
            throw AssertionError("timeout, downloads=$state", e)
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun `http 404 fails immediately without retries and is not auto-resumable`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-http-404").toFile()
        val client = FakeClient(playlist(2), segmentSize = 64 * 1024, slow = false)
        client.httpErrorCode = 404
        val manager = manager(client, tempDir, retryDelaysMs = listOf(5_000L, 5_000L))
        manager.enqueue(request)

        val failed = withTimeout(2_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals("Ошибка сервера (404)", failed.error)
        assertTrue(!failed.autoResume)
        assertTrue(client.segmentRequests.isEmpty())
        tempDir.deleteRecursively()
    }

    @Test
    fun `http 500 is retried with backoff and resumes on network available`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-http-500").toFile()
        val client = FakeClient(playlist(2), segmentSize = 64 * 1024, slow = false)
        client.httpErrorCode = 500
        val manager = manager(client, tempDir, retryDelaysMs = listOf(30L, 30L))
        manager.enqueue(request)

        val failed = withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.FAILED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals("Ошибка сервера (500)", failed.error)
        assertTrue(failed.autoResume)

        client.httpErrorCode = null
        manager.onNetworkAvailable()
        val completed = withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
                .first { it.episodeId == request.episodeId }
        }
        assertEquals(100, completed.progress)
        assertEquals(2, client.segmentRequests.size)
        tempDir.deleteRecursively()
    }

    @Test
    fun `completed download exposes local playlist and ignores retry resume pause`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-local-uri").toFile()
        val client = FakeClient(playlist(2), segmentSize = 64 * 1024, slow = false)
        val manager = manager(client, tempDir)
        manager.enqueue(request)
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.COMPLETED } }
                .first()
        }
        val record = manager.downloads.value.single()
        val localFile = requireNotNull(manager.localPlaylistFile(record))
        assertTrue(localFile.exists())
        assertTrue(localFile.readText().contains("seg_00001.ts"))

        manager.retry(request.episodeId)
        manager.resume(request.episodeId)
        manager.pause(request.episodeId)
        assertEquals(OfflineDownloadStatus.COMPLETED, manager.downloads.value.single().status)
        assertEquals(2, client.segmentRequests.size)

        manager.remove(request.episodeId)
        assertTrue(manager.downloads.value.isEmpty())
        assertNull(manager.localPlaylistFile(record))
        assertTrue(!localFile.exists())
        tempDir.deleteRecursively()
    }

    @Test
    fun `cancel removes active download files and lets next queued download start`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-cancel-next").toFile()
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = true)
        val manager = manager(client, tempDir)
        val second = downloadRequest("2")
        manager.enqueue(request)
        manager.enqueue(second)
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == request.episodeId && it.status == OfflineDownloadStatus.DOWNLOADING } }
                .first()
        }
        manager.cancel(request.episodeId)
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.any { it.episodeId == second.episodeId && it.status == OfflineDownloadStatus.DOWNLOADING } }
                .first()
        }
        assertEquals(listOf(second.episodeId), manager.downloads.value.map { it.episodeId })
        manager.cancelAllActive()
        assertTrue(manager.downloads.value.isEmpty())
        withTimeout(3_000) {
            while (File(tempDir, "7/42.1_hd").exists() || File(tempDir, "7/2.1_hd").exists()) {
                delay(20)
            }
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun `increasing parallel limit starts queued downloads concurrently`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-limit-up").toFile()
        val client = FakeClient(playlist(4), segmentSize = 64 * 1024, slow = true)
        val manager = manager(client, tempDir)
        manager.enqueue(downloadRequest("1"))
        manager.enqueue(downloadRequest("2"))
        manager.enqueue(downloadRequest("3"))
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.count { it.status == OfflineDownloadStatus.DOWNLOADING } == 1 }
                .first()
        }

        manager.setParallelLimit(3)
        withTimeout(5_000) {
            manager.downloads
                .filter { list -> list.count { it.status == OfflineDownloadStatus.DOWNLOADING } == 3 }
                .first()
        }
        manager.pauseAllActive()
        assertTrue(manager.downloads.value.all { it.status == OfflineDownloadStatus.PAUSED })
        tempDir.deleteRecursively()
    }

    @Test
    fun `enqueue keeps voice title from request`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-voice").toFile()
        val manager = manager(FakeClient(playlist(1), segmentSize = 1024), tempDir)
        manager.enqueue(request.copy(voiceTitle = "AniDUB"))

        val record = manager.downloads.value.single { it.episodeId == request.episodeId }
        assertEquals("AniDUB", record.voiceTitle)
        manager.cancel(request.episodeId)
        tempDir.deleteRecursively()
    }

    @Test
    fun `enqueue keeps kodik title from request`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-kodik-title").toFile()
        val manager = manager(FakeClient(playlist(1), segmentSize = 1024), tempDir)
        val kodikTitle = OfflineKodikTitle(id = "serial-1", year = 2020, title = "Тайтл")
        manager.enqueue(request.copy(kodikTitle = kodikTitle))

        val record = manager.downloads.value.single { it.episodeId == request.episodeId }
        assertEquals(kodikTitle, record.kodikTitle)
        manager.cancel(request.episodeId)
        tempDir.deleteRecursively()
    }
}
