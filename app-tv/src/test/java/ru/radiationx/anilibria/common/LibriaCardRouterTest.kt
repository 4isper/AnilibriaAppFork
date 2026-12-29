package ru.radiationx.anilibria.common

import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.anilibria.navigation.TvRouter
import ru.radiationx.anilibria.screen.DetailsScreen
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.shared_app.common.SystemUtils

class LibriaCardRouterTest {

    private val router = TvRouter()
    private val systemUtils = mockk<SystemUtils>(relaxed = true)
    private val cardRouter = LibriaCardRouter(router, systemUtils)

    @Test
    fun `release card navigates to details screen`() {
        val card = LibriaCard(
            title = "Тайтл",
            description = "desc",
            image = "img",
            type = LibriaCard.Type.Release(ReleaseId(42)),
        )

        cardRouter.navigate(card)

        assertEquals(DetailsScreen(ReleaseId(42)), router.current)
        assertEquals(1, router.stack.size)
    }

    @Test
    fun `youtube card opens external link without navigation`() {
        val card = LibriaCard(
            title = "Видео",
            description = "desc",
            image = "img",
            type = LibriaCard.Type.Youtube("https://youtube.com/watch?v=1"),
        )

        cardRouter.navigate(card)

        verify { systemUtils.externalLink("https://youtube.com/watch?v=1") }
        assertTrue(router.stack.isEmpty())
    }
}
