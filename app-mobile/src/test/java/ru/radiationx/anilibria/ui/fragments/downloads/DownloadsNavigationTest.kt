package ru.radiationx.anilibria.ui.fragments.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.data.offline.OfflineKodikTitle

class DownloadsNavigationTest {

    private fun group(
        releaseId: Int,
        title: String = "Тайтл",
        kodikTitle: OfflineKodikTitle? = null,
    ) = DownloadsGroup(
        releaseId = ReleaseId(releaseId),
        title = title,
        poster = null,
        items = listOf(
            OfflineDownload(
                episodeId = EpisodeId("1", ReleaseId(releaseId)),
                releaseId = ReleaseId(releaseId),
                releaseTitle = title,
                releasePoster = null,
                episodeTitle = "Серия 1",
                quality = PlayerQuality.SD,
                sourceUrl = "https://example.com/1.m3u8",
                status = OfflineDownloadStatus.COMPLETED,
                progress = 100,
                bytesDownloaded = 1,
                bytesTotal = 1,
                error = null,
                playlistFile = "1/1_sd/index.m3u8",
                createdAt = 1L,
                kodikTitle = kodikTitle,
            )
        ),
    )

    @Test
    fun `aniliberty group opens release by id`() {
        assertEquals(ReleaseRoute(id = 10289), group(10289).toTitleRoute())
    }

    @Test
    fun `kodik group opens kodik title with saved route params`() {
        val route = group(
            releaseId = -12345,
            title = "Короткое имя",
            kodikTitle = OfflineKodikTitle(
                id = "serial-1",
                shikimoriId = "13759",
                titleOrig = "Orig",
                year = 2020,
                title = "Kodik Тайтл",
            ),
        ).toTitleRoute()

        assertEquals(
            KodikTitleRoute(
                id = "serial-1",
                shikimoriId = "13759",
                kinopoiskId = null,
                titleOrig = "Orig",
                year = 2020,
                title = "Kodik Тайтл",
            ),
            route,
        )
    }

    @Test
    fun `kodik group without route params cannot be opened`() {
        assertNull(group(releaseId = -12345).toTitleRoute())
        assertNull(
            group(releaseId = -12345, kodikTitle = OfflineKodikTitle(title = "Тайтл")).toTitleRoute()
        )
    }

    @Test
    fun `kodik route falls back to group title when saved title is blank`() {
        val route = group(
            releaseId = -12345,
            title = "Заголовок группы",
            kodikTitle = OfflineKodikTitle(titleOrig = "Orig", title = " "),
        ).toTitleRoute() as KodikTitleRoute
        assertEquals("Заголовок группы", route.title)
    }
}
