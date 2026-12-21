package ru.radiationx.anilibria.common.fragment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.anilibria.navigation.GuidedStackEntry
import ru.radiationx.anilibria.screen.AuthCredentialsGuidedScreen
import ru.radiationx.anilibria.screen.AuthGuidedScreen
import ru.radiationx.anilibria.screen.PlayerQualityGuidedScreen
import ru.radiationx.anilibria.screen.SearchYearGuidedScreen
import ru.radiationx.data.entity.domain.types.ReleaseId

class GuidedRouterTest {

    @Test
    fun `starts empty`() {
        val router = GuidedRouter()
        assertTrue(router.stack.isEmpty())
        assertNull(router.current)
    }

    @Test
    fun `open appends entries with unique ids`() {
        val router = GuidedRouter()
        val auth = AuthGuidedScreen()
        val credentials = AuthCredentialsGuidedScreen()
        val year = SearchYearGuidedScreen(listOf("2026", "2027"))

        router.open(auth)
        router.open(credentials)
        router.navigateTo(year)

        assertEquals(listOf(auth, credentials, year), router.stack.map { it.screen })
        assertEquals(year, router.current)
        assertEquals(3, router.stack.map { it.id }.distinct().size)
    }

    @Test
    fun `replace swaps top screen and keeps id`() {
        val router = GuidedRouter()
        router.open(AuthGuidedScreen())
        router.open(AuthCredentialsGuidedScreen())
        val topId = router.stack.last().id

        val quality = PlayerQualityGuidedScreen(ReleaseId(7), null)
        router.replace(quality)

        assertEquals(2, router.stack.size)
        assertEquals(topId, router.stack.last().id)
        assertEquals(quality, router.current)
    }

    @Test
    fun `replace on empty stack behaves as open`() {
        val router = GuidedRouter()
        val screen = AuthGuidedScreen()

        router.replace(screen)

        assertEquals(1, router.stack.size)
        assertEquals(screen, router.current)
    }

    @Test
    fun `close pops top and ignores empty`() {
        val router = GuidedRouter()
        val auth = AuthGuidedScreen()
        router.open(auth)
        router.open(AuthCredentialsGuidedScreen())

        router.close()
        assertEquals(auth, router.current)

        router.close()
        assertTrue(router.stack.isEmpty())

        router.close()
        assertTrue(router.stack.isEmpty())
    }

    @Test
    fun `exit is alias for close`() {
        val router = GuidedRouter()
        val year = SearchYearGuidedScreen(emptyList())
        router.open(AuthGuidedScreen())
        router.open(year)

        router.exit()

        assertEquals(1, router.stack.size)
        assertTrue(router.current is AuthGuidedScreen)
    }

    @Test
    fun `finishGuidedChain clears all screens`() {
        val router = GuidedRouter()
        router.open(AuthGuidedScreen())
        router.open(AuthCredentialsGuidedScreen())
        router.open(SearchYearGuidedScreen(emptyList()))

        router.finishGuidedChain()

        assertTrue(router.stack.isEmpty())
        assertNull(router.current)
    }

    @Test
    fun `restore replaces stack and continues id sequence`() {
        val router = GuidedRouter()
        router.open(AuthGuidedScreen())

        router.restore(
            listOf(
                GuidedStackEntry(4L, AuthGuidedScreen()),
                GuidedStackEntry(8L, AuthCredentialsGuidedScreen()),
            ),
        )

        assertEquals(2, router.stack.size)
        assertTrue(router.current is AuthCredentialsGuidedScreen)

        router.open(SearchYearGuidedScreen(emptyList()))
        assertEquals(9L, router.stack.last().id)
    }

    @Test
    fun `restore empty stack resets next id`() {
        val router = GuidedRouter()
        router.open(AuthGuidedScreen())
        router.open(AuthCredentialsGuidedScreen())

        router.restore(emptyList())
        assertTrue(router.stack.isEmpty())

        router.open(AuthGuidedScreen())
        assertEquals(1L, router.stack.single().id)
    }
}
