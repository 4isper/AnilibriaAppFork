package ru.radiationx.anilibria.ui.fragments.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.anilibria.utils.Utils
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus

class DownloadsUsageTest {

    private fun download(
        episode: String,
        releaseId: Int = 1,
        status: OfflineDownloadStatus = OfflineDownloadStatus.COMPLETED,
        bytesDownloaded: Long = 0L,
        bytesTotal: Long = 0L,
    ) = OfflineDownload(
        episodeId = EpisodeId(episode, ReleaseId(releaseId)),
        releaseId = ReleaseId(releaseId),
        releaseTitle = "Тайтл",
        releasePoster = null,
        episodeTitle = "Серия $episode",
        quality = PlayerQuality.HD,
        sourceUrl = "https://example.com/$episode.m3u8",
        status = status,
        progress = 50,
        bytesDownloaded = bytesDownloaded,
        bytesTotal = bytesTotal,
        error = null,
        playlistFile = if (status == OfflineDownloadStatus.COMPLETED) "1/${episode}_hd/index.m3u8" else null,
        createdAt = 1L,
    )

    @Test
    fun `occupied bytes depends on status and is clamped`() {
        assertEquals(1_000L, download("1", status = OfflineDownloadStatus.COMPLETED, bytesDownloaded = 100, bytesTotal = 1_000).occupiedBytes())
        assertEquals(500L, download("1", status = OfflineDownloadStatus.DOWNLOADING, bytesDownloaded = 500, bytesTotal = 0).occupiedBytes())
        assertEquals(400L, download("1", status = OfflineDownloadStatus.PAUSED, bytesDownloaded = 400, bytesTotal = 0).occupiedBytes())
        assertEquals(300L, download("1", status = OfflineDownloadStatus.FAILED, bytesDownloaded = 300, bytesTotal = 0).occupiedBytes())
        assertEquals(0L, download("1", status = OfflineDownloadStatus.QUEUED, bytesDownloaded = 0, bytesTotal = 0).occupiedBytes())
        assertEquals(0L, download("1", status = OfflineDownloadStatus.PAUSED, bytesDownloaded = -10, bytesTotal = 0).occupiedBytes())
        assertEquals(0L, download("1", status = OfflineDownloadStatus.COMPLETED, bytesTotal = -5).occupiedBytes())
    }

    @Test
    fun `usage aggregates releases episodes and actual bytes`() {
        val downloads = listOf(
            download("1", releaseId = 10, status = OfflineDownloadStatus.COMPLETED, bytesDownloaded = 10, bytesTotal = 1_000),
            download("2", releaseId = 10, status = OfflineDownloadStatus.DOWNLOADING, bytesDownloaded = 250, bytesTotal = 0),
            download("3", releaseId = 20, status = OfflineDownloadStatus.PAUSED, bytesDownloaded = 150, bytesTotal = 0),
            download("4", releaseId = 20, status = OfflineDownloadStatus.QUEUED),
            download("5", releaseId = 30, status = OfflineDownloadStatus.FAILED, bytesDownloaded = 100, bytesTotal = 0),
        )

        val usage = buildDownloadsUsage(downloads)

        assertEquals(3, usage.releasesCount)
        assertEquals(5, usage.episodesCount)
        assertEquals(1_500L, usage.totalBytes)
        assertTrue(usage.hasDownloads)
    }

    @Test
    fun `empty downloads produce empty usage`() {
        val usage = buildDownloadsUsage(emptyList())
        assertEquals(DownloadsUsage(0, 0, 0L), usage)
        assertFalse(usage.hasDownloads)
        assertNull(formatDownloadsUsageLine(usage))
        assertEquals("Нет загрузок", formatDownloadsStorageSummary(usage))
    }

    @Test
    fun `plural forms are correct for russian counts`() {
        assertEquals("1 релиз", formatReleasesCount(1))
        assertEquals("2 релиза", formatReleasesCount(2))
        assertEquals("4 релиза", formatReleasesCount(4))
        assertEquals("5 релизов", formatReleasesCount(5))
        assertEquals("11 релизов", formatReleasesCount(11))
        assertEquals("14 релизов", formatReleasesCount(14))
        assertEquals("21 релиз", formatReleasesCount(21))
        assertEquals("22 релиза", formatReleasesCount(22))
        assertEquals("25 релизов", formatReleasesCount(25))
        assertEquals("0 релизов", formatReleasesCount(0))
        assertEquals("111 релизов", formatReleasesCount(111))

        assertEquals("1 серия", formatEpisodesCount(1))
        assertEquals("2 серии", formatEpisodesCount(2))
        assertEquals("5 серий", formatEpisodesCount(5))
        assertEquals("12 серий", formatEpisodesCount(12))
        assertEquals("21 серия", formatEpisodesCount(21))
    }

    @Test
    fun `usage line hides zero size and shows formatted size`() {
        assertEquals(
            "1 релиз · 1 серия",
            formatDownloadsUsageLine(DownloadsUsage(releasesCount = 1, episodesCount = 1, totalBytes = 0L))
        )

        val total = 3L * 1024L * 1024L + 512L * 1024L
        assertEquals(
            "2 релиза · 5 серий · ${Utils.readableFileSize(total)}",
            formatDownloadsUsageLine(DownloadsUsage(releasesCount = 2, episodesCount = 5, totalBytes = total))
        )
    }

    @Test
    fun `settings summary shows count and size`() {
        assertEquals(
            "3 серии",
            formatDownloadsStorageSummary(DownloadsUsage(releasesCount = 1, episodesCount = 3, totalBytes = 0L))
        )
        val total = 2L * 1024L * 1024L
        assertEquals(
            "7 серий · ${Utils.readableFileSize(total)}",
            formatDownloadsStorageSummary(DownloadsUsage(releasesCount = 2, episodesCount = 7, totalBytes = total))
        )
    }

    @Test
    fun `group subtitle sums only occupied bytes and hides zero`() {
        val items = listOf(
            download("1", status = OfflineDownloadStatus.COMPLETED, bytesTotal = 1_000),
            download("2", status = OfflineDownloadStatus.DOWNLOADING, bytesDownloaded = 500),
            download("3", status = OfflineDownloadStatus.PAUSED, bytesDownloaded = 250),
            download("4", status = OfflineDownloadStatus.QUEUED, bytesDownloaded = 0),
        )
        assertEquals(
            "Серий: 4 • ${Utils.readableFileSize(1_750L)}",
            formatDownloadsGroupSubtitle(items)
        )
        assertEquals(
            "Серий: 2",
            formatDownloadsGroupSubtitle(
                listOf(
                    download("1", status = OfflineDownloadStatus.QUEUED),
                    download("2", status = OfflineDownloadStatus.QUEUED),
                )
            )
        )
    }
}
