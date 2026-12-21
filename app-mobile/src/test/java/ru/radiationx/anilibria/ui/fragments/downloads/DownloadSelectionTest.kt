package ru.radiationx.anilibria.ui.fragments.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus

class DownloadSelectionTest {

    @Test
    fun `online quality picks nearest available for preferred`() {
        assertEquals(PlayerQuality.SD, chooseOnlineDownloadQuality(PlayerQuality.SD, true, true, true))
        assertEquals(PlayerQuality.HD, chooseOnlineDownloadQuality(PlayerQuality.SD, false, true, true))
        assertEquals(PlayerQuality.FULLHD, chooseOnlineDownloadQuality(PlayerQuality.SD, false, false, true))

        assertEquals(PlayerQuality.HD, chooseOnlineDownloadQuality(PlayerQuality.HD, true, true, true))
        assertEquals(PlayerQuality.SD, chooseOnlineDownloadQuality(PlayerQuality.HD, true, false, true))
        assertEquals(PlayerQuality.FULLHD, chooseOnlineDownloadQuality(PlayerQuality.HD, false, false, true))

        assertEquals(PlayerQuality.FULLHD, chooseOnlineDownloadQuality(PlayerQuality.FULLHD, true, true, true))
        assertEquals(PlayerQuality.HD, chooseOnlineDownloadQuality(PlayerQuality.FULLHD, true, true, false))
        assertEquals(PlayerQuality.SD, chooseOnlineDownloadQuality(PlayerQuality.FULLHD, true, false, false))

        assertNull(chooseOnlineDownloadQuality(PlayerQuality.SD, false, false, false))
        assertNull(chooseOnlineDownloadQuality(PlayerQuality.FULLHD, false, false, false))
    }

    private fun option(qualityValue: Int) = KodikDownloadOption(
        qualityValue = qualityValue,
        quality = if (qualityValue >= 720) PlayerQuality.HD else PlayerQuality.SD,
        label = "${qualityValue}p",
        url = "https://example.com/$qualityValue.m3u8",
    )

    @Test
    fun `kodik option picks preferred resolution with fallbacks`() {
        val full = listOf(option(720), option(360), option(480))
        assertEquals(480, full.pickDownloadOption(PlayerQuality.SD)?.qualityValue)
        assertEquals(720, full.pickDownloadOption(PlayerQuality.HD)?.qualityValue)
        assertEquals(720, full.pickDownloadOption(PlayerQuality.FULLHD)?.qualityValue)

        val only360 = listOf(option(360))
        assertEquals(360, only360.pickDownloadOption(PlayerQuality.SD)?.qualityValue)
        assertEquals(360, only360.pickDownloadOption(PlayerQuality.HD)?.qualityValue)
        assertEquals(360, only360.pickDownloadOption(PlayerQuality.FULLHD)?.qualityValue)

        val mix = listOf(option(480), option(1080))
        assertEquals(480, mix.pickDownloadOption(PlayerQuality.SD)?.qualityValue)
        assertEquals(480, mix.pickDownloadOption(PlayerQuality.HD)?.qualityValue)
        assertEquals(1080, mix.pickDownloadOption(PlayerQuality.FULLHD)?.qualityValue)

        val noSmall = listOf(option(720), option(1080))
        assertEquals(720, noSmall.pickDownloadOption(PlayerQuality.SD)?.qualityValue)
        assertEquals(720, noSmall.pickDownloadOption(PlayerQuality.HD)?.qualityValue)
        assertEquals(1080, noSmall.pickDownloadOption(PlayerQuality.FULLHD)?.qualityValue)

        assertNull(emptyList<KodikDownloadOption>().pickDownloadOption(PlayerQuality.HD))
    }

    private fun download(
        episode: String,
        status: OfflineDownloadStatus,
        progress: Int = 0,
        releaseId: Int = 1,
    ) = OfflineDownload(
        episodeId = EpisodeId(episode, ReleaseId(releaseId)),
        releaseId = ReleaseId(releaseId),
        releaseTitle = "R",
        releasePoster = null,
        episodeTitle = episode,
        quality = PlayerQuality.HD,
        sourceUrl = "https://example.com/$episode.m3u8",
        status = status,
        progress = progress,
        bytesDownloaded = 1024L,
        bytesTotal = 0L,
        error = null,
        playlistFile = null,
        createdAt = 1L,
    )

    @Test
    fun `summary aggregates only active downloads`() {
        val downloads = listOf(
            download("1", OfflineDownloadStatus.DOWNLOADING, progress = 40),
            download("2", OfflineDownloadStatus.QUEUED, progress = 0),
            download("3", OfflineDownloadStatus.COMPLETED, progress = 100),
            download("4", OfflineDownloadStatus.PAUSED, progress = 55),
            download("5", OfflineDownloadStatus.DOWNLOADING, progress = 80, releaseId = 2),
        )
        val metrics = mapOf(
            downloads[0].episodeId to DownloadMetrics(speedBytesPerSec = 1024L * 1024, etaSeconds = 120),
            downloads[4].episodeId to DownloadMetrics(speedBytesPerSec = 512L * 1024, etaSeconds = 300),
        )

        val all = buildDownloadsSummary(downloads, metrics)!!
        assertEquals(3, all.activeCount)
        assertEquals(40, all.percent) // (40 + 0 + 80) / 3 = 40
        assertEquals(1024L * 1024 + 512L * 1024, all.speedBytesPerSec)
        assertEquals(300L, all.etaSeconds)

        val releaseOne = buildDownloadsSummary(downloads, metrics) { it.releaseId.id == 1 }!!
        assertEquals(2, releaseOne.activeCount)
        assertEquals(20, releaseOne.percent) // (40 + 0) / 2
        assertEquals(1024L * 1024, releaseOne.speedBytesPerSec)
        assertEquals(120L, releaseOne.etaSeconds)

        assertNull(buildDownloadsSummary(downloads.filter { it.status == OfflineDownloadStatus.COMPLETED }))
        assertNull(buildDownloadsSummary(emptyList()))
    }

    @Test
    fun `formats eta and speed`() {
        assertEquals("<1 мин", formatEta(0))
        assertEquals("<1 мин", formatEta(59))
        assertEquals("1 мин", formatEta(60))
        assertEquals("3 мин", formatEta(125))
        assertEquals("1 ч", formatEta(3600))
        assertEquals("1 ч 5 мин", formatEta(3900))

        assertEquals("", formatSpeed(0))
        assertEquals("850 КБ/с", formatSpeed(870_400))
        assertEquals("1.2 МБ/с", formatSpeed(1_258_291))
    }

    @Test
    fun `formats metrics suffix for download subtitle`() {
        assertEquals("", formatDownloadMetricsSuffix(null))
        assertEquals("", formatDownloadMetricsSuffix(DownloadMetrics(speedBytesPerSec = 0, etaSeconds = null)))
        assertEquals(
            " • 1.2 МБ/с • ~2 мин",
            formatDownloadMetricsSuffix(DownloadMetrics(speedBytesPerSec = 1_258_291, etaSeconds = 120)),
        )
        assertEquals(
            " • 500 КБ/с",
            formatDownloadMetricsSuffix(DownloadMetrics(speedBytesPerSec = 512_000, etaSeconds = null)),
        )
        // «<1 мин» не получает тильду, приблизительные значения — получают
        assertEquals(
            " • 1.0 МБ/с • <1 мин",
            formatDownloadMetricsSuffix(DownloadMetrics(speedBytesPerSec = 1_048_576, etaSeconds = 30)),
        )
        assertEquals("<1 мин", formatEtaApprox(30))
        assertEquals("~3 мин", formatEtaApprox(125))
    }
}
