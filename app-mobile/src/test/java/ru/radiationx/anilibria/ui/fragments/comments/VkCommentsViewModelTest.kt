package ru.radiationx.anilibria.ui.fragments.comments

import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AuthVkRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.ui.common.webpage.WebPageError
import ru.radiationx.anilibria.ui.common.webpage.WebPageViewState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseExtra
import ru.radiationx.data.datasource.holders.AuthHolder
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.domain.page.VkComments
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.PageRepository
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class VkCommentsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val pageRepository = mockk<PageRepository>(relaxed = true)
    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val authHolder = mockk<AuthHolder>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)

    private val authFlow = MutableStateFlow(AuthState.AUTH_SKIPPED)
    private val vkAuthFlow = MutableStateFlow(false)
    private val releaseFlow = MutableStateFlow(sampleRelease())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { authRepository.observeAuthState() } returns authFlow
        every { authHolder.observeVkAuthChange() } returns vkAuthFlow
        every { releaseInteractor.observeFull(any(), any()) } returns releaseFlow
        coEvery { pageRepository.getComments() } returns VkComments("https://vk.com/", "script.js")
        coEvery { pageRepository.checkVkBlocked() } returns false
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleRelease(code: String = "release-code") = Release(
        id = ReleaseId(55),
        code = ReleaseCode(code),
        names = listOf("Тайтл", "Title"),
        series = null,
        poster = null,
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
        description = null,
        announce = null,
        favoriteInfo = FavoriteInfo(0, false),
        link = null,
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

    private fun createViewModel(release: Release = sampleRelease()) = VkCommentsViewModel(
        argExtra = ReleaseExtra(id = release.id, code = release.code, release = release),
        authRepository = authRepository,
        pageRepository = pageRepository,
        releaseInteractor = releaseInteractor,
        authHolder = authHolder,
        navigator = navigator,
        errorHandler = errorHandler,
    )

    @Test
    fun `init loads comments url and script and emits reload on auth changes`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        val data = requireNotNull(state.data.data)
        assertEquals("https://vk.com/release/release-code.html", data.url)
        assertEquals("script.js", data.script)
        assertFalse(state.data.loading)
        assertNull(state.data.error)
        assertEquals(WebPageViewState.Loading, state.pageState)
        assertFalse(state.jsErrorVisible)
        assertFalse(state.vkBlockedVisible)
        coVerify(exactly = 1) { pageRepository.getComments() }
        coVerify(exactly = 1) { pageRepository.checkVkBlocked() }

        val events = mutableListOf<Unit>()
        backgroundScope.launch(dispatcher) { viewModel.reloadEvent.collect { events += it } }
        advanceUntilIdle()
        events.clear()

        authFlow.value = AuthState.AUTH
        advanceUntilIdle()
        assertEquals(1, events.size)

        vkAuthFlow.value = true
        advanceUntilIdle()
        assertEquals(2, events.size)

        viewModel.pageReload()
        advanceUntilIdle()
        assertEquals(3, events.size)
    }

    @Test
    fun `refresh reloads comments and updates release url`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(
            "https://vk.com/release/release-code.html",
            viewModel.state.value.data.data?.url
        )

        coEvery { pageRepository.getComments() } coAnswers {
            delay(100)
            VkComments("https://vk.com/", "new-script.js")
        }
        val newRelease = sampleRelease(code = "new-code")
        releaseFlow.value = newRelease
        viewModel.refresh()
        assertTrue(viewModel.state.value.data.loading)

        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.data.loading)
        assertEquals("https://vk.com/release/new-code.html", state.data.data?.url)
        assertEquals("new-script.js", state.data.data?.script)
    }

    @Test
    fun `comments failure reports error and retry recovers`() = runTest(dispatcher) {
        coEvery { pageRepository.getComments() } throws IOException("vk")
        val viewModel = createViewModel()
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNotNull(viewModel.state.value.data.error)
        assertNull(viewModel.state.value.data.data)
        assertFalse(viewModel.state.value.data.loading)

        coEvery { pageRepository.getComments() } returns VkComments("https://vk.com/", "script.js")
        viewModel.refresh()
        advanceUntilIdle()

        verify(exactly = 1) { errorHandler.handle(any()) }
        assertNull(viewModel.state.value.data.error)
        assertEquals("https://vk.com/release/release-code.html", viewModel.state.value.data.data?.url)
    }

    @Test
    fun `vk blocked state is shown and can be closed`() = runTest(dispatcher) {
        coEvery { pageRepository.checkVkBlocked() } returns true
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.vkBlockedVisible)

        viewModel.closeVkBlockedError()
        assertFalse(viewModel.state.value.vkBlockedVisible)
    }

    @Test
    fun `vk blocked check failure does not show blocked banner or error`() = runTest(dispatcher) {
        coEvery { pageRepository.checkVkBlocked() } throws IOException("network")
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.vkBlockedVisible)
        verify(exactly = 0) { errorHandler.handle(any()) }
        assertNotNull(viewModel.state.value.data.data)
        viewModel.closeVkBlockedError()
        assertFalse(viewModel.state.value.vkBlockedVisible)
    }

    @Test
    fun `js error banner appears and stays closed after dismissal`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.jsErrorVisible)

        viewModel.notifyNewJsError()
        assertTrue(viewModel.state.value.jsErrorVisible)

        viewModel.closeJsError()
        assertFalse(viewModel.state.value.jsErrorVisible)

        viewModel.notifyNewJsError()
        assertFalse(viewModel.state.value.jsErrorVisible)
    }

    @Test
    fun `auth request waits for visibility and navigates to vk auth`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.authRequest("https://auth/1")
        advanceUntilIdle()
        verify(exactly = 0) { navigator.navigate(any()) }

        viewModel.setVisibleToUser(true)
        advanceUntilIdle()
        verify(exactly = 1) { navigator.navigate(AuthVkRoute("https://auth/1")) }

        // запрос выполнен один раз — повторная видимость не навигирует снова
        viewModel.setVisibleToUser(false)
        viewModel.setVisibleToUser(true)
        advanceUntilIdle()
        verify(exactly = 1) { navigator.navigate(any()) }

        // пока экран видим, новый запрос выполняется сразу
        viewModel.authRequest("https://auth/2")
        advanceUntilIdle()
        verify { navigator.navigate(AuthVkRoute("https://auth/2")) }

        // скрытый экран запоминает только последний запрос
        viewModel.setVisibleToUser(false)
        viewModel.authRequest("https://auth/3")
        viewModel.authRequest("https://auth/4")
        advanceUntilIdle()
        verify(exactly = 2) { navigator.navigate(any()) }
        viewModel.setVisibleToUser(true)
        advanceUntilIdle()
        verify { navigator.navigate(AuthVkRoute("https://auth/4")) }
        verify(exactly = 0) { navigator.navigate(AuthVkRoute("https://auth/3")) }
    }

    @Test
    fun `page state callbacks update web page state`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onNewPageState(WebPageViewState.Success)
        assertEquals(WebPageViewState.Success, viewModel.state.value.pageState)

        val error = WebPageError(500, "Ошибка", "https://vk.com")
        viewModel.onNewPageState(WebPageViewState.Error(error))
        assertEquals(WebPageViewState.Error(error), viewModel.state.value.pageState)

        viewModel.onPageLoaded()
        viewModel.onPageCommitError(Exception("commit"))
        assertEquals(WebPageViewState.Error(error), viewModel.state.value.pageState)
    }
}
