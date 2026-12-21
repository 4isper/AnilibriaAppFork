package ru.radiationx.anilibria.ui.fragments.history

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.entity.domain.HistoryReleases
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.repository.HistoryRepository
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val historyRepository = mockk<HistoryRepository>(relaxed = true)
    private val shortcutHelper = mockk<ShortcutHelper>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)

    private val historyFlow = MutableStateFlow(HistoryReleases(emptyList(), 0))
    private val getByCount = mutableMapOf<Int, HistoryReleases>()
    private val requestedCounts = mutableListOf<Int>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { historyRepository.observeReleases(any()) } returns historyFlow
        coEvery { historyRepository.getReleases(any()) } answers {
            val count = firstArg<Int>()
            requestedCounts += count
            getByCount[count] ?: HistoryReleases(emptyList(), 0)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun release(
        id: Int,
        title: String = "Тайтл $id",
        titleEng: String = "Title $id",
    ) = Release(
        id = ReleaseId(id),
        code = ReleaseCode("code-$id"),
        names = listOf(title, titleEng),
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

    private fun createViewModel() = HistoryViewModel(
        navigator = navigator,
        historyRepository = historyRepository,
        shortcutHelper = shortcutHelper,
        systemUtils = systemUtils,
    )

    @Test
    fun `init loads first page with count 50 and maps releases`() = runTest(dispatcher) {
        val data = HistoryReleases(listOf(release(2), release(1)), total = 5)
        getByCount[50] = data
        historyFlow.value = data

        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(listOf(50), requestedCounts)
        val state = viewModel.state.value
        val items = requireNotNull(state.data.data)
        assertEquals(listOf(ReleaseId(2), ReleaseId(1)), items.map { it.id })
        assertEquals("Тайтл 2", items[0].title)
        assertTrue(state.data.hasMoreData)
        assertNull(state.data.error)
    }

    @Test
    fun `history flow update replaces items and has more flag`() = runTest(dispatcher) {
        val first = HistoryReleases(listOf(release(3), release(2)), total = 5)
        getByCount[50] = first
        historyFlow.value = first
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.data.hasMoreData)

        val updated = HistoryReleases(listOf(release(3), release(2), release(1)), total = 3)
        historyFlow.value = updated
        advanceUntilIdle()

        assertEquals(listOf(ReleaseId(3), ReleaseId(2), ReleaseId(1)), viewModel.state.value.data.data?.map { it.id })
        assertFalse(viewModel.state.value.data.hasMoreData)
    }

    @Test
    fun `load more requests cumulative page and updates list`() = runTest(dispatcher) {
        val page1 = HistoryReleases(listOf(release(2), release(1)), total = 4)
        val page2 = HistoryReleases(listOf(release(4), release(3), release(2), release(1)), total = 4)
        getByCount[50] = page1
        getByCount[100] = page2
        historyFlow.value = page1
        coEvery { historyRepository.getReleases(any()) } answers {
            val count = firstArg<Int>()
            requestedCounts += count
            if (count == 100) {
                historyFlow.value = page2
            }
            getByCount[count] ?: HistoryReleases(emptyList(), 0)
        }
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.data.hasMoreData)

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(50, 100), requestedCounts)
        assertEquals(listOf(4, 3, 2, 1), viewModel.state.value.data.data?.map { it.id.id })
        assertFalse(viewModel.state.value.data.hasMoreData)
        // после исчерпания страниц loadMore больше не запрашивает
        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(50, 100), requestedCounts)
    }

    @Test
    fun `initial load failure sets error state`() = runTest(dispatcher) {
        coEvery { historyRepository.getReleases(any()) } throws IOException("offline")
        every { historyRepository.observeReleases(any()) } returns kotlinx.coroutines.flow.emptyFlow()

        val viewModel = createViewModel()
        advanceUntilIdle()

        assertNull(viewModel.state.value.data.data)
        assertNotNull(viewModel.state.value.data.error)
    }

    @Test
    fun `local search filters by title case insensitive and clears on empty query`() = runTest(dispatcher) {
        val data = HistoryReleases(
            listOf(
                release(1, title = "Наруто", titleEng = "Naruto"),
                release(2, title = "Ведьмак", titleEng = "Witcher"),
            ),
            total = 2,
        )
        getByCount[50] = data
        historyFlow.value = data
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.searchItems.isEmpty())

        viewModel.localSearch("нар")
        advanceUntilIdle()
        assertEquals(listOf(ReleaseId(1)), viewModel.state.value.searchItems.map { it.id })

        viewModel.localSearch("WITCHER")
        advanceUntilIdle()
        assertEquals(listOf(ReleaseId(2)), viewModel.state.value.searchItems.map { it.id })

        viewModel.localSearch("нет")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.searchItems.isEmpty())

        viewModel.localSearch("")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.searchItems.isEmpty())
    }

    @Test
    fun `delete click removes release in repository`() = runTest(dispatcher) {
        val data = HistoryReleases(listOf(release(2), release(1)), total = 2)
        getByCount[50] = data
        historyFlow.value = data
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.state.value.data.data!!.first()

        viewModel.onDeleteClick(item)
        advanceUntilIdle()

        coVerify { historyRepository.removeRelease(ReleaseId(2)) }
    }

    @Test
    fun `delete click ignores unknown release`() = runTest(dispatcher) {
        val data = HistoryReleases(listOf(release(1)), total = 1)
        getByCount[50] = data
        historyFlow.value = data
        val viewModel = createViewModel()
        advanceUntilIdle()
        val unknown = viewModel.state.value.data.data!!.single().copy(id = ReleaseId(999))

        viewModel.onDeleteClick(unknown)
        advanceUntilIdle()

        coVerify(exactly = 0) { historyRepository.removeRelease(any()) }
    }

    @Test
    fun `refreshes and navigates back`() = runTest(dispatcher) {
        val data = HistoryReleases(listOf(release(1)), total = 1)
        getByCount[50] = data
        historyFlow.value = data
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(listOf(50, 50), requestedCounts)

        viewModel.onBackPressed()
        verify { navigator.back() }
    }

    @Test
    fun `history item clicks navigate, copy, share and add shortcut`() = runTest(dispatcher) {
        val release = release(1)
        val data = HistoryReleases(listOf(release), total = 1)
        getByCount[50] = data
        historyFlow.value = data
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.state.value.data.data!!.single()

        viewModel.onItemClick(item)
        verify { navigator.navigate(ReleaseRoute(id = 1, code = "code-1")) }

        viewModel.onCopyClick(item)
        verify { systemUtils.copyToClipBoard("https://anilibria/code-1") }

        viewModel.onShareClick(item)
        verify { systemUtils.shareText("https://anilibria/code-1") }

        viewModel.onShortcutClick(item)
        verify { shortcutHelper.addShortcut(release) }

        val unknown = item.copy(id = ReleaseId(999))
        viewModel.onItemClick(unknown)
        viewModel.onCopyClick(unknown)
        viewModel.onShareClick(unknown)
        viewModel.onShortcutClick(unknown)
        verify(exactly = 1) { navigator.navigate(any()) }
        verify(exactly = 1) { systemUtils.copyToClipBoard(any()) }
        verify(exactly = 1) { systemUtils.shareText(any()) }
        verify(exactly = 1) { shortcutHelper.addShortcut(any()) }
    }
}
