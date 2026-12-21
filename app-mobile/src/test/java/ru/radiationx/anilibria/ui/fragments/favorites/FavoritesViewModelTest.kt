package ru.radiationx.anilibria.ui.fragments.favorites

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
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.datasource.holders.ReleaseUpdateHolder
import ru.radiationx.data.entity.domain.Paginated
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.ReleaseUpdate
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.repository.FavoriteRepository
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val favoriteRepository = mockk<FavoriteRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val releaseUpdateHolder = mockk<ReleaseUpdateHolder>(relaxed = true)
    private val shortcutHelper = mockk<ShortcutHelper>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)

    private val updatesFlow = MutableStateFlow<List<ReleaseUpdate>>(emptyList())
    private val pages = mutableMapOf<Int, List<Release>>()
    private val requestedPages = mutableListOf<Int>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { releaseUpdateHolder.observeEpisodes() } returns updatesFlow
        coEvery { favoriteRepository.getFavorites(any()) } answers {
            val page = firstArg<Int>()
            requestedPages += page
            val data = pages[page].orEmpty()
            Paginated(data, page, if (data.isEmpty()) 0 else 5, 10, 100)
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
        torrentUpdate: Int = 0,
    ) = Release(
        id = ReleaseId(id),
        code = ReleaseCode("code-$id"),
        names = listOf(title, titleEng),
        series = null,
        poster = "//poster/$id",
        torrentUpdate = torrentUpdate,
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
        favoriteInfo = FavoriteInfo(0, true),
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

    private fun createViewModel() = FavoritesViewModel(
        favoriteRepository = favoriteRepository,
        navigator = navigator,
        errorHandler = errorHandler,
        releaseUpdateHolder = releaseUpdateHolder,
        shortcutHelper = shortcutHelper,
        systemUtils = systemUtils,
    )

    @Test
    fun `initial load maps favorites and applies release updates`() = runTest(dispatcher) {
        pages[1] = listOf(release(1, torrentUpdate = 10), release(2))
        updatesFlow.value = listOf(ReleaseUpdate(ReleaseId(1), timestamp = 20, lastOpenTimestamp = 5))

        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(listOf(1), requestedPages)
        val state = viewModel.state.value
        val items = requireNotNull(state.data.data)
        assertEquals(2, items.size)
        assertEquals("Тайтл 1", items[0].title)
        assertTrue(items[0].isNew)
        assertEquals("//poster/1", items[0].posterUrl)
        assertEquals("Тайтл 2", items[1].title)
        assertFalse(items[1].isNew)
        assertTrue(state.data.hasMoreData)
        assertNull(state.data.error)
    }

    @Test
    fun `load more fetches next page and appends favorites`() = runTest(dispatcher) {
        pages[1] = listOf(release(1), release(2))
        pages[2] = listOf(release(3))
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.data.hasMoreData)

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2), requestedPages)
        val items = requireNotNull(viewModel.state.value.data.data)
        assertEquals(listOf(ReleaseId(1), ReleaseId(2), ReleaseId(3)), items.map { it.id })
        assertTrue(viewModel.state.value.data.hasMoreData)
    }

    @Test
    fun `empty first page disables load more`() = runTest(dispatcher) {
        pages[1] = emptyList()
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.data.data.orEmpty().isEmpty())
        assertFalse(viewModel.state.value.data.hasMoreData)
        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1), requestedPages)
    }

    @Test
    fun `initial load failure reports error and exposes error state`() = runTest(dispatcher) {
        coEvery { favoriteRepository.getFavorites(any()) } throws IOException("offline")
        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNull(viewModel.state.value.data.data)
        assertNotNull(viewModel.state.value.data.error)
    }

    @Test
    fun `local search filters by russian and english title case insensitive`() = runTest(dispatcher) {
        pages[1] = listOf(
            release(1, title = "Наруто", titleEng = "Naruto"),
            release(2, title = "Ведьмак", titleEng = "Witcher"),
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.searchItems.isEmpty())

        viewModel.localSearch("нар")
        advanceUntilIdle()
        assertEquals(listOf(ReleaseId(1)), viewModel.state.value.searchItems.map { it.id })

        viewModel.localSearch("WITCH")
        advanceUntilIdle()
        assertEquals(listOf(ReleaseId(2)), viewModel.state.value.searchItems.map { it.id })

        viewModel.localSearch("нет такого")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.searchItems.isEmpty())

        viewModel.localSearch("")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.searchItems.isEmpty())
    }

    @Test
    fun `local search results update when release updates arrive`() = runTest(dispatcher) {
        pages[1] = listOf(release(1, title = "Наруто", titleEng = "Naruto", torrentUpdate = 10))
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.localSearch("наруто")
        advanceUntilIdle()
        assertFalse(viewModel.state.value.searchItems.single().isNew)

        updatesFlow.value = listOf(ReleaseUpdate(ReleaseId(1), timestamp = 20, lastOpenTimestamp = 5))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.searchItems.single().isNew)
    }

    @Test
    fun `delete favorite removes item and tracks deleting ids`() = runTest(dispatcher) {
        pages[1] = listOf(release(1), release(2))
        coEvery { favoriteRepository.deleteFavorite(ReleaseId(1)) } coAnswers {
            delay(100)
            release(1)
        }
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.deleteFav(ReleaseId(1))
        assertEquals(listOf(ReleaseId(1)), viewModel.state.value.deletingItemIds)

        advanceUntilIdle()
        coVerify { favoriteRepository.deleteFavorite(ReleaseId(1)) }
        assertEquals(listOf(ReleaseId(2)), viewModel.state.value.data.data?.map { it.id })
        assertTrue(viewModel.state.value.deletingItemIds.isEmpty())
        verify(exactly = 0) { errorHandler.handle(any()) }
    }

    @Test
    fun `delete favorite failure reports error and keeps item`() = runTest(dispatcher) {
        pages[1] = listOf(release(1), release(2))
        coEvery { favoriteRepository.deleteFavorite(ReleaseId(1)) } throws IOException("offline")
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.deleteFav(ReleaseId(1))
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertEquals(listOf(ReleaseId(1), ReleaseId(2)), viewModel.state.value.data.data?.map { it.id })
        assertTrue(viewModel.state.value.deletingItemIds.isEmpty())
    }

    @Test
    fun `release clicks navigate, copy, share and add shortcut`() = runTest(dispatcher) {
        val first = release(1)
        pages[1] = listOf(first)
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
        verify { shortcutHelper.addShortcut(first) }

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
