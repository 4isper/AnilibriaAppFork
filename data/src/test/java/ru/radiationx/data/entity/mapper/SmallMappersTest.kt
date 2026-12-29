package ru.radiationx.data.entity.mapper

import com.squareup.moshi.Moshi
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.entity.domain.feed.ScheduleItem
import ru.radiationx.data.entity.domain.other.LinkMenuItem
import ru.radiationx.data.entity.domain.page.VkComments
import ru.radiationx.data.entity.domain.release.GenreItem
import ru.radiationx.data.entity.domain.release.YearItem
import ru.radiationx.data.entity.domain.team.Team
import ru.radiationx.data.entity.domain.team.TeamRole
import ru.radiationx.data.entity.domain.team.TeamUser
import ru.radiationx.data.entity.domain.team.Teams
import ru.radiationx.data.entity.domain.types.FeedId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.domain.types.YoutubeId
import ru.radiationx.data.entity.response.PaginatedResponse
import ru.radiationx.data.entity.response.feed.FeedResponse
import ru.radiationx.data.entity.response.other.LinkMenuResponse
import ru.radiationx.data.entity.response.page.VkCommentsResponse
import ru.radiationx.data.entity.response.release.ReleaseResponse
import ru.radiationx.data.entity.response.schedule.ScheduleDayResponse
import ru.radiationx.data.entity.response.search.SuggestionResponse
import ru.radiationx.data.entity.response.team.TeamResponse
import ru.radiationx.data.entity.response.team.TeamRoleResponse
import ru.radiationx.data.entity.response.team.TeamUserResponse
import ru.radiationx.data.entity.response.team.TeamsResponse
import ru.radiationx.data.entity.response.youtube.YoutubeResponse
import ru.radiationx.data.system.ApiUtils
import java.util.Calendar
import java.util.Date

class SmallMappersTest {

    private val apiUtils = mockk<ApiUtils>()
    private val apiConfig = mockk<ApiConfig>()
    private val moshi = Moshi.Builder().build()

    @Before
    fun setUp() {
        every { apiConfig.baseImagesUrl } returns "https://img"
        every { apiConfig.siteUrl } returns "https://site"
        every { apiUtils.escapeHtml(any()) } answers {
            firstArg<String?>()?.replace("&", "&amp;")
        }
        every { apiUtils.escapeHtml(null) } returns null
    }

    private fun minimalReleaseJson(id: Int = 5, code: String = "rel") =
        """{"id":$id,"code":"$code","names":["A & B","Alt"],"poster":"/p.jpg","series":"1"}"""

    private fun parseRelease(json: String = minimalReleaseJson()): ReleaseResponse =
        requireNotNull(moshi.adapter(ReleaseResponse::class.java).fromJson(json))

    @Test
    fun `suggestion and release suggestion map names, ids and posters`() {
        val suggestion = SuggestionResponse(
            id = 7,
            code = "sug",
            names = listOf("A & B", "Alt"),
            poster = "/poster.jpg",
        ).toDomain(apiUtils, apiConfig)
        assertEquals(ReleaseId(7), suggestion.id)
        assertEquals(ReleaseCode("sug"), suggestion.code)
        assertEquals(listOf("A &amp; B", "Alt"), suggestion.names)
        assertEquals("https://img/poster.jpg", suggestion.poster)

        val releaseSuggestion = parseRelease().toSuggestionDomain(apiUtils, apiConfig)
        assertEquals(ReleaseId(5), releaseSuggestion.id)
        assertEquals(ReleaseCode("rel"), releaseSuggestion.code)
        assertEquals(listOf("A &amp; B", "Alt"), releaseSuggestion.names)
        assertEquals("https://img/p.jpg", releaseSuggestion.poster)

        val noNames = parseRelease("""{"id":6,"code":"empty","poster":null}""")
            .toSuggestionDomain(apiUtils, apiConfig)
        assertTrue(noNames.names.isEmpty())
        assertNull(noNames.poster)
    }

    @Test
    fun `year and genre items capitalize title but keep value`() {
        assertEquals(YearItem("2024", "2024"), "2024".toYearItem())
        assertEquals(GenreItem("Экшен", "экшен"), "экшен".toGenreItem())
        assertEquals(GenreItem("Комедия", "комедия"), "комедия".toGenreItem())
    }

    @Test
    fun `youtube response maps title image and counters`() {
        val result = YoutubeResponse(
            id = 10,
            title = "A & B",
            image = "/thumb.jpg",
            vid = "vid10",
            views = 100,
            comments = 5,
            timestamp = 12345,
        ).toDomain(apiUtils, apiConfig)

        assertEquals(YoutubeId(10), result.id)
        assertEquals("A &amp; B", result.title)
        assertEquals("https://img/thumb.jpg", result.image)
        assertEquals("vid10", result.vid)
        assertEquals(100, result.views)
        assertEquals(5, result.comments)
        assertEquals(12345, result.timestamp)
        assertEquals("https://www.youtube.com/watch?v=vid10", result.link)
    }

    @Test
    fun `feed response maps release and youtube combinations`() {
        val release = parseRelease()
        val youtube = YoutubeResponse(10, "YT", "/t.jpg", "v", 1, 2, 3)

        val full = FeedResponse(release = release, youtube = youtube).toDomain(apiUtils, apiConfig)
        assertEquals(FeedId(ReleaseId(5), YoutubeId(10)), full.id)
        assertEquals("A &amp; B", full.release?.names?.first())
        assertEquals("YT", full.youtube?.title)

        val releaseOnly = FeedResponse(release = release, youtube = null).toDomain(apiUtils, apiConfig)
        assertEquals(FeedId(ReleaseId(5), null), releaseOnly.id)
        assertNull(releaseOnly.youtube)

        val youtubeOnly = FeedResponse(release = null, youtube = youtube).toDomain(apiUtils, apiConfig)
        assertEquals(FeedId(null, YoutubeId(10)), youtubeOnly.id)
        assertNull(youtubeOnly.release)

        val empty = FeedResponse().toDomain(apiUtils, apiConfig)
        assertEquals(FeedId(null, null), empty.id)
        assertNull(empty.release)
        assertNull(empty.youtube)
    }

    @Test
    fun `schedule day response maps calendar day and releases`() {
        val release = parseRelease()
        val day = ScheduleDayResponse(day = "1", items = listOf(release)).toDomain(apiUtils, apiConfig)

        assertEquals(Calendar.MONDAY, day.day)
        assertEquals(1, day.items.size)
        val item: ScheduleItem = day.items.single()
        assertEquals(ReleaseId(5), item.releaseItem.id)
        assertEquals(false, item.completed)

        val sunday = ScheduleDayResponse(day = "7", items = emptyList()).toDomain(apiUtils, apiConfig)
        assertEquals(Calendar.SUNDAY, sunday.day)
        assertTrue(sunday.items.isEmpty())
    }

    @Test
    fun `pagination response maps items and nullable metadata`() {
        val response = PaginatedResponse(
            data = listOf("a", "b"),
            meta = PaginatedResponse.PaginationResponse(page = 1, allPages = 3, perPage = 2, allItems = 5),
        )
        val mapped = response.toDomain { it.uppercase() }
        assertEquals(listOf("A", "B"), mapped.data)
        assertEquals(1, mapped.page)
        assertEquals(3, mapped.allPages)
        assertEquals(2, mapped.perPage)
        assertEquals(5, mapped.allItems)

        val empty = PaginatedResponse(
            data = emptyList<String>(),
            meta = PaginatedResponse.PaginationResponse(page = null, allPages = null, perPage = null, allItems = null),
        ).toDomain { it }
        assertTrue(empty.data.isEmpty())
        assertNull(empty.page)
        assertNull(empty.allPages)
        assertNull(empty.perPage)
        assertNull(empty.allItems)
    }

    @Test
    fun `menu response maps all fields`() {
        val item = LinkMenuResponse(
            title = "VK",
            absoluteLink = "https://vk.com",
            sitePagePath = null,
            icon = "vk",
        ).toDomain()
        assertEquals(LinkMenuItem("VK", "https://vk.com", null, "vk"), item)

        val page = LinkMenuResponse("О проекте", null, "about", null).toDomain()
        assertEquals(LinkMenuItem("О проекте", null, "about", null), page)
    }

    @Test
    fun `other mapper converts comments, base urls and seconds`() {
        val comments = VkCommentsResponse(baseUrl = "https://vk.com/", script = "script.js").toDomain()
        assertEquals("https://vk.com/", comments.baseUrl)
        assertEquals("script.js", comments.script)

        assertEquals("https://site/path", "/path".appendBaseUrl("https://site"))
        assertEquals(5_000L, 5.secToMillis())
        assertEquals(Date(5_000L), 5.secToDate())
    }

    @Test
    fun `teams mapper maps roles with null colors`() {
        val response = TeamsResponse(
            headerRoles = listOf(TeamRoleResponse("Главный", null)),
            teams = listOf(
                TeamResponse(
                    title = "Команда",
                    description = "Описание",
                    users = listOf(
                        TeamUserResponse(
                            nickname = "Alice",
                            roles = listOf(TeamRoleResponse("Админ", null)),
                            isIntern = true,
                            isVacation = false,
                        )
                    ),
                )
            ),
        )

        assertEquals(
            Teams(
                headerRoles = listOf(TeamRole("Главный", null)),
                teams = listOf(
                    Team(
                        title = "Команда",
                        description = "Описание",
                        users = listOf(
                            TeamUser(
                                nickname = "Alice",
                                roles = listOf(TeamRole("Админ", null)),
                                isIntern = true,
                                isVacation = false,
                            )
                        ),
                    )
                ),
            ),
            response.toDomain()
        )
    }
}
