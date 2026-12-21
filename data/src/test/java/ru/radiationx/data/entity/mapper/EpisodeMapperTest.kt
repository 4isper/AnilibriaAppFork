package ru.radiationx.data.entity.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.entity.domain.release.PlayerSkips
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.response.release.EpisodeResponse
import ru.radiationx.data.entity.response.release.ExternalEpisodeResponse
import ru.radiationx.data.entity.response.release.ExternalPlaylistResponse
import ru.radiationx.data.entity.response.release.PlayerSkipsResponse
import ru.radiationx.data.entity.response.release.SourceTypesResponse

class EpisodeMapperTest {

    private val releaseId = ReleaseId(10)

    private fun response(
        id: Float = 1f,
        title: String? = null,
        name: String? = null,
        sd: String? = null,
        hd: String? = null,
        fullHd: String? = null,
        srcSd: String? = null,
        srcHd: String? = null,
        srcFullHd: String? = null,
        updatedAt: Int? = null,
        skips: PlayerSkipsResponse? = null,
        sources: SourceTypesResponse? = null,
        rutubeId: String? = null,
    ) = EpisodeResponse(
        id = id,
        title = title,
        name = name,
        urlSd = sd,
        urlHd = hd,
        urlFullHd = fullHd,
        srcUrlSd = srcSd,
        srcUrlHd = srcHd,
        srcUrlFullHd = srcFullHd,
        updatedAt = updatedAt,
        skips = skips,
        sources = sources,
        rutubeId = rutubeId,
    )

    @Test
    fun `toOnlineDomain maps quality, updated date, combined title and skips`() {
        val result = response(
            id = 2.5f,
            title = "Серия 2",
            name = "Episode 2",
            sd = "//sd",
            hd = "//hd",
            fullHd = "//fhd",
            updatedAt = 100,
            skips = PlayerSkipsResponse(opening = listOf(10, 20), ending = listOf(30, 40)),
            sources = SourceTypesResponse(isRutube = false, isAnilibria = true),
        ).toOnlineDomain(releaseId)

        requireNotNull(result)
        assertEquals(EpisodeId("2.5", releaseId), result.id)
        assertEquals("Серия 2 • Episode 2", result.title)
        assertEquals(QualityInfo("//sd", "//hd", "//fhd"), result.qualityInfo)
        assertEquals(100_000L, result.updatedAt?.time)
        assertEquals(
            PlayerSkips(
                opening = PlayerSkips.Skip(10_000L, 20_000L),
                ending = PlayerSkips.Skip(30_000L, 40_000L),
            ),
            result.skips
        )
    }

    @Test
    fun `toOnlineDomain uses integer id, null title fallbacks and null skips`() {
        val result = response(
            id = 3f,
            name = "Только имя",
            sources = SourceTypesResponse(isRutube = null, isAnilibria = true),
        ).toOnlineDomain(releaseId)

        requireNotNull(result)
        assertEquals(EpisodeId("3", releaseId), result.id)
        assertEquals("Только имя", result.title)
        assertNull(result.updatedAt)
        assertNull(result.skips)
    }

    @Test
    fun `toOnlineDomain combines only title and returns null for missing sources`() {
        val onlyTitle = response(title = "Только тайтл", sources = SourceTypesResponse(isRutube = null, isAnilibria = true))
            .toOnlineDomain(releaseId)
        assertEquals("Только тайтл", onlyTitle?.title)
        assertNull(response(title = null, name = null, sources = SourceTypesResponse(isRutube = null, isAnilibria = true)).toOnlineDomain(releaseId)?.title)

        assertNull(response(sources = null).toOnlineDomain(releaseId))
        assertNull(response(sources = SourceTypesResponse(isRutube = true, isAnilibria = false)).toOnlineDomain(releaseId))
        assertNull(response(sources = SourceTypesResponse(isRutube = null, isAnilibria = null)).toOnlineDomain(releaseId))
    }

    @Test
    fun `player skips returns null for missing or incomplete bounds`() {
        assertNull(PlayerSkipsResponse(opening = null, ending = null).toDomain().opening)
        assertNull(PlayerSkipsResponse(opening = listOf(5), ending = emptyList()).toDomain().opening)
        assertNull(PlayerSkipsResponse(opening = listOf(5, 10), ending = listOf(15)).toDomain().ending)

        val skips = PlayerSkipsResponse(opening = listOf(1, 2), ending = listOf(3, 4)).toDomain()
        assertEquals(PlayerSkips.Skip(1_000L, 2_000L), skips.opening)
        assertEquals(PlayerSkips.Skip(3_000L, 4_000L), skips.ending)
    }

    @Test
    fun `toSourceDomain filters VK placeholder links and checks source type`() {
        val vkUrl = "https://vk.com/anilibria?w=wall-37468416_493445"
        val result = response(
            id = 4f,
            title = "Серия 4",
            srcSd = vkUrl,
            srcHd = "//src/hd",
            srcFullHd = null,
            updatedAt = 50,
            sources = SourceTypesResponse(isRutube = null, isAnilibria = true),
        ).toSourceDomain(releaseId)

        requireNotNull(result)
        assertEquals(EpisodeId("4", releaseId), result.id)
        assertEquals("Серия 4", result.title)
        assertEquals(50_000L, result.updatedAt?.time)
        assertEquals(QualityInfo(urlSd = null, urlHd = "//src/hd", urlFullHd = null), result.qualityInfo)

        assertNull(response(sources = SourceTypesResponse(isRutube = null, isAnilibria = false)).toSourceDomain(releaseId))
        assertNull(response(sources = null).toSourceDomain(releaseId))
    }

    @Test
    fun `toRutubeDomain requires rutube source and id`() {
        val result = response(
            id = 5f,
            title = "Серия 5",
            updatedAt = 20,
            sources = SourceTypesResponse(isRutube = true, isAnilibria = null),
            rutubeId = "rutube-id",
        ).toRutubeDomain(releaseId)

        requireNotNull(result)
        assertEquals(EpisodeId("5", releaseId), result.id)
        assertEquals("Серия 5", result.title)
        assertEquals(20_000L, result.updatedAt?.time)
        assertEquals("rutube-id", result.rutubeId)
        assertEquals("https://rutube.ru/play/embed/rutube-id", result.url)

        assertNull(
            response(sources = SourceTypesResponse(isRutube = true, isAnilibria = null), rutubeId = null).toRutubeDomain(releaseId)
        )
        assertNull(
            response(sources = SourceTypesResponse(isRutube = false, isAnilibria = null), rutubeId = "id").toRutubeDomain(releaseId)
        )
        assertNull(response(sources = null, rutubeId = "id").toRutubeDomain(releaseId))
    }

    @Test
    fun `external playlist and episode map with release scoped ids`() {
        val playlist = ExternalPlaylistResponse(
            tag = "sibnet",
            title = "Sibnet",
            actionText = "Открыть",
            episodes = listOf(
                ExternalEpisodeResponse(id = 1f, title = "Первая", url = "https://ext/1"),
                ExternalEpisodeResponse(id = 2.5f, title = null, url = null),
            ),
        ).toDomain(releaseId)

        assertEquals("sibnet", playlist.tag)
        assertEquals("Sibnet", playlist.title)
        assertEquals("Открыть", playlist.actionText)
        assertEquals(2, playlist.episodes.size)
        assertEquals(EpisodeId("1", releaseId), playlist.episodes[0].id)
        assertEquals("Первая", playlist.episodes[0].title)
        assertEquals("https://ext/1", playlist.episodes[0].url)
        assertEquals(EpisodeId("2.5", releaseId), playlist.episodes[1].id)
        assertNull(playlist.episodes[1].url)
        assertTrue(playlist.episodes[1].title == null)
    }
}
