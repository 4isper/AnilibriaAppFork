package ru.radiationx.anilibria.ui.fragments.release.details

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

class ReleaseBatchDownloadPlannerTest {

    private val releaseId = ReleaseId(10289)

    private fun id(episode: String) = EpisodeId(episode, releaseId)

    private fun item(
        episode: String,
        type: ReleaseEpisodeItemType = ReleaseEpisodeItemType.ONLINE,
        hasSd: Boolean = true,
        hasHd: Boolean = false,
        hasFullHd: Boolean = false,
        title: String = "Серия $episode",
    ) = ReleaseEpisodeItemState(
        id = id(episode),
        title = title,
        subtitle = null,
        updatedAt = null,
        isViewed = false,
        hasUpdate = false,
        hasSd = hasSd,
        hasHd = hasHd,
        hasFullHd = hasFullHd,
        type = type,
        tag = "tag",
        actionTitle = null,
        actionColorRes = null,
        actionIconRes = null,
        hasActionUrl = type == ReleaseEpisodeItemType.KODIK,
    )

    private fun episode(
        episode: String,
        sd: String? = null,
        hd: String? = null,
        fullHd: String? = null,
    ) = Episode(
        id = id(episode),
        title = "Серия $episode",
        qualityInfo = QualityInfo(urlSd = sd, urlHd = hd, urlFullHd = fullHd),
        updatedAt = null,
        skips = null,
    )

    @Test
    fun `quality options for online are union of flags and kodik gets all qualities`() {
        val online = listOf(
            item("1", hasSd = false, hasHd = true),
            item("2", hasSd = true, hasHd = false),
        )
        assertEquals(listOf(PlayerQuality.SD, PlayerQuality.HD), batchDownloadQualityOptions(online))

        val withKodik = online + item("k1", type = ReleaseEpisodeItemType.KODIK, hasSd = false)
        assertEquals(PlayerQuality.entries.toList(), batchDownloadQualityOptions(withKodik))

        assertEquals(emptyList<PlayerQuality>(), batchDownloadQualityOptions(listOf(item("3", hasSd = false))))
        // остальные типы вкладок не дают опций
        assertEquals(
            emptyList<PlayerQuality>(),
            batchDownloadQualityOptions(listOf(item("4", type = ReleaseEpisodeItemType.SOURCE, hasSd = false))),
        )
    }

    @Test
    fun `plans online episodes with nearest quality and skips existing and unsupported`() {
        val episodes = listOf(
            item("1", hasSd = true, hasHd = false), // попросим FULLHD → ближайшее HD? нет, SD
            item("2", hasSd = false, hasHd = true, hasFullHd = true),
            item("3", hasSd = true), // уже скачивается/активна
            item("4", type = ReleaseEpisodeItemType.RUTUBE, hasSd = false),
            item("5", type = ReleaseEpisodeItemType.SOURCE, hasSd = false),
        )
        val online = listOf(
            episode("1", sd = "https://cdn/1_480.m3u8", hd = null),
            episode("2", sd = null, hd = "https://cdn/2_720.m3u8", fullHd = "https://cdn/2_1080.m3u8"),
            episode("3", sd = "https://cdn/3_480.m3u8"),
        ).associateBy { it.id }

        val plans = planReleaseBatchDownloads(
            episodes = episodes,
            preferred = PlayerQuality.FULLHD,
            kodikLinks = emptyMap(),
            onlineEpisodes = online,
            skipEpisodeIds = setOf(id("3")),
        )

        assertEquals(
            listOf(
                BatchDownloadPlan.Online(id("1"), PlayerQuality.SD, "https://cdn/1_480.m3u8"),
                BatchDownloadPlan.Online(id("2"), PlayerQuality.FULLHD, "https://cdn/2_1080.m3u8"),
            ),
            plans,
        )
    }

    @Test
    fun `plans kodik episodes by links and skips missing blank and existing`() {
        val episodes = listOf(
            item("k1", type = ReleaseEpisodeItemType.KODIK, hasSd = false),
            item("k2", type = ReleaseEpisodeItemType.KODIK, hasSd = false),
            item("k3", type = ReleaseEpisodeItemType.KODIK, hasSd = false),
            item("k4", type = ReleaseEpisodeItemType.KODIK, hasSd = false),
        )
        val links = mapOf(
            id("k1") to "https://kodik/seria/1",
            id("k2") to " ",
            id("k3") to "https://kodik/seria/3",
        )

        val plans = planReleaseBatchDownloads(
            episodes = episodes,
            preferred = PlayerQuality.HD,
            kodikLinks = links,
            onlineEpisodes = emptyMap(),
            skipEpisodeIds = setOf(id("k3")),
        )

        assertEquals(
            listOf(BatchDownloadPlan.Kodik(id("k1"), "https://kodik/seria/1")),
            plans,
        )
    }

    @Test
    fun `online episode without matching url in release is skipped`() {
        val plans = planReleaseBatchDownloads(
            episodes = listOf(item("1", hasSd = true)),
            preferred = PlayerQuality.HD,
            kodikLinks = emptyMap(),
            onlineEpisodes = mapOf(id("1") to episode("1", sd = null)),
            skipEpisodeIds = emptySet(),
        )
        assertTrue(plans.isEmpty())
    }
}
