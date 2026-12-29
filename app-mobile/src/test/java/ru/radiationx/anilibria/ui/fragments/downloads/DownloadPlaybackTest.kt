package ru.radiationx.anilibria.ui.fragments.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus

class DownloadPlaybackTest {

    private fun record(
        episode: String,
        releaseId: Int = 10289,
        status: OfflineDownloadStatus = OfflineDownloadStatus.COMPLETED,
        embedLink: String? = "https://kodikplayer.com/seria/$episode/hash/720p",
        createdAt: Long = episode.hashCode().toLong(),
        episodeTitle: String = "Серия $episode",
    ) = OfflineDownload(
        episodeId = EpisodeId(episode, ReleaseId(releaseId)),
        releaseId = ReleaseId(releaseId),
        releaseTitle = "Тайтл",
        releasePoster = null,
        episodeTitle = episodeTitle,
        quality = PlayerQuality.SD,
        sourceUrl = "https://example.com/$episode.m3u8",
        status = status,
        progress = 100,
        bytesDownloaded = 100,
        bytesTotal = 100,
        error = null,
        playlistFile = "$releaseId/${episode}_sd/index.m3u8",
        createdAt = createdAt,
        embedLink = embedLink,
    )

    @Test
    fun `kodik record builds request with playlist of downloaded episodes of same release`() {
        val first = record("k2", createdAt = 10, episodeTitle = "Серия 2")
        val second = record("k1", createdAt = 20, episodeTitle = "Серия 1")
        val actual = record("k2", createdAt = 10, episodeTitle = "Серия 2")
        val ani = record("19", embedLink = null, createdAt = 5)
        val otherRelease = record("k3", releaseId = 777, createdAt = 30)
        val notPlayable = record("k4", status = OfflineDownloadStatus.PAUSED, createdAt = 40)
        val blankLink = record("k5", embedLink = " ", createdAt = 50)

        val request = buildKodikDownloadPlayRequest(
            item = actual,
            downloads = listOf(first, second, ani, otherRelease, notPlayable, blankLink),
        )
        requireNotNull(request)
        assertEquals(actual.episodeId, request.episodeId)
        assertEquals(actual.embedLink, request.embedLink)
        assertEquals("Тайтл", request.releaseTitle)
        assertEquals("Серия 2", request.episodeTitle)
        // только скачанные Kodik-серии этого релиза, по порядку createdAt
        assertEquals(listOf("k2", "k1"), request.episodes.map { it.episodeId.id })
        assertEquals(listOf("Серия 2", "Серия 1"), request.episodes.map { it.title })
    }

    @Test
    fun `ani record without embed link returns null`() {
        val ani = record("19", embedLink = null)
        assertNull(buildKodikDownloadPlayRequest(ani, listOf(ani)))
    }

    @Test
    fun `blank embed link returns null`() {
        val record = record("k1", embedLink = "  ")
        assertNull(buildKodikDownloadPlayRequest(record, listOf(record)))
    }

    @Test
    fun `current kodik episode is kept even if its record is not in list`() {
        val current = record("k1", createdAt = 100)
        val other = record("k2", createdAt = 10)
        val request = buildKodikDownloadPlayRequest(current, listOf(other))
        requireNotNull(request)
        // текущая серия всегда в плейлисте (добавляется первой, если её не было)
        assertEquals(listOf("k1", "k2"), request.episodes.map { it.episodeId.id })
    }
}
