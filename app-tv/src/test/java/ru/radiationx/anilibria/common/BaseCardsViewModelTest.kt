package ru.radiationx.anilibria.common

import androidx.lifecycle.LifecycleOwner
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.domain.types.ReleaseId
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class BaseCardsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val owner = mockk<LifecycleOwner>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun List<CardItem>.titles(): List<String> = filterIsInstance<LibriaCard>().map { it.title }

    private fun cards(from: Int, count: Int): List<LibriaCard> = (from until from + count).map { id ->
        LibriaCard(
            title = "R$id",
            description = "desc$id",
            image = "img$id",
            type = LibriaCard.Type.Release(ReleaseId(id)),
        )
    }

    private fun awaitValue(timeoutMs: Long = 3_000L, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!block()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Условие не выполнено за $timeoutMs мс")
            }
            Thread.sleep(5)
        }
    }

    private class TestCards(
        val pages: MutableMap<Int, List<LibriaCard>> = mutableMapOf(),
        val errors: MutableMap<Int, Throwable> = mutableMapOf(),
        private val gate: CompletableDeferred<Unit>? = null,
        override val loadOnCreate: Boolean = true,
        override val preventClearOnRefresh: Boolean = false,
        override val progressOnRefresh: Boolean = true,
        private val alwaysHasMore: Boolean = false,
    ) : BaseCardsViewModel() {

        val requested = CopyOnWriteArrayList<Int>()

        override val defaultTitle: String = "Тест"

        override suspend fun getLoader(requestPage: Int): List<LibriaCard> {
            requested += requestPage
            gate?.await()
            errors[requestPage]?.let { throw it }
            return pages[requestPage].orEmpty()
        }

        override fun hasMoreCards(newCards: List<LibriaCard>, allCards: List<LibriaCard>): Boolean =
            alwaysHasMore || super.hasMoreCards(newCards, allCards)
    }

    @Test
    fun `cold create loads first page, shows loading card and then cards with load more`() {
        val gate = CompletableDeferred<Unit>()
        val viewModel = TestCards(pages = mutableMapOf(1 to cards(1, 10)), gate = gate)

        viewModel.onCreate(owner)
        awaitValue { viewModel.requested == listOf(1) }
        assertEquals("Тест", viewModel.rowTitle.value)
        assertEquals(listOf(LoadingCard("Загрузка данных")), viewModel.cardsData.value)

        // повторный refresh во время активного запроса игнорируется
        viewModel.onRefreshClick()
        assertEquals(listOf(1), viewModel.requested)

        gate.complete(Unit)
        awaitValue { viewModel.cardsData.value.size == 11 }
        assertEquals((1..10).map { "R$it" }, viewModel.cardsData.value.dropLast(1).titles())
        assertEquals(LinkCard("Загрузить еще"), viewModel.cardsData.value.last())
        assertEquals(listOf(1), viewModel.requested)
    }

    @Test
    fun `link card click loads next page and appends cards without load more when exhausted`() {
        val viewModel = TestCards(
            pages = mutableMapOf(
                1 to cards(1, 10),
                2 to cards(11, 3),
            )
        )
        viewModel.onCreate(owner)
        awaitValue { viewModel.cardsData.value.size == 11 }

        viewModel.onLinkCardClick()
        awaitValue { viewModel.cardsData.value.size == 13 }

        assertEquals(listOf(1, 2), viewModel.requested)
        assertEquals((1..13).map { "R$it" }, viewModel.cardsData.value.titles())
        assertTrue(viewModel.cardsData.value.none { it is LinkCard || it is LoadingCard })
    }

    @Test
    fun `single short page has no load more card`() {
        val viewModel = TestCards(pages = mutableMapOf(1 to cards(1, 2)))
        viewModel.onCreate(owner)
        awaitValue { viewModel.cardsData.value.size == 2 }

        assertEquals(listOf("R1", "R2"), viewModel.cardsData.value.titles())
        assertTrue(viewModel.cardsData.value.none { it is LinkCard })
        assertEquals(listOf(1), viewModel.requested)
    }

    @Test
    fun `load is skipped on cold create when loadOnCreate is false`() {
        val viewModel = TestCards(pages = mutableMapOf(1 to cards(1, 2)), loadOnCreate = false)
        viewModel.onCreate(owner)

        assertEquals("Тест", viewModel.rowTitle.value)
        assertTrue(viewModel.requested.isEmpty())
        assertTrue(viewModel.cardsData.value.isEmpty())

        viewModel.onRefreshClick()
        awaitValue { viewModel.cardsData.value.size == 2 }
        assertEquals(listOf(1), viewModel.requested)
    }

    @Test
    fun `first page failure retry requests failed page again`() {
        val error = IOException("boom")
        val viewModel = TestCards(
            pages = mutableMapOf(),
            errors = mutableMapOf(1 to error),
        )
        viewModel.onCreate(owner)
        awaitValue { viewModel.cardsData.value.singleOrNull() is LoadingCard && (viewModel.cardsData.value.single() as LoadingCard).isError }

        val errorCard = viewModel.cardsData.value.single() as LoadingCard
        assertEquals("Повторить загрузку", errorCard.title)
        assertTrue(errorCard.description.contains("boom"))
        assertEquals(listOf(1), viewModel.requested)

        viewModel.errors.remove(1)
        viewModel.pages[1] = cards(1, 2)
        viewModel.onLoadingCardClick()
        awaitValue { viewModel.cardsData.value.size == 2 }

        assertEquals(listOf(1, 1), viewModel.requested)
        assertEquals(listOf("R1", "R2"), viewModel.cardsData.value.titles())
    }

    @Test
    fun `next page failure retry requests failed page without duplicates`() {
        val viewModel = TestCards(
            pages = mutableMapOf(1 to cards(1, 10)),
            errors = mutableMapOf(2 to IOException("page2")),
        )
        viewModel.onCreate(owner)
        awaitValue { viewModel.cardsData.value.size == 11 }

        viewModel.onLinkCardClick()
        awaitValue {
            viewModel.requested == listOf(1, 2) &&
                (viewModel.cardsData.value.lastOrNull() as? LoadingCard)?.isError == true
        }
        assertEquals(11, viewModel.cardsData.value.size)

        viewModel.errors.remove(2)
        viewModel.pages[2] = cards(11, 2)
        viewModel.onLoadingCardClick()
        awaitValue { viewModel.cardsData.value.size == 12 }

        assertEquals(listOf(1, 2, 2), viewModel.requested)
        assertEquals((1..12).map { "R$it" }, viewModel.cardsData.value.titles())
        assertTrue(viewModel.cardsData.value.none { it is LinkCard || it is LoadingCard })
    }

    @Test
    fun `refresh keeps same cards when preventClearOnRefresh and replaces changed cards`() {
        val viewModel = TestCards(
            pages = mutableMapOf(1 to cards(1, 10)),
            preventClearOnRefresh = true,
        )
        viewModel.onCreate(owner)
        awaitValue { viewModel.cardsData.value.size == 11 }

        viewModel.onRefreshClick()
        awaitValue {
            viewModel.requested.size == 2 &&
                viewModel.cardsData.value.size == 11 &&
                viewModel.cardsData.value.none { it is LoadingCard } &&
                viewModel.cardsData.value.last() is LinkCard
        }
        assertEquals((1..10).map { "R$it" }, viewModel.cardsData.value.dropLast(1).titles())

        viewModel.pages[1] = cards(101, 10)
        viewModel.onRefreshClick()
        awaitValue {
            viewModel.requested.size == 3 &&
                viewModel.cardsData.value.firstOrNull().let { (it as? LibriaCard)?.title } == "R101" &&
                viewModel.cardsData.value.none { it is LoadingCard }
        }
        assertEquals((101..110).map { "R$it" }, viewModel.cardsData.value.dropLast(1).titles())
        assertEquals(LinkCard("Загрузить еще"), viewModel.cardsData.value.last())
    }

    @Test
    fun `always more cards keeps link card and loads next page`() {
        val viewModel = TestCards(
            pages = mutableMapOf(1 to cards(1, 2), 2 to cards(3, 1)),
            alwaysHasMore = true,
        )
        viewModel.onCreate(owner)
        awaitValue { viewModel.cardsData.value.size == 3 }
        assertEquals("R1", (viewModel.cardsData.value[0] as LibriaCard).title)
        assertEquals("R2", (viewModel.cardsData.value[1] as LibriaCard).title)
        assertEquals(LinkCard("Загрузить еще"), viewModel.cardsData.value.last())

        viewModel.onLinkCardClick()
        awaitValue { viewModel.cardsData.value.size == 4 }
        assertEquals(listOf(1, 2), viewModel.requested)
        assertEquals(listOf("R1", "R2", "R3"), viewModel.cardsData.value.dropLast(1).titles())
        assertEquals(LinkCard("Загрузить еще"), viewModel.cardsData.value.last())
    }

}
