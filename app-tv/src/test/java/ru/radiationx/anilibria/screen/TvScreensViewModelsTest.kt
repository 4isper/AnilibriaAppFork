package ru.radiationx.anilibria.screen

import android.content.SharedPreferences
import androidx.lifecycle.LifecycleOwner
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.common.CardsDataConverter
import ru.radiationx.anilibria.common.LibriaCard
import ru.radiationx.anilibria.common.LibriaCardRouter
import ru.radiationx.anilibria.common.fragment.GuidedRouter
import ru.radiationx.anilibria.navigation.TvRouter
import ru.radiationx.anilibria.screen.details.DetailExtra
import ru.radiationx.anilibria.screen.details.other.DetailOtherViewModel
import ru.radiationx.anilibria.screen.player.speed.PlayerSpeedViewModel
import ru.radiationx.anilibria.screen.search.SearchController
import ru.radiationx.anilibria.screen.search.SearchValuesExtra
import ru.radiationx.anilibria.screen.search.SearchViewModel
import ru.radiationx.anilibria.screen.search.genre.SearchGenreViewModel
import ru.radiationx.anilibria.screen.search.year.SearchYearViewModel
import ru.radiationx.anilibria.testutil.FakeSharedPreferences
import ru.radiationx.anilibria.testutil.awaitCondition
import ru.radiationx.anilibria.testutil.tvPage
import ru.radiationx.anilibria.testutil.tvRelease
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.domain.release.GenreItem
import ru.radiationx.data.entity.domain.release.YearItem
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.repository.SearchRepository
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TvScreensViewModelsTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val owner = mockk<LifecycleOwner>(relaxed = true)

    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val guidedRouter = mockk<GuidedRouter>(relaxed = true)
    private val searchRepository = mockk<SearchRepository>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private val converter = mockk<CardsDataConverter>(relaxed = true)
    private val cardRouter = mockk<LibriaCardRouter>(relaxed = true)

    private val genresFlow = MutableStateFlow(
        listOf(GenreItem("Экшен", "action"), GenreItem("Комедия", "comedy"))
    )
    private val yearsFlow = MutableStateFlow(
        listOf(YearItem("2024", "2024"), YearItem("2023", "2023"))
    )
    private val speedsFlow = MutableStateFlow(listOf(0.75f, 1f, 1.5f))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { preferences.availableSpeeds } returns speedsFlow
        every { preferences.playSpeed } returns testPreference("play_speed", 1f)
        every { searchRepository.observeGenres() } returns genresFlow
        every { searchRepository.observeYears() } returns yearsFlow
        coEvery { searchRepository.getGenres() } returns genresFlow.value
        coEvery { searchRepository.getYears() } returns yearsFlow.value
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

    @Test
    fun `detail other clear and mark delegate and close guided router`() = runTest(dispatcher) {
        val viewModel = DetailOtherViewModel(
            argExtra = DetailExtra(ReleaseId(7)),
            releaseInteractor = releaseInteractor,
            guidedRouter = guidedRouter,
        )

        viewModel.onClearClick()
        advanceUntilIdle()
        coVerify { releaseInteractor.resetAccessHistory(ReleaseId(7)) }

        viewModel.onMarkClick()
        advanceUntilIdle()
        coVerify { releaseInteractor.markAllViewed(ReleaseId(7)) }
        verify(exactly = 2) { guidedRouter.close() }
    }

    @Test
    fun `player speed maps current selection and applies chosen speed`() = runTest(dispatcher) {
        val prefs = FakeSharedPreferences()
        val playSpeedPref = AppPreference(
            key = "play_speed",
            sharedPreferences = prefs,
            get = { key -> prefs.getFloat(key, 1f) },
            set = { key, value -> prefs.edit().putFloat(key, value).apply() },
        )
        every { preferences.playSpeed } returns playSpeedPref
        val viewModel = PlayerSpeedViewModel(preferences, guidedRouter)
        advanceUntilIdle()

        assertEquals(PlayerSpeedViewModel.SpeedState(speedsFlow.value, selectedIndex = 1), viewModel.speedState.value)

        viewModel.applySpeed(2)
        verify { guidedRouter.close() }
        assertEquals(1.5f, playSpeedPref.value)

        speedsFlow.value = listOf(1f, 1.5f)
        advanceUntilIdle()
        assertEquals(PlayerSpeedViewModel.SpeedState(listOf(1f, 1.5f), selectedIndex = 1), viewModel.speedState.value)
    }

    @Test
    fun `search genre loads values, applies checked selection and resets`() = runTest(dispatcher) {
        val controller = SearchController()
        val viewModel = SearchGenreViewModel(
            argExtra = SearchValuesExtra(listOf("action")),
            searchRepository = searchRepository,
            searchController = controller,
            guidedRouter = guidedRouter,
        )
        advanceUntilIdle()

        assertFalse(viewModel.progressState.value)
        assertEquals(listOf("Экшен", "Комедия"), viewModel.valuesData.value)
        assertEquals(listOf(0 to true, 1 to false), viewModel.checkedIndicesData.value)
        assertEquals(0, viewModel.selectedIndex.value)
        coVerify { searchRepository.getGenres() }

        viewModel.setSelected(1, true)
        assertEquals(listOf(0 to true, 1 to true), viewModel.checkedIndicesData.value)

        viewModel.setSelected(0, false)
        assertEquals(listOf(0 to false, 1 to true), viewModel.checkedIndicesData.value)

        val events = mutableListOf<Set<GenreItem>>()
        backgroundScope.launch(dispatcher) { controller.genresEvent.collect { events += it } }
        advanceUntilIdle()
        viewModel.applyValues()
        advanceUntilIdle()

        assertEquals(listOf(setOf(GenreItem("Комедия", "comedy"))), events)
        verify { guidedRouter.close() }

        events.clear()
        viewModel.resetSelected()
        assertEquals(listOf(0 to false, 1 to false), viewModel.checkedIndicesData.value)
        viewModel.setSelected(0, false)
        viewModel.applyValues()
        advanceUntilIdle()
        assertEquals(listOf(emptySet<GenreItem>()), events)
    }

    @Test
    fun `search genre handles load failure and still shows observed genres`() = runTest(dispatcher) {
        coEvery { searchRepository.getGenres() } throws IOException("offline")
        val viewModel = SearchGenreViewModel(
            argExtra = SearchValuesExtra(emptyList()),
            searchRepository = searchRepository,
            searchController = SearchController(),
            guidedRouter = guidedRouter,
        )
        advanceUntilIdle()

        assertFalse(viewModel.progressState.value)
        assertEquals(listOf("Экшен", "Комедия"), viewModel.valuesData.value)
        assertEquals(listOf(0 to false, 1 to false), viewModel.checkedIndicesData.value)
    }

    @Test
    fun `search year applies checked years and emits event`() = runTest(dispatcher) {
        val controller = SearchController()
        val viewModel = SearchYearViewModel(
            argExtra = SearchValuesExtra(listOf("2023")),
            searchRepository = searchRepository,
            searchController = controller,
            guidedRouter = guidedRouter,
        )
        advanceUntilIdle()

        assertEquals(listOf("2024", "2023"), viewModel.valuesData.value)
        assertEquals(listOf(0 to false, 1 to true), viewModel.checkedIndicesData.value)
        assertEquals(1, viewModel.selectedIndex.value)

        val events = mutableListOf<Set<YearItem>>()
        backgroundScope.launch(dispatcher) { controller.yearsEvent.collect { events += it } }
        advanceUntilIdle()
        viewModel.setSelected(0, true)
        viewModel.applyValues()
        advanceUntilIdle()

        assertEquals(
            listOf(setOf(YearItem("2024", "2024"), YearItem("2023", "2023"))),
            events
        )
        verify { guidedRouter.close() }
        coVerify { searchRepository.getYears() }
    }

    @Test
    fun `search view model applies form events and loads cards`() = runTest(dispatcher) {
        val router = TvRouter()
        every { converter.toCard(any<ru.radiationx.data.entity.domain.release.Release>()) } answers {
            val release = firstArg<ru.radiationx.data.entity.domain.release.Release>()
            LibriaCard(release.title.orEmpty(), "desc", "img", LibriaCard.Type.Release(release.id))
        }
        val controller = SearchController()
        val form = SearchForm(sort = SearchForm.Sort.DATE, onlyCompleted = true)
        var requestedForm: SearchForm? = null
        var requestedPage: Int? = null
        val release = tvRelease(55, title = "Найденный")
        coEvery { searchRepository.searchReleases(any(), any()) } answers {
            requestedForm = firstArg<SearchForm>()
            requestedPage = secondArg<Int>()
            tvPage(listOf(release), page = requestedPage ?: 1)
        }
        val viewModel = SearchViewModel(
            searchRepository = searchRepository,
            converter = converter,
            router = router,
            cardRouter = cardRouter,
            searchController = controller,
        )

        viewModel.onCreate(owner)
        assertTrue(viewModel.cardsData.value.isEmpty())

        controller.applyFormEvent.set(form)
        awaitCondition { viewModel.cardsData.value.any { it is LibriaCard } }

        assertEquals(form, requestedForm)
        assertEquals(1, requestedPage)
        assertFalse(viewModel.progressState.value)
        val card = viewModel.cardsData.value.filterIsInstance<LibriaCard>().single()
        assertEquals("Найденный", card.title)

        viewModel.onSearchClick()
        assertTrue(router.current is SuggestionsScreen)

        viewModel.onLibriaCardClick(card)
        verify { cardRouter.navigate(card) }
    }
}
