package ru.radiationx.anilibria.ui.fragments.kodik

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.navigation.SettingsRoute
import ru.radiationx.data.entity.domain.kodik.KodikEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPage
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikTranslation
import ru.radiationx.data.repository.KodikRepository
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class KodikViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = mockk<KodikRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private lateinit var tokenFlow: MutableStateFlow<String>

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        tokenFlow = MutableStateFlow("token")
        every { repository.observeToken() } returns tokenFlow
        coEvery { repository.catalog(any(), any(), any()) } returns page()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun release(id: String, title: String = "Тайтл $id") = KodikRelease(
        id = id,
        type = "anime-serial",
        link = "//kodik.info/serial/$id",
        title = title,
        titleOrig = null,
        otherTitle = null,
        year = 2020,
        translation = KodikTranslation(1, "AniDUB", "voice"),
        quality = "720p",
        shikimoriId = null,
        kinopoiskId = null,
        imdbId = null,
        episodesCount = 1,
        lastSeason = null,
        lastEpisode = null,
        poster = "//img/$id.jpg",
        description = null,
        genres = listOf("Экшен"),
        rating = 8.0,
        ageRating = null,
        kind = null,
        status = null,
        studios = emptyList(),
        seasons = emptyList(),
        episodes = listOf(KodikEpisode(1, "1", null, "https://kodik/info/$id")),
    )

    private fun page(vararg releases: KodikRelease, next: String? = null) =
        KodikPage(items = releases.toList(), nextPage = next, total = releases.size)

    private fun newViewModel() = KodikViewModel(navigator, repository)

    @Test
    fun `initial token loads catalog with force and groups items`() = runTest(dispatcher) {
        coEvery { repository.catalog("", null, true) } returns
            page(release("1"), release("2", "Другой"), next = "page-2")

        val viewModel = newViewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.hasToken)
        assertFalse(state.loading)
        assertEquals(2, state.items.size)
        assertEquals("page-2", state.nextPage)
        assertNull(state.error)
        coVerify(exactly = 1) { repository.catalog("", null, true) }
    }

    @Test
    fun `query change debounces and reloads trimmed search query`() = runTest(dispatcher) {
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onQueryChange(" Na")
        advanceTimeBy(200)
        viewModel.onQueryChange("  Naruto  ")
        advanceTimeBy(499)
        runCurrent()
        coVerify(exactly = 0) { repository.catalog("Naruto", null, false) }

        advanceTimeBy(1)
        advanceUntilIdle()
        assertEquals("  Naruto  ", viewModel.state.value.query)
        coVerify(exactly = 1) { repository.catalog("Naruto", null, false) }
        coVerify(exactly = 0) { repository.catalog("Na", null, false) }
    }

    @Test
    fun `refresh reloads force and keeps state on error`() = runTest(dispatcher) {
        coEvery { repository.catalog("", null, true) } returns page(release("1"))
        val viewModel = newViewModel()
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.items.size)

        coEvery { repository.catalog("", null, true) } throws IOException("offline")
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(1, state.items.size)
        assertTrue(state.error.orEmpty().contains("Нет соединения с сервером Kodik"))
        assertFalse(state.refreshing)
        assertFalse(state.loading)
    }

    @Test
    fun `loadMore appends page and handles error with retry`() = runTest(dispatcher) {
        coEvery { repository.catalog("", null, true) } returns page(release("1"), next = "page-2")
        val viewModel = newViewModel()
        advanceUntilIdle()

        coEvery { repository.catalog("", "page-2", false) } throws IOException("offline")
        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals("Нет соединения с сервером Kodik", viewModel.state.value.loadMoreError)
        assertFalse(viewModel.state.value.loadingMore)

        coEvery { repository.catalog("", "page-2", false) } returns page(release("2"))
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(2, state.items.size)
        assertNull(state.loadMoreError)
        assertNull(state.nextPage)
        assertFalse(state.loadingMore)
    }

    @Test
    fun `missing token resets state and cancels loading`() = runTest(dispatcher) {
        val viewModel = newViewModel()
        advanceUntilIdle()
        tokenFlow.value = ""
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.hasToken)
        assertTrue(state.items.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `error mappings for token, api, io and unknown`() {
        assertEquals(
            "Не задан API-токен Kodik. Укажите его в настройках.",
            ru.radiationx.data.entity.domain.kodik.KodikTokenMissingException().toUserMessage(),
        )
        assertEquals(
            "custom api",
            ru.radiationx.data.entity.domain.kodik.KodikApiException("custom api").toUserMessage(),
        )
        assertEquals(
            "Нет соединения с сервером Kodik",
            IOException("x").toUserMessage(),
        )
        assertEquals("boom", IllegalStateException("boom").toUserMessage())
        assertEquals("Не удалось загрузить данные", IllegalStateException().toUserMessage())
    }

    @Test
    fun `item click navigates to title and settings action opens settings`() = runTest(dispatcher) {
        val item = KodikMatcherHolder.itemFor(release("1"))
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onItemClick(item)
        viewModel.onOpenSettings()

        val slot = mutableListOf<ru.radiationx.anilibria.navigation.AppRoute>()
        verify { navigator.navigate(capture(slot)) }
        assertTrue(slot[0] is KodikTitleRoute)
        val route = slot[0] as KodikTitleRoute
        assertEquals("1", route.id)
        assertEquals(2020, route.year)
        assertEquals("Тайтл 1", route.title)
        assertEquals(SettingsRoute, slot[1])
    }

    private object KodikMatcherHolder {
        fun itemFor(release: KodikRelease): ru.radiationx.data.entity.domain.kodik.KodikCatalogItem {
            return ru.radiationx.data.kodik.KodikMatcher.groupForCatalog(listOf(release)).single()
        }
    }
}
