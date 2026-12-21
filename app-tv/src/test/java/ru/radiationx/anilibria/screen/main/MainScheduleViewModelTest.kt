package ru.radiationx.anilibria.screen.main

import androidx.lifecycle.LifecycleOwner
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.common.CardsDataConverter
import ru.radiationx.anilibria.common.LibriaCard
import ru.radiationx.anilibria.common.LibriaCardRouter
import ru.radiationx.anilibria.common.LinkCard
import ru.radiationx.anilibria.navigation.TvRouter
import ru.radiationx.anilibria.screen.ScheduleScreen
import ru.radiationx.anilibria.testutil.awaitCondition
import ru.radiationx.anilibria.testutil.tvRelease
import ru.radiationx.data.entity.domain.feed.ScheduleItem
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.schedule.ScheduleDay
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.repository.ScheduleRepository
import ru.radiationx.shared.ktx.asDayNameDeclension
import ru.radiationx.shared.ktx.asDayPretext
import ru.radiationx.shared.ktx.asMsk
import ru.radiationx.shared.ktx.getDayOfWeek
import ru.radiationx.shared.ktx.isSameDay
import ru.radiationx.shared.ktx.lowercaseDefault
import java.util.Calendar
import java.util.Date
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class MainScheduleViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val owner = mockk<LifecycleOwner>(relaxed = true)

    private val scheduleRepository = mockk<ScheduleRepository>(relaxed = true)
    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val converter = mockk<CardsDataConverter>(relaxed = true)
    private val cardRouter = mockk<LibriaCardRouter>(relaxed = true)
    private val router = TvRouter()

    private lateinit var days: List<ScheduleDay>
    private val calls = AtomicInteger(0)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { converter.toCard(any<Release>()) } answers {
            val release = firstArg<Release>()
            LibriaCard(
                title = release.title.orEmpty(),
                description = "desc-${release.id.id}",
                image = release.poster.orEmpty(),
                type = LibriaCard.Type.Release(release.id),
            )
        }
        coEvery { scheduleRepository.loadSchedule() } answers {
            calls.incrementAndGet()
            days
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun expectedTitle(): String {
        val currentTime = System.currentTimeMillis()
        val mskTime = System.currentTimeMillis().asMsk()
        val mskDay = mskTime.getDayOfWeek()
        return if (Date(currentTime).isSameDay(Date(mskTime))) {
            "Ожидается сегодня"
        } else {
            "Ожидается ${mskDay.asDayPretext()} ${mskDay.asDayNameDeclension().lowercaseDefault()} (по МСК)"
        }
    }

    private fun createViewModel() = MainScheduleViewModel(
        scheduleRepository = scheduleRepository,
        releaseInteractor = releaseInteractor,
        converter = converter,
        router = router,
        cardRouter = cardRouter,
    )

    @Test
    fun `loads current msk day cards, caches all releases and opens schedule from link card`() {
        val mskDay = System.currentTimeMillis().asMsk().getDayOfWeek()
        val otherDay = if (mskDay == Calendar.MONDAY) Calendar.TUESDAY else Calendar.MONDAY
        val todayFirst = tvRelease(1, title = "Сегодня")
        val todaySecond = tvRelease(2, title = "Второй")
        val other = tvRelease(3, title = "Другой")
        days = listOf(
            ScheduleDay(day = mskDay, items = listOf(ScheduleItem(todayFirst), ScheduleItem(todaySecond))),
            ScheduleDay(day = otherDay, items = listOf(ScheduleItem(other))),
        )
        val viewModel = createViewModel()

        viewModel.onCreate(owner)
        awaitCondition { viewModel.cardsData.value.any { it is LibriaCard } }

        assertEquals(1, calls.get())
        assertEquals(expectedTitle(), viewModel.rowTitle.value)
        val cardsData = viewModel.cardsData.value
        assertEquals(3, cardsData.size)
        val cards = cardsData.filterIsInstance<LibriaCard>()
        assertEquals(listOf("Сегодня", "Второй"), cards.map { it.title })
        assertEquals(LinkCard("Открыть полное расписание"), cardsData.last())
        verify { releaseInteractor.updateItemsCache(listOf(todayFirst, todaySecond, other)) }

        val beforeBind = calls.get()
        viewModel.onLinkCardBind()
        assertEquals(beforeBind, calls.get())
        assertTrue(router.stack.isEmpty())

        viewModel.onLinkCardClick()
        assertTrue(router.current is ScheduleScreen)

        viewModel.onLibriaCardClick(cards.first())
        verify { cardRouter.navigate(cards.first()) }
    }

    @Test
    fun `resume refreshes schedule and empty current day shows only link card`() {
        val mskDay = System.currentTimeMillis().asMsk().getDayOfWeek()
        val otherDay = if (mskDay == Calendar.MONDAY) Calendar.TUESDAY else Calendar.MONDAY
        val other = tvRelease(3, title = "Другой")
        days = listOf(
            ScheduleDay(day = mskDay, items = emptyList()),
            ScheduleDay(day = otherDay, items = listOf(ScheduleItem(other))),
        )
        val viewModel = createViewModel()

        viewModel.onCreate(owner)
        awaitCondition {
            viewModel.cardsData.value == listOf(LinkCard("Открыть полное расписание"))
        }

        assertEquals(listOf(LinkCard("Открыть полное расписание")), viewModel.cardsData.value)
        verify { releaseInteractor.updateItemsCache(listOf(other)) }

        viewModel.onResume(owner)
        awaitCondition {
            calls.get() == 2 &&
                viewModel.cardsData.value == listOf(LinkCard("Открыть полное расписание"))
        }
        assertEquals(listOf(LinkCard("Открыть полное расписание")), viewModel.cardsData.value)
    }
}
