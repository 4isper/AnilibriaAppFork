package ru.radiationx.anilibria.ui.fragments.search

import android.content.SharedPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.holders.ReleaseUpdateHolder
import ru.radiationx.data.entity.domain.Paginated
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.GenreItem
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.ReleaseUpdate
import ru.radiationx.data.entity.domain.release.SeasonItem
import ru.radiationx.data.entity.domain.release.YearItem
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.data.repository.SearchRepository
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val searchRepository = mockk<SearchRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val releaseUpdateHolder = mockk<ReleaseUpdateHolder>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private val shortcutHelper = mockk<ShortcutHelper>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)

    private val genresFlow = MutableStateFlow<List<GenreItem>>(emptyList())
    private val yearsFlow = MutableStateFlow<List<YearItem>>(emptyList())
    private val updatesFlow = MutableStateFlow<List<ReleaseUpdate>>(emptyList())
    private lateinit var searchRemindPref: AppPreference<Boolean>

    private val searchCalls = mutableListOf<Pair<SearchForm, Int>>()
    private var pages: Map<Int, List<Release>> = emptyMap()

    private val genreAction = GenreItem("Экшен", "action")
    private val year2024 = YearItem("2024", "2024")
    private val seasonWinter = SeasonItem("Зима", "winter")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        searchRemindPref = testPreference("search_remind", true)
        every { preferences.searchRemind } returns searchRemindPref
        every { releaseUpdateHolder.observeEpisodes() } returns updatesFlow
        every { searchRepository.observeGenres() } returns genresFlow
        every { searchRepository.observeYears() } returns yearsFlow
        coEvery { searchRepository.getGenres() } returns listOf(genreAction)
        coEvery { searchRepository.getYears() } returns listOf(year2024)
        coEvery { searchRepository.getSeasons() } returns listOf(seasonWinter)
        coEvery { searchRepository.searchReleases(any(), any()) } answers {
            val form = firstArg<SearchForm>()
            val page = secondArg<Int>()
            searchCalls += form to page
            Paginated(
                data = pages[page].orEmpty(),
                page = page,
                allPages = 2,
                perPage = 10,
                allItems = 20,
            )
        }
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

    private fun release(
        id: Int,
        code: String = "code-$id",
        title: String = "Тайтл $id",
        series: String? = null,
        torrentUpdate: Int = 0,
    ) = Release(
        id = ReleaseId(id),
        code = ReleaseCode(code),
        names = listOf(title, "$title eng"),
        series = series,
        poster = "//poster/$id",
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
        link = "https://anilibria/$code",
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

    private fun createViewModel(genre: String? = null) = CatalogViewModel(
        argExtra = CatalogExtra(genre),
        searchRepository = searchRepository,
        navigator = navigator,
        errorHandler = errorHandler,
        releaseUpdateHolder = releaseUpdateHolder,
        appPreferences = preferences,
        shortcutHelper = shortcutHelper,
        systemUtils = systemUtils,
    )

    @Test
    fun `init loads filters, applies genre extra and maps search results`() = runTest(dispatcher) {
        genresFlow.value = listOf(genreAction, GenreItem("Комедия", "comedy"))
        yearsFlow.value = listOf(year2024, YearItem("2023", "2023"))
        pages = mapOf(1 to listOf(release(1, series = "2"), release(2, torrentUpdate = 20)))
        updatesFlow.value = listOf(ReleaseUpdate(ReleaseId(2), timestamp = 30, lastOpenTimestamp = 10))

        val viewModel = createViewModel(genre = "Экшен")
        advanceUntilIdle()

        val filters = viewModel.filterState.value
        assertEquals(listOf(genreAction, GenreItem("Комедия", "comedy")), filters.genres)
        assertEquals(2, filters.years.size)
        assertEquals(listOf(seasonWinter), filters.seasons)
        assertEquals(setOf(GenreItem("Экшен", "Экшен")), filters.form.genres)

        // поиск идёт с жанром из extra
        val firstCall = searchCalls.first()
        assertEquals(1, firstCall.second)
        assertEquals(setOf(GenreItem("Экшен", "Экшен")), firstCall.first.genres)

        val state = viewModel.state.value
        assertNotNull(state.remindText)
        val items = requireNotNull(state.data.data)
        assertEquals(2, items.size)
        assertEquals("Тайтл 1 (2)", items[0].title)
        assertFalseIsNew(items[0])
        assertEquals("Тайтл 2", items[1].title)
        assertTrue(items[1].isNew)
        assertEquals("//poster/1", items[0].posterUrl)
        assertEquals("Описание Тайтл 1", items[0].description)
        assertTrue(state.data.hasMoreData)
        assertNull(state.data.error)
    }

    private fun assertFalseIsNew(item: ru.radiationx.anilibria.model.ReleaseItemState) {
        org.junit.Assert.assertFalse(item.isNew)
    }

    @Test
    fun `filters react to holder flows and remind preference disables hint`() = runTest(dispatcher) {
        searchRemindPref = testPreference("search_remind", false)
        every { preferences.searchRemind } returns searchRemindPref
        pages = mapOf(1 to listOf(release(1)))
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertNull(viewModel.state.value.remindText)

        genresFlow.value = listOf(genreAction)
        yearsFlow.value = listOf(year2024)
        advanceUntilIdle()

        assertEquals(listOf(genreAction), viewModel.filterState.value.genres)
        assertEquals(listOf(year2024), viewModel.filterState.value.years)
    }

    @Test
    fun `filter initialization failures are reported but search still works`() = runTest(dispatcher) {
        val error = IOException("filters")
        coEvery { searchRepository.getGenres() } throws error
        coEvery { searchRepository.getYears() } throws error
        coEvery { searchRepository.getSeasons() } throws error
        pages = mapOf(1 to listOf(release(1)))

        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 3) { errorHandler.handle(any()) }
        assertEquals(listOf(release(1)).size, viewModel.state.value.data.data?.size)
        assertTrue(viewModel.filterState.value.seasons.isEmpty())
    }

    @Test
    fun `initial search failure reports error and exposes error state`() = runTest(dispatcher) {
        coEvery { searchRepository.searchReleases(any(), any()) } throws IOException("offline")
        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNull(viewModel.state.value.data.data)
        assertNotNull(viewModel.state.value.data.error)
    }

    @Test
    fun `load more requests next page and appends results`() = runTest(dispatcher) {
        pages = mapOf(
            1 to listOf(release(1), release(2)),
            2 to listOf(release(3)),
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(2, viewModel.state.value.data.data?.size)

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf(1, 2), searchCalls.map { it.second })
        val items = requireNotNull(viewModel.state.value.data.data)
        assertEquals(listOf(ReleaseId(1), ReleaseId(2), ReleaseId(3)), items.map { it.id })
    }

    @Test
    fun `empty first page clears has more data`() = runTest(dispatcher) {
        pages = mapOf(1 to emptyList())
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.data.data.orEmpty().isEmpty())
        org.junit.Assert.assertFalse(viewModel.state.value.data.hasMoreData)
        viewModel.loadMore()
        advanceUntilIdle()
        coVerify(exactly = 1) { searchRepository.searchReleases(any(), any()) }
    }

    @Test
    fun `show dialog emits filter state and accept refreshes only on change`() = runTest(dispatcher) {
        pages = mapOf(1 to listOf(release(1)))
        val viewModel = createViewModel()
        advanceUntilIdle()
        val initialCalls = searchCalls.size

        val events = mutableListOf<CatalogFilterState>()
        backgroundScope.launch(dispatcher) { viewModel.showFilterAction.collect { events += it } }
        viewModel.showDialog()
        assertEquals(viewModel.filterState.value, events.single())

        // тот же фильтр — повторного запроса нет
        viewModel.onAcceptDialog(viewModel.filterState.value)
        advanceUntilIdle()
        assertEquals(initialCalls, searchCalls.size)

        // изменённый фильтр — обновляем форму и перезагружаем первую страницу
        val newForm = viewModel.filterState.value.form.copy(
            sort = SearchForm.Sort.DATE,
            onlyCompleted = true,
            genres = setOf(genreAction),
        )
        val newState = viewModel.filterState.value.copy(form = newForm)
        pages = mapOf(1 to listOf(release(5)))
        viewModel.onAcceptDialog(newState)
        advanceUntilIdle()

        assertEquals(newState, viewModel.filterState.value)
        assertEquals(initialCalls + 1, searchCalls.size)
        val lastCall = searchCalls.last()
        assertEquals(1, lastCall.second)
        assertEquals(newForm, lastCall.first)
        assertEquals(listOf(ReleaseId(5)), viewModel.state.value.data.data?.map { it.id })
    }

    @Test
    fun `refresh and load more use current accepted filter`() = runTest(dispatcher) {
        pages = mapOf(1 to listOf(release(1)))
        val viewModel = createViewModel()
        advanceUntilIdle()

        val newForm = viewModel.filterState.value.form.copy(
            years = setOf(year2024),
            seasons = setOf(seasonWinter),
            onlyCompleted = true,
        )
        val newState = viewModel.filterState.value.copy(form = newForm)
        pages = mapOf(1 to listOf(release(7)), 2 to listOf(release(8)))
        viewModel.onAcceptDialog(newState)
        advanceUntilIdle()

        viewModel.refreshReleases()
        advanceUntilIdle()
        assertEquals(newForm, searchCalls.last().first)
        assertEquals(1, searchCalls.last().second)

        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(newForm, searchCalls.last().first)
        assertEquals(2, searchCalls.last().second)
        assertEquals(listOf(ReleaseId(7), ReleaseId(8)), viewModel.state.value.data.data?.map { it.id })
    }

    @Test
    fun `remind close disables search hint preference`() = runTest(dispatcher) {
        pages = mapOf(1 to listOf(release(1)))
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertNotNull(viewModel.state.value.remindText)

        viewModel.onRemindClose()

        org.junit.Assert.assertFalse(searchRemindPref.value)
    }

    @Test
    fun `release clicks navigate, copy, share and add shortcut`() = runTest(dispatcher) {
        val first = release(1, code = "first-code", title = "Первый")
        pages = mapOf(1 to listOf(first))
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.state.value.data.data!!.single()

        viewModel.onItemClick(item)
        verify { navigator.navigate(ReleaseRoute(id = 1, code = "first-code")) }

        viewModel.onCopyClick(item)
        verify { systemUtils.copyToClipBoard("https://anilibria/first-code") }

        viewModel.onShareClick(item)
        verify { systemUtils.shareText("https://anilibria/first-code") }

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
