package ru.radiationx.data.offline

import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.Response
import org.junit.Assert.assertEquals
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

class OfflineDownloadStorageTest {

    private val moshi = Moshi.Builder().build()

    private fun sample(
        episode: String = "25.5",
        status: OfflineDownloadStatus = OfflineDownloadStatus.COMPLETED,
        playlistFile: String? = "10289/25.5_hd/index.m3u8",
    ) = OfflineDownload(
        episodeId = EpisodeId(episode, ReleaseId(10289)),
        releaseId = ReleaseId(10289),
        releaseTitle = "Кошечка из Сакурасо",
        releasePoster = "https://static/poster.jpg",
        episodeTitle = "Серия 25.5",
        quality = PlayerQuality.HD,
        sourceUrl = "https://cache-rfn.libria.fun/videos/media/ts/10289/25.5/720/hash.m3u8",
        status = status,
        progress = 100,
        bytesDownloaded = 123456L,
        bytesTotal = 123456L,
        error = null,
        playlistFile = playlistFile,
        createdAt = 1700000000000L,
    )

    @Test
    fun `round trips downloads through storage`() {
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val items = listOf(
            sample(),
            sample(episode = "26", status = OfflineDownloadStatus.FAILED, playlistFile = null)
                .copy(error = "Ошибка сервера (404)", progress = 0, autoResume = true),
        )
        storage.save(items)

        val restored = storage.load()
        assertEquals(items, restored)
    }

    @Test
    fun `round trips voice title and keeps legacy entries without it`() {
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val withVoice = sample().copy(voiceTitle = "AniDUB")
        val legacy = sample(episode = "26")
        storage.save(listOf(withVoice, legacy))

        val restored = storage.load()
        assertEquals(listOf("AniDUB", null), restored.map { it.voiceTitle })
        assertEquals(listOf(withVoice, legacy), restored)
    }

    @Test
    fun `round trips kodik title reference`() {
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })
        val kodikTitle = OfflineKodikTitle(
            id = "serial-1",
            shikimoriId = "13759",
            titleOrig = "Orig",
            year = 2020,
            title = "Тайтл",
        )
        val withRef = sample().copy(kodikTitle = kodikTitle)
        val legacy = sample(episode = "26")
        storage.save(listOf(withRef, legacy))

        val restored = storage.load()
        assertEquals(kodikTitle, restored[0].kodikTitle)
        assertNull(restored[1].kodikTitle)
        assertEquals(listOf(withRef, legacy), restored)
    }

    @Test
    fun `returns empty list for corrupted json`() {
        val storage = MoshiOfflineDownloadStorage(moshi, { "not a json" }, { })
        assertTrue(storage.load().isEmpty())

        val emptyStorage = MoshiOfflineDownloadStorage(moshi, { null }, { })
        assertTrue(emptyStorage.load().isEmpty())
    }

    @Test
    fun `skips invalid entries and falls back unknown status`() {
        val rawJson = """
            [
              {"episodeId":"25","releaseId":1,"releaseTitle":"R","episodeTitle":"E","quality":"SD",
               "sourceUrl":"https://x/y.m3u8","status":"DOWNLOADING","progress":140,"bytesDownloaded":10,
               "bytesTotal":0,"createdAt":1},
              {"episodeId":"","releaseId":1,"releaseTitle":"R","episodeTitle":"E","quality":"SD",
               "sourceUrl":"https://x/y.m3u8","status":"COMPLETED","progress":100,"bytesDownloaded":0,"bytesTotal":0,"createdAt":1},
              {"episodeId":"27","releaseId":1,"releaseTitle":"R","episodeTitle":"E","quality":"SD",
               "sourceUrl":"https://x/y.m3u8","status":"WEIRD","progress":100,"bytesDownloaded":0,"bytesTotal":0,"createdAt":1}
            ]
        """.trimIndent()
        val storage = MoshiOfflineDownloadStorage(moshi, { rawJson }, { })
        val loaded = storage.load()
        assertEquals(2, loaded.size)
        assertEquals(OfflineDownloadStatus.DOWNLOADING, loaded[0].status)
        assertEquals(100, loaded[0].progress)
        assertEquals(OfflineDownloadStatus.FAILED, loaded[1].status)
    }

    private class UnusedClient : IClient {
        override suspend fun get(url: String, args: Map<String, String>): String = error("unused")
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

    @Test
    fun `manager restores interrupted downloads as paused and keeps completed`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-test").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })

        val completedDir = File(tempDir, "10289/25.5_hd").apply { mkdirs() }
        File(completedDir, "seg_00000.ts").writeBytes(byteArrayOf(1, 2, 3))
        File(completedDir, "index.m3u8").writeText(
            "#EXTM3U\n#EXTINF:6.0,\nseg_00000.ts\n#EXT-X-ENDLIST\n"
        )

        val completed = sample()
        val downloading = sample(episode = "26", status = OfflineDownloadStatus.DOWNLOADING, playlistFile = null)
            .copy(progress = 40, bytesDownloaded = 1000L, bytesTotal = 0L)
        val missingFiles = sample(episode = "27", status = OfflineDownloadStatus.COMPLETED, playlistFile = "10289/27_sd/index.m3u8")
        storage.save(listOf(completed, downloading, missingFiles))

        val manager = OfflineDownloadManager(UnusedClient(), storage, OfflineDownloadsRoot { tempDir })
        val restored = manager.downloads.value

        assertEquals(3, restored.size)
        assertEquals(OfflineDownloadStatus.COMPLETED, restored[0].status)
        // Прерванная загрузка сохраняет прогресс и файлы — её можно продолжить
        assertEquals(OfflineDownloadStatus.PAUSED, restored[1].status)
        assertEquals(null, restored[1].error)
        assertEquals(40, restored[1].progress)
        assertEquals(1000L, restored[1].bytesDownloaded)
        assertTrue(restored[1].autoResume)
        assertEquals(OfflineDownloadStatus.FAILED, restored[2].status)
        assertEquals("Файлы загрузки не найдены", restored[2].error)
        assertEquals(restored, storage.load())
        assertEquals(File(completedDir, "index.m3u8"), manager.localPlaylistFile(completed))
        assertEquals(null, manager.localPlaylistFile(restored[1]))
        tempDir.deleteRecursively()
    }

    @Test
    fun `marks completed download with missing or empty segment as failed`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-integrity").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })

        val brokenDir = File(tempDir, "10289/25.5_hd").apply { mkdirs() }
        File(brokenDir, "seg_00000.ts").writeBytes(byteArrayOf(1, 2, 3))
        File(brokenDir, "seg_00001.ts").writeBytes(ByteArray(0)) // пустой сегмент
        File(brokenDir, "index.m3u8").writeText(
            "#EXTM3U\n#EXTINF:6.0,\nseg_00000.ts\n#EXTINF:6.0,\nseg_00001.ts\n#EXT-X-ENDLIST\n"
        )
        storage.save(listOf(sample()))

        val manager = OfflineDownloadManager(UnusedClient(), storage, OfflineDownloadsRoot { tempDir })
        val restored = manager.downloads.value.single()

        assertEquals(OfflineDownloadStatus.FAILED, restored.status)
        assertEquals("Файлы загрузки повреждены", restored.error)
        assertEquals(null, restored.playlistFile)
        assertEquals(null, manager.localPlaylistFile(restored))
        tempDir.deleteRecursively()
    }

    @Test
    fun `removes orphaned download folders on start`() = runBlocking<Unit> {
        val tempDir = Files.createTempDirectory("offline-orphans").toFile()
        var raw: String? = null
        val storage = MoshiOfflineDownloadStorage(moshi, { raw }, { raw = it })

        val validDir = File(tempDir, "10289/25.5_hd").apply { mkdirs() }
        File(validDir, "seg_00000.ts").writeBytes(byteArrayOf(1, 2, 3))
        File(validDir, "index.m3u8").writeText(
            "#EXTM3U\n#EXTINF:6.0,\nseg_00000.ts\n#EXT-X-ENDLIST\n"
        )
        val orphanReleaseDir = File(tempDir, "999/old_sd").apply { mkdirs() }
        File(orphanReleaseDir, "index.m3u8").writeText("#EXTM3U")
        val orphanEpisodeDir = File(tempDir, "10289/ghost_sd").apply { mkdirs() }
        File(orphanEpisodeDir, "seg_00000.ts").writeBytes(byteArrayOf(1))
        File(tempDir, "stray.tmp").writeText("junk")
        storage.save(listOf(sample()))

        val manager = OfflineDownloadManager(UnusedClient(), storage, OfflineDownloadsRoot { tempDir })
        assertEquals(1, manager.downloads.value.size)
        assertTrue(File(validDir, "index.m3u8").exists())
        assertTrue(!File(tempDir, "999").exists())
        assertTrue(!orphanEpisodeDir.exists())
        assertTrue(!File(tempDir, "stray.tmp").exists())
        tempDir.deleteRecursively()
    }
}
