package ru.radiationx.anilibria.ui.fragments.feed

import android.content.SharedPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.DonationDetailRoute
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.navigation.ScheduleRoute
import ru.radiationx.anilibria.navigation.UpdateCheckerRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.holders.ReleaseUpdateHolder
import ru.radiationx.data.entity.domain.donation.DonationCard
import ru.radiationx.data.entity.domain.donation.DonationInfo
import ru.radiationx.data.entity.domain.feed.FeedItem
import ru.radiationx.data.entity.domain.feed.ScheduleItem
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.RandomRelease
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.ReleaseUpdate
import ru.radiationx.data.entity.domain.schedule.ScheduleDay
import ru.radiationx.data.entity.domain.types.FeedId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.domain.types.YoutubeId
import ru.radiationx.data.entity.domain.updater.UpdateData
import ru.radiationx.data.entity.domain.youtube.YoutubeItem
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.repository.CheckerRepository
import ru.radiationx.data.repository.DonationRepository
import ru.radiationx.data.repository.FeedRepository
import ru.radiationx.data.repository.ScheduleRepository
import ru.radiationx.shared.ktx.asDayNameDeclension
import ru.radiationx.shared.ktx.asDayPretext
import ru.radiationx.shared.ktx.asMsk
import ru.radiationx.shared.ktx.getDayOfWeek
import ru.radiationx.shared.ktx.isSameDay
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val feedRepository = mockk<FeedRepository>(relaxed = true)
    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val scheduleRepository = mockk<ScheduleRepository>(relaxed = true)
    private val checkerRepository = mockk<CheckerRepository>(relaxed = true)
    private val releaseUpdateHolder = mockk<ReleaseUpdateHolder>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private val donationRepository = mockk<DonationRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val shortcutHelper = mockk<ShortcutHelper>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)

    private val updateFlow = MutableStateFlow(updateData(hasUpdate = false))
    private val updatesFlow = MutableStateFlow<List<ReleaseUpdate>>(emptyList())
    private val donationFlow = MutableStateFlow(emptyDonation())
    private lateinit var newDonationRemindPref: AppPreference<Boolean>

    private val releaseId = ReleaseId(101)
    private val releaseCode = ReleaseCode("feed-release")
    private val scheduleReleaseId = ReleaseId(202)
    private val scheduleReleaseCode = ReleaseCode("schedule-release")
    private val youtubeId = YoutubeId(303)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        newDonationRemindPref = testPreference("new_donation_remind", true)
        every { preferences.newDonationRemind } returns newDonationRemindPref
        every { checkerRepository.observeUpdate() } returns updateFlow
        every { releaseUpdateHolder.observeEpisodes() } returns updatesFlow
        every { donationRepository.observerDonationInfo() } returns donationFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun <T> testPreference(key: String, initial: T): AppPreference<T> {
        var stored = initial
        return AppPreference(
            key = key,
            sharedPreferences = mockk<SharedPreferences>(relaxed = true),
            get = { stored },
            set = { _, value -> stored = value },
        )
    }

    private fun updateData(hasUpdate: Boolean) = UpdateData(
        hasUpdate = hasUpdate,
        code = 1,
        build = 1,
        name = null,
        date = null,
        links = emptyList(),
        important = emptyList(),
        added = emptyList(),
        fixed = emptyList(),
        changed = emptyList(),
    )

    private fun emptyDonation() = DonationInfo(
        cardNewDonations = null,
        cardRelease = null,
        detailContent = emptyList(),
        contentDialogs = emptyList(),
        yooMoneyDialog = null,
    )

    private fun release(
        id: ReleaseId,
        code: ReleaseCode,
        title: String,
        link: String = "https://anilibria/$code",
        torrentUpdate: Int = 0,
        series: String? = null,
    ) = Release(
        id = id,
        code = code,
        names = listOf(title, "$title eng"),
        series = series,
        poster = "//poster/${id.id}",
        torrentUpdate = torrentUpdate,
        status = "Выходит",
        statusCode = Release.STATUS_CODE_PROGRESS,
        types = emptyList(),
        genres = emptyList(),
        voices = emptyList(),
        members = null,
        year = null,
        season = null,
        days = emptyList(),
        description = "Описание $title",
        announce = null,
        favoriteInfo = FavoriteInfo(0, false),
        link = link,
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

    private fun feedRelease() = release(releaseId, releaseCode, "Тайтл ленты", torrentUpdate = 10)

    private fun scheduleRelease() = release(scheduleReleaseId, scheduleReleaseCode, "Релиз расписания")

    private fun releaseFeedItem(release: Release = feedRelease()) = FeedItem(
        id = FeedId(releaseId = release.id, youtubeId = null),
        release = release,
        youtube = null,
    )

    private fun youtubeItem(
        id: YoutubeId = youtubeId,
        vid: String = "vid303",
        title: String = "Видео",
    ) = YoutubeItem(
        id = id,
        title = title,
        image = "//img/$vid",
        vid = vid,
        views = 5,
        comments = 2,
        timestamp = 0,
    )

    private fun youtubeFeedItem(item: YoutubeItem = youtubeItem()) = FeedItem(
        id = FeedId(releaseId = null, youtubeId = item.id),
        release = null,
        youtube = item,
    )

    private fun currentMskDay(): Int = System.currentTimeMillis().asMsk().getDayOfWeek()

    private fun scheduleDaysForToday(item: ScheduleItem): List<ScheduleDay> {
        val today = currentMskDay()
        return (Calendar.SUNDAY..Calendar.SATURDAY)
            .map { day ->
                ScheduleDay(
                    day = day,
                    items = if (day == today) listOf(item) else emptyList(),
                )
            }
    }

    private fun expectedScheduleTitle(): String {
        val currentTime = System.currentTimeMillis()
        val mskTime = System.currentTimeMillis().asMsk()
        val mskDay = mskTime.getDayOfWeek()
        val asSameDay = Date(currentTime).isSameDay(Date(mskTime))
        return if (asSameDay) {
            "Ожидается сегодня"
        } else {
            val preText = mskDay.asDayPretext()
            val dayName = mskDay.asDayNameDeclension().lowercase(Locale.getDefault())
            "Ожидается $preText $dayName (по МСК)"
        }
    }

    private fun stubInitialLoad(
        feedPage: List<FeedItem> = listOf(releaseFeedItem(), youtubeFeedItem()),
        scheduleItem: ScheduleItem = ScheduleItem(scheduleRelease(), completed = true),
    ) {
        coEvery { feedRepository.getFeed(1) } returns feedPage
        coEvery { scheduleRepository.loadSchedule() } returns scheduleDaysForToday(scheduleItem)
    }

    private fun createViewModel() = FeedViewModel(
        feedRepository = feedRepository,
        releaseInteractor = releaseInteractor,
        scheduleRepository = scheduleRepository,
        checkerRepository = checkerRepository,
        releaseUpdateHolder = releaseUpdateHolder,
        appPreferences = preferences,
        donationRepository = donationRepository,
        navigator = navigator,
        errorHandler = errorHandler,
        shortcutHelper = shortcutHelper,
        systemUtils = systemUtils,
    )

    private fun FeedViewModel.data() = state.value.data.data

    // --- initial load & pagination ---

    @Test
    fun `initial load maps feed, youtube, schedule and release updates`() = runTest(dispatcher) {
        stubInitialLoad()
        updatesFlow.value = listOf(ReleaseUpdate(feedRelease().id, timestamp = 20, lastOpenTimestamp = 5))
        val viewModel = createViewModel()
        advanceUntilIdle()

        val data = requireNotNull(viewModel.data())
        assertEquals(2, data.feedItems.size)

        val releaseState = requireNotNull(data.feedItems[0].release)
        assertEquals(releaseId, releaseState.id)
        assertEquals("Тайтл ленты", releaseState.title)
        assertEquals("Описание Тайтл ленты", releaseState.description)
        assertEquals("//poster/101", releaseState.posterUrl)
        assertTrue(releaseState.isNew)

        val youtubeState = requireNotNull(data.feedItems[1].youtube)
        assertEquals(youtubeId, youtubeState.id)
        assertEquals("Видео", youtubeState.title)
        assertEquals("//img/vid303", youtubeState.image)
        assertEquals("5", youtubeState.views)
        assertEquals("2", youtubeState.comments)

        val schedule = requireNotNull(data.schedule)
        assertTrue(schedule.title.startsWith("Ожидается"))
        val scheduleItem = schedule.items.single()
        assertEquals(scheduleReleaseId, scheduleItem.release.id)
        assertEquals("Релиз расписания", scheduleItem.release.title)
        assertTrue(scheduleItem.isCompleted)

        assertTrue(viewModel.state.value.data.hasMoreData)
        assertNull(viewModel.state.value.data.error)
        coVerify(exactly = 1) { feedRepository.getFeed(1) }
        coVerify(exactly = 1) { scheduleRepository.loadSchedule() }
    }

    @Test
    fun `initial schedule selects only current msk day and handles empty day`() = runTest(dispatcher) {
        val today = currentMskDay()
        val otherDay = if (today == Calendar.MONDAY) Calendar.TUESDAY else Calendar.MONDAY
        val todayItem = ScheduleItem(scheduleRelease(), completed = false)
        val otherItem = ScheduleItem(release(ReleaseId(999), ReleaseCode("other"), "Чужой день"))
        coEvery { feedRepository.getFeed(1) } returns listOf(releaseFeedItem())
        coEvery { scheduleRepository.loadSchedule() } returns listOf(
            ScheduleDay(day = today, items = listOf(todayItem)),
            ScheduleDay(day = otherDay, items = listOf(otherItem)),
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        val schedule = requireNotNull(viewModel.data()?.schedule)
        assertEquals(expectedScheduleTitle(), schedule.title)
        assertEquals(scheduleReleaseId, schedule.items.single().release.id)

        // дня недели нет в ответе — расписание пустое, но экран не падает
        coEvery { scheduleRepository.loadSchedule() } returns listOf(
            ScheduleDay(day = otherDay, items = listOf(otherItem))
        )
        viewModel.refreshReleases()
        advanceUntilIdle()
        val refreshed = requireNotNull(viewModel.data()?.schedule)
        assertTrue(refreshed.items.isEmpty())
        assertEquals(expectedScheduleTitle(), refreshed.title)
    }

    @Test
    fun `load more appends pages and stops when page is empty`() = runTest(dispatcher) {
        stubInitialLoad(feedPage = listOf(releaseFeedItem()))
        coEvery { feedRepository.getFeed(2) } returns listOf(youtubeFeedItem())
        coEvery { feedRepository.getFeed(3) } returns emptyList()
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(1, viewModel.data()?.feedItems?.size)
        assertTrue(viewModel.state.value.data.hasMoreData)

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(2, viewModel.data()?.feedItems?.size)
        assertNotNull(viewModel.data()?.feedItems?.get(1)?.youtube)
        assertTrue(viewModel.state.value.data.hasMoreData)

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(2, viewModel.data()?.feedItems?.size)
        assertFalse(viewModel.state.value.data.hasMoreData)

        viewModel.loadMore()
        advanceUntilIdle()
        coVerify(exactly = 1) { feedRepository.getFeed(3) }
        coVerify(exactly = 0) { feedRepository.getFeed(4) }
    }

    @Test
    fun `initial load failure reports error and exposes error state`() = runTest(dispatcher) {
        coEvery { feedRepository.getFeed(1) } throws IOException("offline")
        coEvery { scheduleRepository.loadSchedule() } returns scheduleDaysForToday(
            ScheduleItem(scheduleRelease())
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNull(viewModel.data())
        assertNotNull(viewModel.state.value.data.error)
        assertFalse(viewModel.state.value.data.emptyLoading)
    }

    @Test
    fun `schedule failure on first page reports error`() = runTest(dispatcher) {
        coEvery { feedRepository.getFeed(1) } returns listOf(releaseFeedItem())
        coEvery { scheduleRepository.loadSchedule() } throws IOException("schedule")
        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNotNull(viewModel.state.value.data.error)
    }

    @Test
    fun `refresh failure reports error while non-first page failure keeps data`() = runTest(dispatcher) {
        stubInitialLoad()
        coEvery { feedRepository.getFeed(2) } throws IOException("page 2")
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.loadMore()
        advanceUntilIdle()
        verify(exactly = 0) { errorHandler.handle(any()) }
        assertNotNull(viewModel.state.value.data.error)
        assertEquals(2, viewModel.data()?.feedItems?.size)

        coEvery { feedRepository.getFeed(1) } throws IOException("refresh")
        viewModel.refreshReleases()
        advanceUntilIdle()
        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNull(viewModel.data())
        assertNotNull(viewModel.state.value.data.error)
    }

    // --- warnings ---

    @Test
    fun `update warning appears, navigates, closes and returns after update flag reset`() = runTest(dispatcher) {
        updateFlow.value = updateData(hasUpdate = true)
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()

        val warning = viewModel.state.value.warnings.single()
        assertEquals("update", warning.tag)
        assertEquals("Доступно обновление приложения", warning.title)
        assertEquals(FeedAppWarningType.INFO, warning.type)

        viewModel.appWarningClick(warning)
        verify { navigator.navigate(UpdateCheckerRoute(force = false)) }

        viewModel.appWarningCloseClick(warning)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.warnings.isEmpty())

        // пока флаг обновления не сброшен, предупреждение не возвращается
        updateFlow.value = updateData(hasUpdate = true).copy(code = 2)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.warnings.isEmpty())

        // сброс флага снимает закрытие — новое обновление снова показывается
        updateFlow.value = updateData(hasUpdate = false)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.warnings.isEmpty())

        updateFlow.value = updateData(hasUpdate = true).copy(code = 3)
        advanceUntilIdle()
        assertEquals("update", viewModel.state.value.warnings.single().tag)
    }

    @Test
    fun `no update warning when checker reports no update`() = runTest(dispatcher) {
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.warnings.isEmpty())

        updateFlow.value = updateData(hasUpdate = true)
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.warnings.size)

        updateFlow.value = updateData(hasUpdate = false)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.warnings.isEmpty())
    }

    // --- donation card ---

    @Test
    fun `new donation card follows preference and clicks reset it`() = runTest(dispatcher) {
        donationFlow.value = emptyDonation().copy(
            cardNewDonations = DonationCard("Новый сбор", "Подробности")
        )
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()

        val card = requireNotNull(viewModel.state.value.donationCardItemState)
        assertEquals("donation_new", card.tag)
        assertEquals("Новый сбор", card.title)
        assertEquals("Подробности", card.subtitle)
        assertFalse(card.canClose)

        viewModel.onDonationClick(card)
        verify { navigator.navigate(DonationDetailRoute) }
        assertFalse(newDonationRemindPref.value)
    }

    @Test
    fun `new donation card hidden when reminder disabled and close resets preference`() = runTest(dispatcher) {
        newDonationRemindPref = testPreference("new_donation_remind", false)
        every { preferences.newDonationRemind } returns newDonationRemindPref
        donationFlow.value = emptyDonation().copy(
            cardNewDonations = DonationCard("Новый сбор", "Подробности")
        )
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertNull(viewModel.state.value.donationCardItemState)

        val card = ru.radiationx.anilibria.model.DonationCardItemState(
            tag = "donation_new",
            title = "Новый сбор",
            subtitle = "Подробности",
            canClose = false,
        )
        viewModel.onDonationCloseClick(card)
        assertFalse(newDonationRemindPref.value)
    }

    // --- click handlers ---

    @Test
    fun `release and schedule clicks navigate to release screen`() = runTest(dispatcher) {
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val data = requireNotNull(viewModel.data())
        val releaseState = requireNotNull(data.feedItems.first().release)
        val scheduleState = data.schedule!!.items.single()

        viewModel.onItemClick(releaseState)
        verify { navigator.navigate(ReleaseRoute(id = releaseId.id, code = releaseCode.code)) }

        viewModel.onScheduleItemClick(scheduleState, 0)
        verify {
            navigator.navigate(ReleaseRoute(id = scheduleReleaseId.id, code = scheduleReleaseCode.code))
        }

        viewModel.onItemClick(releaseState.copy(id = ReleaseId(999)))
        viewModel.onScheduleItemClick(scheduleState.copy(release = scheduleState.release.copy(id = ReleaseId(999))), 0)
        verify(exactly = 2) { navigator.navigate(any()) }
    }

    @Test
    fun `youtube clicks open, copy and share links`() = runTest(dispatcher) {
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val youtubeState = requireNotNull(viewModel.data()?.feedItems?.firstNotNullOfOrNull { it.youtube })
        val link = "https://www.youtube.com/watch?v=vid303"

        viewModel.onYoutubeClick(youtubeState)
        verify { systemUtils.externalLink(link) }

        viewModel.onCopyClick(youtubeState)
        verify { systemUtils.copyToClipBoard(link) }

        viewModel.onShareClick(youtubeState)
        verify { systemUtils.shareText(link) }

        val unknown = youtubeState.copy(id = YoutubeId(999))
        viewModel.onYoutubeClick(unknown)
        viewModel.onCopyClick(unknown)
        viewModel.onShareClick(unknown)
        verify(exactly = 1) { systemUtils.externalLink(any()) }
        verify(exactly = 1) { systemUtils.copyToClipBoard(any()) }
        verify(exactly = 1) { systemUtils.shareText(any()) }
    }

    @Test
    fun `release copy share shortcut work for feed and schedule releases`() = runTest(dispatcher) {
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val data = requireNotNull(viewModel.data())
        val releaseState = requireNotNull(data.feedItems.first().release)
        val scheduleState = data.schedule!!.items.single().release
        val feedRelease = feedRelease()
        val scheduleRelease = scheduleRelease()

        viewModel.onCopyClick(releaseState)
        viewModel.onShareClick(releaseState)
        viewModel.onShortcutClick(releaseState)
        verify { systemUtils.copyToClipBoard(feedRelease.link.orEmpty()) }
        verify { systemUtils.shareText(feedRelease.link.orEmpty()) }
        verify { shortcutHelper.addShortcut(feedRelease) }

        // релиз есть только в расписании — действия тоже должны работать
        viewModel.onCopyClick(scheduleState)
        viewModel.onShareClick(scheduleState)
        viewModel.onShortcutClick(scheduleState)
        verify { systemUtils.copyToClipBoard(scheduleRelease.link.orEmpty()) }
        verify { systemUtils.shareText(scheduleRelease.link.orEmpty()) }
        verify { shortcutHelper.addShortcut(scheduleRelease) }

        viewModel.onCopyClick(releaseState.copy(id = ReleaseId(999)))
        viewModel.onShareClick(releaseState.copy(id = ReleaseId(999)))
        viewModel.onShortcutClick(releaseState.copy(id = ReleaseId(999)))
        verify(exactly = 2) { systemUtils.copyToClipBoard(any()) }
        verify(exactly = 2) { systemUtils.shareText(any()) }
        verify(exactly = 2) { shortcutHelper.addShortcut(any()) }
    }

    @Test
    fun `schedules click navigates to schedule`() = runTest(dispatcher) {
        stubInitialLoad()
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onSchedulesClick()

        verify { navigator.navigate(ScheduleRoute()) }
    }

    @Test
    fun `random click navigates and handles failure`() = runTest(dispatcher) {
        stubInitialLoad()
        coEvery { releaseInteractor.getRandomRelease() } returns RandomRelease(ReleaseCode("random-code"))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onRandomClick()
        advanceUntilIdle()
        verify { navigator.navigate(ReleaseRoute(code = "random-code")) }

        val error = IOException("random failed")
        coEvery { releaseInteractor.getRandomRelease() } throws error
        viewModel.onRandomClick()
        advanceUntilIdle()
        verify { errorHandler.handle(error) }
    }

    @Test
    fun `random click ignores repeated taps while request is in flight`() = runTest(dispatcher) {
        stubInitialLoad()
        coEvery { releaseInteractor.getRandomRelease() } coAnswers {
            delay(100)
            RandomRelease(ReleaseCode("random-code"))
        }
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onRandomClick()
        viewModel.onRandomClick()
        advanceUntilIdle()
        coVerify(exactly = 1) { releaseInteractor.getRandomRelease() }
        verify(exactly = 1) { navigator.navigate(ReleaseRoute(code = "random-code")) }

        // после завершения запроса следующий клик снова работает
        viewModel.onRandomClick()
        advanceUntilIdle()
        coVerify(exactly = 2) { releaseInteractor.getRandomRelease() }
        verify(exactly = 2) { navigator.navigate(ReleaseRoute(code = "random-code")) }
    }
}
