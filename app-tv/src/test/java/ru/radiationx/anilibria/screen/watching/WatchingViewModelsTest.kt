package ru.radiationx.anilibria.screen.watching

import androidx.lifecycle.LifecycleOwner
import io.mockk.coEvery
import io.mockk.coVerify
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
import ru.radiationx.anilibria.screen.main.MainFavoritesViewModel
import ru.radiationx.anilibria.testutil.awaitCondition
import ru.radiationx.anilibria.testutil.tvAccess
import ru.radiationx.anilibria.testutil.tvPage
import ru.radiationx.anilibria.testutil.tvRelease
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.domain.HistoryReleases
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.FavoriteRepository
import ru.radiationx.data.repository.HistoryRepository
import ru.radiationx.data.repository.SearchRepository
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class WatchingViewModelsTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val owner = mockk<LifecycleOwner>(relaxed = true)

    private val favoriteRepository = mockk<FavoriteRepository>(relaxed = true)
    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val converter = mockk<CardsDataConverter>(relaxed = true)
    private val cardRouter = mockk<LibriaCardRouter>(relaxed = true)
    private val historyRepository = mockk<HistoryRepository>(relaxed = true)
    private val episodesCheckerHolder = mockk<EpisodesCheckerHolder>(relaxed = true)
    private val searchRepository = mockk<SearchRepository>(relaxed = true)

    private val authFlow = MutableStateFlow(AuthState.NO_AUTH)
    private val episodesFlow = MutableStateFlow(emptyList<ru.radiationx.data.entity.domain.release.EpisodeAccess>())
    private val historyFlow = MutableStateFlow(HistoryReleases(emptyList(), 0))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { authRepository.observeAuthState() } returns authFlow
        every { episodesCheckerHolder.observeEpisodes() } returns episodesFlow
        every { historyRepository.observeReleases(any()) } returns historyFlow
        every { converter.toCard(any<Release>()) } answers {
            val release = firstArg<Release>()
            LibriaCard(
                title = release.title.orEmpty(),
                description = "desc-${release.id.id}",
                image = release.poster.orEmpty(),
                type = LibriaCard.Type.Release(release.id),
            )
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun List<ru.radiationx.anilibria.common.CardItem>.releaseCards() =
        filterIsInstance<LibriaCard>()

    @Test
    fun `watching favorites loads on resume and refreshes on auth changes`() {
        val release = tvRelease(1, title = "Избранный")
        val requested = CopyOnWriteArrayList<Int>()
        coEvery { favoriteRepository.getFavorites(any()) } answers {
            val page = firstArg<Int>()
            requested += page
            tvPage(listOf(release), page = page)
        }
        val viewModel = WatchingFavoritesViewModel(
            favoriteRepository = favoriteRepository,
            releaseInteractor = releaseInteractor,
            authRepository = authRepository,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        assertTrue(requested.isEmpty())
        assertEquals("Избранное", viewModel.rowTitle.value)
        assertTrue(viewModel.cardsData.value.isEmpty())

        viewModel.onResume(owner)
        awaitCondition { requested == listOf(1) && viewModel.cardsData.value.isNotEmpty() }
        val cards = viewModel.cardsData.value.releaseCards()
        assertEquals(listOf("Избранный"), cards.map { it.title })
        verify { releaseInteractor.updateItemsCache(listOf(release)) }

        viewModel.onLibriaCardClick(cards.single())
        verify { cardRouter.navigate(cards.single()) }

        authFlow.value = AuthState.AUTH
        awaitCondition { requested.size == 2 }
        awaitCondition { viewModel.cardsData.value.none { it is ru.radiationx.anilibria.common.LoadingCard } }

        // выход и повторный вход снова обновляют список
        authFlow.value = AuthState.NO_AUTH
        authFlow.value = AuthState.AUTH
        awaitCondition { requested.size == 3 }
        assertEquals(listOf(1, 1, 1), requested)
    }

    @Test
    fun `main favorites sorts releases by update date and caches unsorted data`() {
        val old = tvRelease(1, title = "Старый", torrentUpdate = 10)
        val fresh = tvRelease(2, title = "Свежий", torrentUpdate = 30)
        val middle = tvRelease(3, title = "Средний", torrentUpdate = 20)
        val requested = CopyOnWriteArrayList<Int>()
        coEvery { favoriteRepository.getFavorites(any()) } answers {
            val page = firstArg<Int>()
            requested += page
            tvPage(listOf(old, fresh, middle), page = page)
        }
        val viewModel = MainFavoritesViewModel(
            releaseInteractor = releaseInteractor,
            favoriteRepository = favoriteRepository,
            authRepository = authRepository,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        assertTrue(requested.isEmpty())
        assertEquals("Обновления в избранном", viewModel.rowTitle.value)

        viewModel.onResume(owner)
        awaitCondition { requested == listOf(1) && viewModel.cardsData.value.isNotEmpty() }

        assertEquals(
            listOf("Свежий", "Средний", "Старый"),
            viewModel.cardsData.value.releaseCards().map { it.title }
        )
        verify { releaseInteractor.updateItemsCache(listOf(old, fresh, middle)) }

        val firstCard = viewModel.cardsData.value.releaseCards().first()
        viewModel.onLibriaCardClick(firstCard)
        verify { cardRouter.navigate(firstCard) }

        authFlow.value = AuthState.AUTH
        awaitCondition { requested.size == 2 }
        awaitCondition { viewModel.cardsData.value.none { it is ru.radiationx.anilibria.common.LoadingCard } }
        authFlow.value = AuthState.NO_AUTH
        authFlow.value = AuthState.AUTH
        awaitCondition { requested.size == 3 }
        assertEquals(listOf(1, 1, 1), requested)
    }

    @Test
    fun `watching history loads all releases without load more card`() {
        val releases = (1..12).map { tvRelease(it, title = "R$it") }
        val calls = AtomicInteger(0)
        coEvery { historyRepository.getReleases(any()) } answers {
            calls.incrementAndGet()
            HistoryReleases(releases, releases.size)
        }
        val viewModel = WatchingHistoryViewModel(
            historyRepository = historyRepository,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        awaitCondition { viewModel.cardsData.value.size == 12 }

        assertEquals("История", viewModel.rowTitle.value)
        assertEquals((1..12).map { "R$it" }, viewModel.cardsData.value.releaseCards().map { it.title })
        assertTrue(viewModel.cardsData.value.none { it is LinkCard })
        assertEquals(1, calls.get())

        viewModel.onResume(owner)
        awaitCondition { calls.get() == 2 }
        assertEquals(2, calls.get())

        val card = viewModel.cardsData.value.releaseCards().first()
        viewModel.onLibriaCardClick(card)
        verify { cardRouter.navigate(card) }
    }

    @Test
    fun `watching continue orders releases by last access and describes stopped episode`() {
        val r10 = tvRelease(10, title = "R10")
        val r20 = tvRelease(20, title = "R20")
        val r30 = tvRelease(30, title = "R30")
        coEvery { episodesCheckerHolder.getEpisodes() } returns listOf(
            tvAccess("e2", 10, lastAccess = 200),
            tvAccess("e5", 20, lastAccess = 500),
            tvAccess("e1", 10, lastAccess = 100),
        )
        coEvery { historyRepository.getReleases(any()) } returns HistoryReleases(
            items = listOf(r10, r20, r30),
            total = 3,
        )
        coEvery { releaseInteractor.getAccesses(any()) } answers {
            when (firstArg<ReleaseId>()) {
                ReleaseId(10) -> listOf(
                    tvAccess("e1", 10, lastAccess = 100),
                    tvAccess("e2", 10, lastAccess = 200, seek = 5000),
                )
                else -> emptyList()
            }
        }
        val viewModel = WatchingContinueViewModel(
            releaseInteractor = releaseInteractor,
            historyRepository = historyRepository,
            episodesCheckerHolder = episodesCheckerHolder,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        awaitCondition { viewModel.cardsData.value.size == 2 }

        assertEquals("Продолжить просмотр", viewModel.rowTitle.value)
        val cards = viewModel.cardsData.value.releaseCards()
        assertEquals(listOf("R10", "R20"), cards.map { it.title })
        assertEquals("Вы остановились на e2 серии", cards[0].description)
        assertEquals("Вы остановились на null серии", cards[1].description)
        assertTrue(viewModel.cardsData.value.none { it is LinkCard })
        coVerify(exactly = 0) { releaseInteractor.getAccesses(ReleaseId(30)) }

        viewModel.onLibriaCardClick(cards[0])
        verify { cardRouter.navigate(cards[0]) }
    }

    @Test
    fun `watching continue with empty episodes does not load history`() {
        val episodeCalls = AtomicInteger(0)
        val historyCalls = AtomicInteger(0)
        coEvery { episodesCheckerHolder.getEpisodes() } answers {
            episodeCalls.incrementAndGet()
            emptyList()
        }
        coEvery { historyRepository.getReleases(any()) } answers {
            historyCalls.incrementAndGet()
            HistoryReleases(emptyList(), 0)
        }
        val viewModel = WatchingContinueViewModel(
            releaseInteractor = releaseInteractor,
            historyRepository = historyRepository,
            episodesCheckerHolder = episodesCheckerHolder,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        awaitCondition { episodeCalls.get() == 1 }
        Thread.sleep(50)

        assertEquals(0, historyCalls.get())
        assertTrue(viewModel.cardsData.value.isEmpty())
    }

    @Test
    fun `watching recommends builds top genres form and maps search results`() {
        val releases = listOf(
            tvRelease(1, genres = listOf("A")),
            tvRelease(2, genres = listOf("A", "B")),
            tvRelease(3, genres = listOf("A", "B", "C")),
            tvRelease(4, genres = listOf("A", "B", "C", "D")),
        )
        val resultRelease = tvRelease(99, title = "Рекомендованный")
        coEvery { historyRepository.getReleases(any()) } returns HistoryReleases(releases, releases.size)
        var capturedForm: SearchForm? = null
        var capturedPage: Int? = null
        coEvery { searchRepository.searchReleases(any(), any()) } answers {
            capturedForm = firstArg<SearchForm>()
            capturedPage = secondArg<Int>()
            tvPage(listOf(resultRelease), page = capturedPage ?: 1)
        }
        val viewModel = WatchingRecommendsViewModel(
            historyRepository = historyRepository,
            searchRepository = searchRepository,
            releaseInteractor = releaseInteractor,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        awaitCondition { viewModel.cardsData.value.any { it is LibriaCard } }

        assertEquals("Рекомендации", viewModel.rowTitle.value)
        assertEquals(
            setOf(
                ru.radiationx.data.entity.domain.release.GenreItem("A", "A"),
                ru.radiationx.data.entity.domain.release.GenreItem("B", "B"),
                ru.radiationx.data.entity.domain.release.GenreItem("C", "C"),
            ),
            capturedForm?.genres
        )
        assertEquals(SearchForm.Sort.RATING, capturedForm?.sort)
        assertEquals(1, capturedPage)
        verify { releaseInteractor.updateItemsCache(listOf(resultRelease)) }
        val cards = viewModel.cardsData.value.releaseCards()
        assertEquals(listOf("Рекомендованный"), cards.map { it.title })
        assertTrue(viewModel.cardsData.value.none { it is LinkCard })

        viewModel.onLibriaCardClick(cards.single())
        verify { cardRouter.navigate(cards.single()) }
    }

    @Test
    fun `watching recommends with empty history searches without genre filter`() {
        coEvery { historyRepository.getReleases(any()) } returns HistoryReleases(emptyList(), 0)
        var capturedForm: SearchForm? = null
        coEvery { searchRepository.searchReleases(any(), any()) } answers {
            capturedForm = firstArg<SearchForm>()
            tvPage(listOf(tvRelease(1, title = "Любой")))
        }
        val viewModel = WatchingRecommendsViewModel(
            historyRepository = historyRepository,
            searchRepository = searchRepository,
            releaseInteractor = releaseInteractor,
            converter = converter,
            cardRouter = cardRouter,
        )

        viewModel.onCreate(owner)
        awaitCondition { viewModel.cardsData.value.any { it is LibriaCard } }

        assertTrue(capturedForm?.genres.isNullOrEmpty())
        assertEquals(listOf("Любой"), viewModel.cardsData.value.releaseCards().map { it.title })
    }

    @Test
    fun `watching rows availability follows episodes, history and auth flows`() {
        val viewModel = WatchingViewModel(
            authRepository = authRepository,
            historyRepository = historyRepository,
            episodesCheckerHolder = episodesCheckerHolder,
        )
        awaitCondition { viewModel.rowListData.value == listOf(WatchingViewModel.RECOMMENDS_ROW_ID) }

        viewModel.onCreate(owner)
        assertEquals(listOf(WatchingViewModel.RECOMMENDS_ROW_ID), viewModel.rowListData.value)

        episodesFlow.value = listOf(tvAccess("e1", 1, lastAccess = 1))
        awaitCondition {
            viewModel.rowListData.value == listOf(
                WatchingViewModel.CONTINUE_ROW_ID,
                WatchingViewModel.RECOMMENDS_ROW_ID,
            )
        }

        historyFlow.value = HistoryReleases(listOf(tvRelease(1)), 1)
        awaitCondition {
            viewModel.rowListData.value == listOf(
                WatchingViewModel.CONTINUE_ROW_ID,
                WatchingViewModel.HISTORY_ROW_ID,
                WatchingViewModel.RECOMMENDS_ROW_ID,
            )
        }

        authFlow.value = AuthState.AUTH
        awaitCondition {
            viewModel.rowListData.value == listOf(
                WatchingViewModel.CONTINUE_ROW_ID,
                WatchingViewModel.HISTORY_ROW_ID,
                WatchingViewModel.FAVORITES_ROW_ID,
                WatchingViewModel.RECOMMENDS_ROW_ID,
            )
        }

        authFlow.value = AuthState.NO_AUTH
        awaitCondition {
            viewModel.rowListData.value == listOf(
                WatchingViewModel.CONTINUE_ROW_ID,
                WatchingViewModel.HISTORY_ROW_ID,
                WatchingViewModel.RECOMMENDS_ROW_ID,
            )
        }

        historyFlow.value = HistoryReleases(emptyList(), 0)
        awaitCondition {
            viewModel.rowListData.value == listOf(
                WatchingViewModel.CONTINUE_ROW_ID,
                WatchingViewModel.RECOMMENDS_ROW_ID,
            )
        }

        episodesFlow.value = emptyList()
        awaitCondition { viewModel.rowListData.value == listOf(WatchingViewModel.RECOMMENDS_ROW_ID) }
    }
}
