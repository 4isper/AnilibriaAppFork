package ru.radiationx.data.entity.mapper

import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Members
import ru.radiationx.data.entity.domain.release.RandomRelease
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.data.entity.response.release.BlockedInfoResponse
import ru.radiationx.data.entity.response.release.EpisodeResponse
import ru.radiationx.data.entity.response.release.ExternalEpisodeResponse
import ru.radiationx.data.entity.response.release.ExternalPlaylistResponse
import ru.radiationx.data.entity.response.release.FavoriteInfoResponse
import ru.radiationx.data.entity.response.release.FranchiseInfoResponse
import ru.radiationx.data.entity.response.release.FranchiseReleaseResponse
import ru.radiationx.data.entity.response.release.FranchiseResponse
import ru.radiationx.data.entity.response.release.MembersResponse
import ru.radiationx.data.entity.response.release.RandomReleaseResponse
import ru.radiationx.data.entity.response.release.ReleaseResponse
import ru.radiationx.data.entity.response.release.SourceTypesResponse
import ru.radiationx.data.entity.response.release.TorrentResponse
import ru.radiationx.data.system.ApiUtils

class ReleaseMapperTest {

    private val apiUtils = mockk<ApiUtils>()
    private val apiConfig = mockk<ApiConfig>()

    @Before
    fun setUp() {
        every { apiConfig.baseImagesUrl } returns "https://img"
        every { apiConfig.siteUrl } returns "https://site"
        every { apiUtils.escapeHtml(any()) } answers {
            firstArg<String?>()?.replace("&", "&amp;")
        }
        every { apiUtils.escapeHtml(null) } returns null
    }

    private fun releaseResponse(
        id: Int = 10,
        code: String = "code",
        names: List<String>? = listOf("Тайтл & Ко", "Title"),
        poster: String? = "/poster.png",
        episodes: List<EpisodeResponse>? = null,
        externalPlaylists: List<ExternalPlaylistResponse>? = null,
        torrents: List<TorrentResponse>? = null,
        franchises: List<FranchiseResponse>? = null,
    ) = ReleaseResponse(
        id = id,
        code = code,
        names = names,
        series = "2",
        poster = poster,
        torrentUpdate = 123,
        status = "Выходит",
        statusCode = "1",
        type = "TV",
        genres = listOf("Экшен"),
        voices = listOf("AniDUB"),
        members = MembersResponse(
            timing = listOf("Timing"),
            voicing = listOf("Voice"),
            editing = listOf("Edit"),
            decorating = listOf("Decor"),
            translating = listOf("Trans"),
        ),
        year = "2020",
        season = "Весна",
        day = "1",
        description = "  Описание  ",
        announce = "  Анонс  ",
        favorite = FavoriteInfoResponse(rating = 8, isAdded = true),
        franchises = franchises,
        showDonateDialog = true,
        blockedInfo = BlockedInfoResponse(isBlocked = true, reason = "Причина"),
        moonwalkLink = "https://moonwalk",
        episodes = episodes,
        externalPlaylists = externalPlaylists,
        torrents = torrents,
    )

    @Test
    fun `random release maps code`() {
        assertEquals(RandomRelease(ReleaseCode("random")), RandomReleaseResponse("random").toDomain())
    }

    @Test
    fun `full release response maps all fields including children`() {
        val release = releaseResponse(
            episodes = listOf(
                EpisodeResponse(
                    id = 1f,
                    title = "Серия 1",
                    name = null,
                    urlSd = "//sd",
                    urlHd = "//hd",
                    urlFullHd = "//fhd",
                    srcUrlSd = "//src-sd",
                    srcUrlHd = "//src-hd",
                    srcUrlFullHd = "//src-fhd",
                    updatedAt = 10,
                    skips = null,
                    sources = SourceTypesResponse(isAnilibria = true, isRutube = true),
                    rutubeId = "rt-1",
                )
            ),
            externalPlaylists = listOf(
                ExternalPlaylistResponse(
                    tag = "ext",
                    title = "Плеер",
                    actionText = "Смотреть",
                    episodes = listOf(
                        ExternalEpisodeResponse(id = 1f, title = "Внешняя", url = "https://ext/1")
                    ),
                )
            ),
            torrents = listOf(
                TorrentResponse(
                    id = 77,
                    hash = "hash",
                    leechers = 5,
                    seeders = 6,
                    completed = 7,
                    quality = "720p",
                    series = "1-12",
                    size = 1024L,
                    url = "/torrent.torrent",
                    date = 1_700_000_000,
                )
            ),
            franchises = listOf(
                FranchiseResponse(
                    info = FranchiseInfoResponse(id = "f1", name = "Франшиза"),
                    releases = listOf(
                        FranchiseReleaseResponse(
                            id = 21,
                            name = "Часть 1",
                            ename = "Part 1",
                            aname = "Альт",
                            alias = "part-1",
                        ),
                        FranchiseReleaseResponse(
                            id = 22,
                            name = "Часть 2",
                            ename = "Part 2",
                            aname = null,
                            alias = "part-2",
                        ),
                    ),
                )
            ),
        ).toDomain(apiUtils, apiConfig)

        val releaseId = ReleaseId(10)
        assertEquals(releaseId, release.id)
        assertEquals(ReleaseCode("code"), release.code)
        assertEquals(listOf("Тайтл &amp; Ко", "Title"), release.names)
        assertEquals("2", release.series)
        assertEquals("https://img/poster.png", release.poster)
        assertEquals(123, release.torrentUpdate)
        assertEquals("Выходит", release.status)
        assertEquals("1", release.statusCode)
        assertEquals(listOf("TV"), release.types)
        assertEquals(listOf("Экшен"), release.genres)
        assertEquals(listOf("AniDUB"), release.voices)
        assertEquals(
            Members(
                timing = listOf("Timing"),
                voicing = listOf("Voice"),
                editing = listOf("Edit"),
                decorating = listOf("Decor"),
                translating = listOf("Trans"),
            ),
            release.members
        )
        assertEquals("2020", release.year)
        assertEquals("Весна", release.season)
        assertEquals(listOf("1"), release.days)
        assertEquals("Описание", release.description)
        assertEquals("Анонс", release.announce)
        assertEquals(FavoriteInfo(8, true), release.favoriteInfo)
        assertEquals("https://site/release/code.html", release.link)
        assertEquals(1, release.franchises.size)
        assertEquals("f1", release.franchises.single().info.id)
        assertEquals("Франшиза", release.franchises.single().info.name)
        assertEquals(listOf(ReleaseId(21), ReleaseId(22)), release.franchises.single().releases.map { it.id })
        assertEquals(listOf("Часть 1", "Part 1", "Альт"), release.franchises.single().releases[0].names)
        assertEquals(listOf("Часть 2", "Part 2"), release.franchises.single().releases[1].names)
        assertEquals(ReleaseCode("part-1"), release.franchises.single().releases[0].code)
        assertTrue(release.showDonateDialog)
        assertEquals(BlockedInfo(true, "Причина"), release.blockedInfo)
        assertEquals("https://moonwalk", release.moonwalkLink)

        val episode = release.episodes.single()
        assertEquals(EpisodeId("1", releaseId), episode.id)
        assertEquals("Серия 1", episode.title)
        assertEquals("//sd", episode.qualityInfo.urlSd)
        assertEquals("//hd", episode.qualityInfo.urlHd)
        assertEquals("//fhd", episode.qualityInfo.urlFullHd)
        assertEquals(10_000L, episode.updatedAt?.time)

        val source = release.sourceEpisodes.single()
        assertEquals(EpisodeId("1", releaseId), source.id)
        assertEquals("//src-sd", source.qualityInfo.urlSd)
        assertEquals("//src-hd", source.qualityInfo.urlHd)
        assertEquals("//src-fhd", source.qualityInfo.urlFullHd)

        val rutube = release.rutubePlaylist.single()
        assertEquals(EpisodeId("1", releaseId), rutube.id)
        assertEquals("rt-1", rutube.rutubeId)
        assertEquals("https://rutube.ru/play/embed/rt-1", rutube.url)

        assertEquals(1, release.externalPlaylists.size)
        assertEquals("ext", release.externalPlaylists.single().tag)
        assertEquals("https://ext/1", release.externalPlaylists.single().episodes.single().url)

        val torrent = release.torrents.single()
        assertEquals(TorrentId(77, releaseId), torrent.id)
        assertEquals("hash", torrent.hash)
        assertEquals(5, torrent.leechers)
        assertEquals(6, torrent.seeders)
        assertEquals(7, torrent.completed)
        assertEquals("720p", torrent.quality)
        assertEquals("1-12", torrent.series)
        assertEquals(1024L, torrent.size)
        assertEquals("https://img/torrent.torrent", torrent.url)
        assertEquals(1_700_000_000_000L, torrent.date?.time)
    }

    @Test
    fun `minimal release response applies defaults`() {
        val release = ReleaseResponse(
            id = 5,
            code = "min",
            names = null,
            series = null,
            poster = null,
            torrentUpdate = null,
            status = null,
            statusCode = null,
            type = null,
            genres = null,
            voices = null,
            members = null,
            year = null,
            season = null,
            day = null,
            description = null,
            announce = null,
            favorite = null,
            franchises = null,
            showDonateDialog = null,
            blockedInfo = null,
            moonwalkLink = null,
            episodes = null,
            externalPlaylists = null,
            torrents = null,
        ).toDomain(apiUtils, apiConfig)

        assertEquals(ReleaseId(5), release.id)
        assertEquals(ReleaseCode("min"), release.code)
        assertTrue(release.names.isEmpty())
        assertNull(release.poster)
        assertEquals(0, release.torrentUpdate)
        assertTrue(release.types.isEmpty())
        assertTrue(release.genres.isEmpty())
        assertTrue(release.voices.isEmpty())
        assertNull(release.members)
        assertTrue(release.days.isEmpty())
        assertNull(release.description)
        assertNull(release.announce)
        assertEquals(FavoriteInfo(0, false), release.favoriteInfo)
        assertEquals("https://site/release/min.html", release.link)
        assertTrue(release.franchises.isEmpty())
        assertEquals(false, release.showDonateDialog)
        assertEquals(BlockedInfo(false, null), release.blockedInfo)
        assertTrue(release.episodes.isEmpty())
        assertTrue(release.sourceEpisodes.isEmpty())
        assertTrue(release.externalPlaylists.isEmpty())
        assertTrue(release.rutubePlaylist.isEmpty())
        assertTrue(release.torrents.isEmpty())
    }

    @Test
    fun `empty names and relative poster are mapped`() {
        every { apiUtils.escapeHtml(any()) } returns null
        val release = releaseResponse(
            names = emptyList(),
            poster = "/poster.png",
        ).toDomain(apiUtils, apiConfig)

        assertEquals("https://img/poster.png", release.poster)
        assertTrue(release.names.isEmpty())
    }

    @Test
    fun `feedback mappers map favorite blocked and members`() {
        assertEquals(FavoriteInfo(9, true), FavoriteInfoResponse(9, true).toDomain())
        assertEquals(BlockedInfo(true, "r"), BlockedInfoResponse(true, "r").toDomain())
        assertEquals(BlockedInfo(false, null), BlockedInfoResponse(false, null).toDomain())
        assertEquals(
            Members(listOf("a"), listOf("b"), listOf("c"), listOf("d"), listOf("e")),
            MembersResponse(listOf("a"), listOf("b"), listOf("c"), listOf("d"), listOf("e")).toDomain()
        )
    }
}
