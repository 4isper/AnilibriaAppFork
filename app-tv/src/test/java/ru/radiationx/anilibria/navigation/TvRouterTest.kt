package ru.radiationx.anilibria.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.anilibria.screen.ConfigScreen
import ru.radiationx.anilibria.screen.DetailsScreen
import ru.radiationx.anilibria.screen.MainPagesScreen
import ru.radiationx.anilibria.screen.PlayerScreen
import ru.radiationx.anilibria.screen.SearchScreen
import ru.radiationx.data.entity.domain.types.ReleaseId

class TvRouterTest {

    @Test
    fun `starts empty`() {
        val router = TvRouter()
        assertTrue(router.stack.isEmpty())
        assertNull(router.current)
    }

    @Test
    fun `navigateTo appends entries with unique ids`() {
        val router = TvRouter()
        val main = MainPagesScreen()
        val search = SearchScreen()
        val player = PlayerScreen(ReleaseId(1), null)

        router.navigateTo(main)
        router.navigateTo(search)
        router.navigateTo(player)

        assertEquals(listOf(main, search, player), router.stack.map { it.screen })
        assertEquals(player, router.current)
        assertEquals(3, router.stack.map { it.id }.distinct().size)
    }

    @Test
    fun `replaceScreen keeps entry id and replaces top`() {
        val router = TvRouter()
        router.navigateTo(MainPagesScreen())
        router.navigateTo(SearchScreen())
        val topId = router.stack.last().id

        val details = DetailsScreen(ReleaseId(42))
        router.replaceScreen(details)

        assertEquals(2, router.stack.size)
        assertEquals(topId, router.stack.last().id)
        assertEquals(details, router.current)
    }

    @Test
    fun `replaceScreen on empty stack adds entry`() {
        val router = TvRouter()
        val screen = SearchScreen()

        router.replaceScreen(screen)

        assertEquals(1, router.stack.size)
        assertEquals(screen, router.current)
    }

    @Test
    fun `newRootScreen clears stack`() {
        val router = TvRouter()
        router.navigateTo(MainPagesScreen())
        router.navigateTo(SearchScreen())
        val oldIds = router.stack.map { it.id }

        val root = ConfigScreen()
        router.newRootScreen(root)

        assertEquals(listOf(root), router.stack.map { it.screen })
        assertEquals(1, router.stack.size)
        assertNotEquals(oldIds.last(), router.stack.single().id)
    }

    @Test
    fun `exit pops top until root`() {
        val router = TvRouter()
        val main = MainPagesScreen()
        val search = SearchScreen()
        val details = DetailsScreen(ReleaseId(1))
        router.navigateTo(main)
        router.navigateTo(search)
        router.navigateTo(details)

        router.exit()
        assertEquals(search, router.current)

        router.exit()
        assertEquals(main, router.current)

        router.exit()
        assertEquals(main, router.current)
        assertEquals(1, router.stack.size)
    }

    @Test
    fun `backTo pops screens above matching one`() {
        val router = TvRouter()
        val main = MainPagesScreen()
        val search = SearchScreen()
        val details = DetailsScreen(ReleaseId(1))
        router.navigateTo(main)
        router.navigateTo(search)
        router.navigateTo(details)

        router.backTo(search)

        assertEquals(listOf(main, search), router.stack.map { it.screen })
        assertEquals(search, router.current)
    }

    @Test
    fun `backTo with unknown screen does nothing`() {
        val router = TvRouter()
        val main = MainPagesScreen()
        val search = SearchScreen()
        router.navigateTo(main)
        router.navigateTo(search)

        router.backTo(DetailsScreen(ReleaseId(99)))

        assertEquals(listOf(main, search), router.stack.map { it.screen })
    }

    @Test
    fun `resetToRoot keeps only first entry with same id`() {
        val router = TvRouter()
        val main = MainPagesScreen()
        router.navigateTo(main)
        router.navigateTo(SearchScreen())
        router.navigateTo(DetailsScreen(ReleaseId(1)))
        val rootEntry = router.stack.first()

        router.resetToRoot()

        assertEquals(listOf(rootEntry), router.stack.toList())
        assertEquals(main, router.current)
    }

    @Test
    fun `resetToRoot on empty stack does nothing`() {
        val router = TvRouter()
        router.resetToRoot()
        assertTrue(router.stack.isEmpty())
    }

    @Test
    fun `restore replaces stack and continues id sequence`() {
        val router = TvRouter()
        router.navigateTo(MainPagesScreen())

        router.restore(
            listOf(
                TvStackEntry(5L, MainPagesScreen()),
                TvStackEntry(9L, SearchScreen()),
            ),
        )

        assertEquals(2, router.stack.size)
        assertTrue(router.current is SearchScreen)

        router.navigateTo(DetailsScreen(ReleaseId(1)))
        assertEquals(10L, router.stack.last().id)
    }

    @Test
    fun `restore empty stack resets next id`() {
        val router = TvRouter()
        router.navigateTo(MainPagesScreen())
        router.navigateTo(SearchScreen())

        router.restore(emptyList())
        assertTrue(router.stack.isEmpty())

        router.navigateTo(MainPagesScreen())
        assertEquals(1L, router.stack.single().id)
    }
}
