package ru.radiationx.anilibria.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.anilibria.common.fragment.GuidedRouter
import ru.radiationx.anilibria.screen.AuthCredentialsGuidedScreen
import ru.radiationx.anilibria.screen.AuthGuidedScreen
import ru.radiationx.anilibria.screen.AuthOtpGuidedScreen
import ru.radiationx.anilibria.screen.ConfigScreen
import ru.radiationx.anilibria.screen.DetailOtherGuidedScreen
import ru.radiationx.anilibria.screen.DetailsScreen
import ru.radiationx.anilibria.screen.MainPagesScreen
import ru.radiationx.anilibria.screen.PlayerEndEpisodeGuidedScreen
import ru.radiationx.anilibria.screen.PlayerEndSeasonGuidedScreen
import ru.radiationx.anilibria.screen.PlayerEpisodesGuidedScreen
import ru.radiationx.anilibria.screen.PlayerQualityGuidedScreen
import ru.radiationx.anilibria.screen.PlayerScreen
import ru.radiationx.anilibria.screen.PlayerSpeedGuidedScreen
import ru.radiationx.anilibria.screen.ScheduleScreen
import ru.radiationx.anilibria.screen.SearchCompletedGuidedScreen
import ru.radiationx.anilibria.screen.SearchGenreGuidedScreen
import ru.radiationx.anilibria.screen.SearchScreen
import ru.radiationx.anilibria.screen.SearchSeasonGuidedScreen
import ru.radiationx.anilibria.screen.SearchSortGuidedScreen
import ru.radiationx.anilibria.screen.SearchYearGuidedScreen
import ru.radiationx.anilibria.screen.SuggestionsScreen
import ru.radiationx.anilibria.screen.UpdateScreen
import ru.radiationx.anilibria.screen.UpdateSourceScreen
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

class TvNavigationStateTest {

    @Test
    fun `round-trips all main screens with ids`() {
        val router = TvRouter()
        router.restore(
            listOf(
                TvStackEntry(3L, ConfigScreen()),
                TvStackEntry(7L, MainPagesScreen()),
                TvStackEntry(8L, DetailsScreen(ReleaseId(42))),
                TvStackEntry(15L, PlayerScreen(ReleaseId(42), EpisodeId("ep-1", ReleaseId(42)))),
                TvStackEntry(16L, SearchScreen()),
                TvStackEntry(20L, ScheduleScreen()),
                TvStackEntry(21L, SuggestionsScreen()),
                TvStackEntry(22L, UpdateScreen()),
                TvStackEntry(30L, PlayerScreen(ReleaseId(5), null)),
            ),
        )
        val guidedRouter = GuidedRouter()

        val decoded = TvNavigationState.decode(TvNavigationState.encode(router, guidedRouter))
        assertNotNull(decoded)
        val stack = decoded!!.mainStack
        assertEquals(listOf(3L, 7L, 8L, 15L, 16L, 20L, 21L, 22L, 30L), stack.map { it.id })
        assertTrue(decoded.guidedStack.isEmpty())

        assertTrue(stack[0].screen is ConfigScreen)
        assertTrue(stack[1].screen is MainPagesScreen)
        val details = stack[2].screen as DetailsScreen
        assertEquals(ReleaseId(42), details.releaseId)
        val playerWithEpisode = stack[3].screen as PlayerScreen
        assertEquals(ReleaseId(42), playerWithEpisode.releaseId)
        assertEquals(EpisodeId("ep-1", ReleaseId(42)), playerWithEpisode.episodeId)
        assertTrue(stack[4].screen is SearchScreen)
        assertTrue(stack[5].screen is ScheduleScreen)
        assertTrue(stack[6].screen is SuggestionsScreen)
        assertTrue(stack[7].screen is UpdateScreen)
        val playerWithoutEpisode = stack[8].screen as PlayerScreen
        assertEquals(ReleaseId(5), playerWithoutEpisode.releaseId)
        assertNull(playerWithoutEpisode.episodeId)
    }

    @Test
    fun `round-trips all guided screens`() {
        val router = TvRouter()
        val guidedRouter = GuidedRouter()
        val episodeId = EpisodeId("ep-2", ReleaseId(3))
        val trickyValues = listOf("2026", "Сезон: осень, 2027 100%", "a:b,c%d\ne")
        guidedRouter.restore(
            listOf(
                GuidedStackEntry(1L, AuthGuidedScreen()),
                GuidedStackEntry(2L, AuthCredentialsGuidedScreen()),
                GuidedStackEntry(3L, AuthOtpGuidedScreen()),
                GuidedStackEntry(4L, UpdateSourceScreen()),
                GuidedStackEntry(5L, DetailOtherGuidedScreen(ReleaseId(9))),
                GuidedStackEntry(6L, SearchYearGuidedScreen(trickyValues)),
                GuidedStackEntry(7L, SearchSeasonGuidedScreen(listOf("Осень", "Зима"))),
                GuidedStackEntry(8L, SearchGenreGuidedScreen(listOf("Экшен", "Комедия", "Фэнтези"))),
                GuidedStackEntry(9L, SearchSortGuidedScreen(SearchForm.Sort.DATE)),
                GuidedStackEntry(10L, SearchCompletedGuidedScreen(true)),
                GuidedStackEntry(11L, SearchCompletedGuidedScreen(false)),
                GuidedStackEntry(12L, PlayerQualityGuidedScreen(ReleaseId(3), episodeId)),
                GuidedStackEntry(13L, PlayerSpeedGuidedScreen(ReleaseId(3), episodeId)),
                GuidedStackEntry(14L, PlayerEpisodesGuidedScreen(ReleaseId(3), episodeId)),
                GuidedStackEntry(15L, PlayerEndEpisodeGuidedScreen(ReleaseId(3), episodeId)),
                GuidedStackEntry(16L, PlayerEndSeasonGuidedScreen(ReleaseId(3), null)),
            ),
        )

        val decoded = TvNavigationState.decode(TvNavigationState.encode(router, guidedRouter))
        assertNotNull(decoded)
        assertTrue(decoded!!.mainStack.isEmpty())
        val stack = decoded.guidedStack
        assertEquals((1L..16L).toList(), stack.map { it.id })

        assertTrue(stack[0].screen is AuthGuidedScreen)
        assertTrue(stack[1].screen is AuthCredentialsGuidedScreen)
        assertTrue(stack[2].screen is AuthOtpGuidedScreen)
        assertTrue(stack[3].screen is UpdateSourceScreen)
        assertEquals(ReleaseId(9), (stack[4].screen as DetailOtherGuidedScreen).releaseId)
        assertEquals(trickyValues, (stack[5].screen as SearchYearGuidedScreen).values)
        assertEquals(listOf("Осень", "Зима"), (stack[6].screen as SearchSeasonGuidedScreen).values)
        assertEquals(
            listOf("Экшен", "Комедия", "Фэнтези"),
            (stack[7].screen as SearchGenreGuidedScreen).values,
        )
        assertEquals(SearchForm.Sort.DATE, (stack[8].screen as SearchSortGuidedScreen).sort)
        assertEquals(true, (stack[9].screen as SearchCompletedGuidedScreen).onlyCompleted)
        assertEquals(false, (stack[10].screen as SearchCompletedGuidedScreen).onlyCompleted)

        val quality = stack[11].screen as PlayerQualityGuidedScreen
        assertEquals(ReleaseId(3), quality.releaseId)
        assertEquals(episodeId, quality.episodeId)
        val speed = stack[12].screen as PlayerSpeedGuidedScreen
        assertEquals(episodeId, speed.episodeId)
        val episodes = stack[13].screen as PlayerEpisodesGuidedScreen
        assertEquals(episodeId, episodes.episodeId)
        val endEpisode = stack[14].screen as PlayerEndEpisodeGuidedScreen
        assertEquals(episodeId, endEpisode.episodeId)
        val endSeason = stack[15].screen as PlayerEndSeasonGuidedScreen
        assertEquals(ReleaseId(3), endSeason.releaseId)
        assertNull(endSeason.episodeId)
    }

    @Test
    fun `round-trips empty routers`() {
        val decoded = TvNavigationState.decode(TvNavigationState.encode(TvRouter(), GuidedRouter()))
        assertNotNull(decoded)
        assertTrue(decoded!!.mainStack.isEmpty())
        assertTrue(decoded.guidedStack.isEmpty())
    }

    @Test
    fun `decode rejects blank and unknown versions`() {
        assertNull(TvNavigationState.decode(""))
        assertNull(TvNavigationState.decode("   "))
        assertNull(TvNavigationState.decode("v2\nM:1:main_pages"))
        assertNull(TvNavigationState.decode("garbage"))
    }

    @Test
    fun `decode skips unknown and malformed entries`() {
        val state = listOf(
            "v1",
            "M:1:unknown_screen",
            "M:2:details:not_a_number",
            "M:3:main_pages",
            "G:4:some_future_screen",
            "G:5:search_sort:UNKNOWN_SORT",
            "G:6:search_completed:true",
            "M:bad_id:search",
            "M:7",
        ).joinToString("\n")

        val decoded = TvNavigationState.decode(state)
        assertNotNull(decoded)
        assertEquals(listOf(3L), decoded!!.mainStack.map { it.id })
        assertTrue(decoded.mainStack.single().screen is MainPagesScreen)
        assertEquals(listOf(6L), decoded.guidedStack.map { it.id })
        assertEquals(true, (decoded.guidedStack.single().screen as SearchCompletedGuidedScreen).onlyCompleted)
    }

    @Test
    fun `encoding refuses line injection through screen values`() {
        val guidedRouter = GuidedRouter()
        guidedRouter.restore(
            listOf(
                GuidedStackEntry(
                    1L,
                    SearchGenreGuidedScreen(listOf("value\nM:99:main_pages")),
                ),
            ),
        )
        val encoded = TvNavigationState.encode(TvRouter(), guidedRouter)
        assertEquals(2, encoded.lines().size)

        val decoded = TvNavigationState.decode(encoded)
        assertNotNull(decoded)
        assertEquals(
            listOf("value\nM:99:main_pages"),
            (decoded!!.guidedStack.single().screen as SearchGenreGuidedScreen).values,
        )
    }
}
