package ru.radiationx.anilibria.ui.fragments.schedule

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.ui.fragments.schedule.ScheduleDayState
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.entity.domain.feed.ScheduleItem
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.schedule.ScheduleDay
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.repository.ScheduleRepository
import ru.radiationx.shared.ktx.asDayName
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val scheduleRepository = mockk<ScheduleRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)
    private val shortcutHelper = mockk<ShortcutHelper>(relaxed = true)

    private val scheduleFlow = MutableStateFlow<List<ScheduleDay>>(emptyList())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { scheduleRepository.observeSchedule() } returns scheduleFlow
        coEvery { scheduleRepository.loadSchedule() } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun release(
        id: Int,
        title: String = "Тайтл $id",
    ) = Release(
        id = ReleaseId(id),
        code = ReleaseCode("code-$id"),
        names = listOf(title, "Title $id"),
        series = null,
        poster = "//poster/$id",
        torrentUpdate = 0,
        status = null,
        statusCode = null,
        types = emptyList(),
        genres = emptyList(),
        voices = emptyList(),
        members = null,
        year = null,
        season = null,
        days = emptyList(),
        description = "Описание $id",
        announce = null,
        favoriteInfo = FavoriteInfo(0, false),
        link = "https://anilibria/code-$id",
        franchises = emptyList(),
        showDonateDialog = false,
        blockedInfo = BlockedInfo(false, null),
        moonwalkLink = null,
        episodes = emptyList(),
        sourceEpisodes = emptyList(),
        externalPlaylists = emptyList(),
        rutubePlaylist = emptyList(),
        torrents = emptyList(),
    )

    private fun scheduleDay(day: Int, vararg items: ScheduleItem) = ScheduleDay(day, items.toList())

    private fun createViewModel(day: Int? = null) = ScheduleViewModel(
        argExtra = ScheduleExtra(day),
        scheduleRepository = scheduleRepository,
        navigator = navigator,
        errorHandler = errorHandler,
        systemUtils = systemUtils,
        shortcutHelper = shortcutHelper,
    )

    @Test
    fun `schedule flow maps days, marks today and keeps completed flag`() = runTest(dispatcher) {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val otherDay = if (today == Calendar.MONDAY) Calendar.TUESDAY else Calendar.MONDAY
        scheduleFlow.value = listOf(
            scheduleDay(today, ScheduleItem(release(1, "Сегодняшний"), completed = true)),
            scheduleDay(otherDay, ScheduleItem(release(2, "Другой"), completed = false)),
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        val days = viewModel.state.value.dayItems
        assertEquals(2, days.size)
        assertEquals("${today.asDayName()} (сегодня)", days[0].title)
        assertEquals("Сегодняшний", days[0].items.single().release.title)
        assertTrue(days[0].items.single().isCompleted)
        assertEquals(otherDay.asDayName(), days[1].title)
        assertEquals("Другой", days[1].items.single().release.title)
        assertFalse(days[1].items.single().isCompleted)
    }

    @Test
    fun `first data scrolls to requested extra day`() = runTest(dispatcher) {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val requested = if (today == Calendar.FRIDAY) Calendar.MONDAY else Calendar.FRIDAY
        scheduleFlow.value = listOf(
            scheduleDay(today, ScheduleItem(release(1, "Сегодня"))),
            scheduleDay(requested, ScheduleItem(release(2, "Запрошенный"))),
        )

        val viewModel = createViewModel(day = requested)
        advanceUntilIdle()
        val events = mutableListOf<ScheduleDayState>()
        backgroundScope.launch(dispatcher) { viewModel.scrollEvent.collect { events += it } }
        advanceUntilIdle()

        // EventFlow хранит последнее событие до подписки
        assertEquals(1, events.size)
        assertEquals(requested.asDayName(), events.single().title)
        assertEquals("Запрошенный", events.single().items.single().release.title)

        // повторное обновление расписания не вызывает повторный скролл
        scheduleFlow.value = listOf(scheduleDay(today, ScheduleItem(release(3, "Новый"))))
        advanceUntilIdle()
        assertEquals(1, events.size)
        assertEquals("Новый", viewModel.state.value.dayItems.single().items.single().release.title)
    }

    @Test
    fun `without extra day scrolls to current day and ignores missing day`() = runTest(dispatcher) {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val other = if (today == Calendar.MONDAY) Calendar.TUESDAY else Calendar.MONDAY
        scheduleFlow.value = listOf(scheduleDay(today, ScheduleItem(release(1, "Сегодня"))))

        val viewModel = createViewModel(day = null)
        advanceUntilIdle()
        val events = mutableListOf<ScheduleDayState>()
        backgroundScope.launch(dispatcher) { viewModel.scrollEvent.collect { events += it } }
        advanceUntilIdle()

        assertEquals(1, events.size)
        assertEquals("${today.asDayName()} (сегодня)", events.single().title)

        val missing = createViewModel(day = other)
        advanceUntilIdle()
        val missingEvents = mutableListOf<ScheduleDayState>()
        backgroundScope.launch(dispatcher) { missing.scrollEvent.collect { missingEvents += it } }
        advanceUntilIdle()
        assertTrue(missingEvents.isEmpty())
    }

    @Test
    fun `refresh toggles refreshing and reports failure`() = runTest(dispatcher) {
        scheduleFlow.value = listOf(scheduleDay(Calendar.MONDAY, ScheduleItem(release(1))))
        coEvery { scheduleRepository.loadSchedule() } coAnswers {
            delay(100)
            emptyList()
        }
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.refresh()
        assertTrue(viewModel.state.value.refreshing)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.refreshing)

        val error = IOException("offline")
        coEvery { scheduleRepository.loadSchedule() } throws error
        viewModel.refresh()
        advanceUntilIdle()
        verify { errorHandler.handle(error) }
        assertFalse(viewModel.state.value.refreshing)
    }

    @Test
    fun `item clicks navigate and release actions work for schedule items`() = runTest(dispatcher) {
        val release = release(1)
        scheduleFlow.value = listOf(
            scheduleDay(Calendar.MONDAY, ScheduleItem(release, completed = false))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val itemState = viewModel.state.value.dayItems.single().items.single()

        viewModel.onItemClick(itemState, 0)
        verify { navigator.navigate(ReleaseRoute(id = 1, code = "code-1")) }

        viewModel.onCopyClick(itemState.release)
        verify { systemUtils.copyToClipBoard("https://anilibria/code-1") }

        viewModel.onShareClick(itemState.release)
        verify { systemUtils.shareText("https://anilibria/code-1") }

        viewModel.onShortcutClick(itemState.release)
        verify { shortcutHelper.addShortcut(release) }

        val unknownItem = itemState.copy(release = itemState.release.copy(id = ReleaseId(999)))
        viewModel.onItemClick(unknownItem, 0)
        viewModel.onCopyClick(unknownItem.release)
        viewModel.onShareClick(unknownItem.release)
        viewModel.onShortcutClick(unknownItem.release)
        verify(exactly = 1) { navigator.navigate(any()) }
        verify(exactly = 1) { systemUtils.copyToClipBoard(any()) }
        verify(exactly = 1) { systemUtils.shareText(any()) }
        verify(exactly = 1) { shortcutHelper.addShortcut(any()) }

        viewModel.onBackPressed()
        verify { navigator.back() }
    }
}
