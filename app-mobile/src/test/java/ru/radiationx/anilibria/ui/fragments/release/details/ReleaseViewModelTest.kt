package ru.radiationx.anilibria.ui.fragments.release.details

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.HistoryRepository
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val historyRepository = mockk<HistoryRepository>(relaxed = true)
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val commentsNotifier = ReleaseCommentsNotifier()

    private val releaseId = ReleaseId(42)
    private val releaseCode = ReleaseCode("release-code")

    private lateinit var releaseFlow: MutableStateFlow<Release>
    private val authFlow = MutableStateFlow(AuthState.AUTH_SKIPPED)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        releaseFlow = MutableStateFlow(sampleRelease())
        every { releaseInteractor.getItem(any(), any()) } returns null
        every { releaseInteractor.observeFull(any(), any()) } returns releaseFlow
        every { authRepository.observeAuthState() } returns authFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleRelease(link: String? = "https://anilibria/link") = Release(
        id = releaseId,
        code = releaseCode,
        names = listOf("Тайтл", "Title"),
        series = null,
        poster = "//poster/42",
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

    private fun createViewModel(release: Release? = null) = ReleaseViewModel(
        argExtra = ReleaseExtra(id = releaseId, code = releaseCode, release = release),
        releaseInteractor = releaseInteractor,
        historyRepository = historyRepository,
        authRepository = authRepository,
        navigator = navigator,
        errorHandler = errorHandler,
        commentsNotifier = commentsNotifier,
    )

    @Test
    fun `init uses local release and observes updates with history caching`() = runTest(dispatcher) {
        coEvery { releaseInteractor.loadRelease(any(), any()) } returns sampleRelease()
        val local = sampleRelease()
        val viewModel = createViewModel(release = local)

        val initial = viewModel.state.value
        assertEquals("//poster/42", initial.poster)
        assertEquals("Тайтл / Title", initial.title)
        assertFalse(initial.loading)

        val updated = sampleRelease(link = "https://anilibria/new").copy(poster = "//poster/new")
        releaseFlow.value = updated
        advanceUntilIdle()

        assertEquals("//poster/new", viewModel.state.value.poster)
        coVerify { historyRepository.putRelease(updated) }
    }

    @Test
    fun `init falls back to cached item from interactor`() = runTest(dispatcher) {
        val cached = sampleRelease().copy(poster = "//poster/cached")
        every { releaseInteractor.getItem(releaseId, releaseCode) } returns cached
        releaseFlow.value = cached
        coEvery { releaseInteractor.loadRelease(any(), any()) } returns cached

        val viewModel = createViewModel(release = null)
        advanceUntilIdle()

        verify { releaseInteractor.getItem(releaseId, releaseCode) }
        assertEquals("//poster/cached", viewModel.state.value.poster)
        assertEquals("Тайтл / Title", viewModel.state.value.title)
    }

    @Test
    fun `load release toggles loading and stores release in history`() = runTest(dispatcher) {
        val loaded = sampleRelease()
        coEvery { releaseInteractor.loadRelease(releaseId, releaseCode) } coAnswers {
            delay(100)
            loaded
        }
        val viewModel = createViewModel(release = null)
        assertTrue(viewModel.state.value.loading)

        advanceUntilIdle()

        assertFalse(viewModel.state.value.loading)
        coVerify { releaseInteractor.loadRelease(releaseId, releaseCode) }
        coVerify { historyRepository.putRelease(loaded) }
        verify(exactly = 0) { errorHandler.handle(any()) }
    }

    @Test
    fun `load failure reports error and stops loading`() = runTest(dispatcher) {
        val error = IOException("offline")
        coEvery { releaseInteractor.loadRelease(any(), any()) } throws error
        every { releaseInteractor.observeFull(any(), any()) } returns kotlinx.coroutines.flow.emptyFlow()

        val viewModel = createViewModel(release = null)
        advanceUntilIdle()

        verify { errorHandler.handle(error) }
        assertFalse(viewModel.state.value.loading)
        assertNull(viewModel.state.value.poster)
    }

    @Test
    fun `auth state change after initial emission reloads release`() = runTest(dispatcher) {
        val loaded = sampleRelease()
        coEvery { releaseInteractor.loadRelease(any(), any()) } returns loaded
        val viewModel = createViewModel(release = loaded)
        advanceUntilIdle()
        coVerify(exactly = 1) { releaseInteractor.loadRelease(any(), any()) }

        authFlow.value = AuthState.AUTH
        advanceUntilIdle()

        coVerify(exactly = 2) { releaseInteractor.loadRelease(any(), any()) }
        coVerify { historyRepository.putRelease(loaded) }
        assertEquals("Тайтл / Title", viewModel.state.value.title)
    }

    @Test
    fun `share, copy and shortcut clicks emit actions when release loaded`() = runTest(dispatcher) {
        val release = sampleRelease(link = "https://anilibria/link")
        coEvery { releaseInteractor.loadRelease(any(), any()) } returns release
        val viewModel = createViewModel(release = release)
        advanceUntilIdle()

        val shares = mutableListOf<String>()
        val copies = mutableListOf<String>()
        val shortcuts = mutableListOf<Release>()
        backgroundScope.launch(dispatcher) { viewModel.shareAction.collect { shares += it } }
        backgroundScope.launch(dispatcher) { viewModel.copyAction.collect { copies += it } }
        backgroundScope.launch(dispatcher) { viewModel.shortcutAction.collect { shortcuts += it } }

        viewModel.onShareClick()
        viewModel.onCopyLinkClick()
        viewModel.onShortcutAddClick()

        assertEquals(listOf("https://anilibria/link"), shares)
        assertEquals(listOf("https://anilibria/link"), copies)
        assertEquals(listOf(release), shortcuts)
    }

    @Test
    fun `share and copy do nothing without link and back navigates`() = runTest(dispatcher) {
        val release = sampleRelease(link = null)
        coEvery { releaseInteractor.loadRelease(any(), any()) } returns release
        releaseFlow.value = release
        val viewModel = createViewModel(release = release)
        advanceUntilIdle()

        val shares = mutableListOf<String>()
        val copies = mutableListOf<String>()
        backgroundScope.launch(dispatcher) { viewModel.shareAction.collect { shares += it } }
        backgroundScope.launch(dispatcher) { viewModel.copyAction.collect { copies += it } }

        viewModel.onShareClick()
        viewModel.onCopyLinkClick()
        viewModel.onBackPressed()

        assertTrue(shares.isEmpty())
        assertTrue(copies.isEmpty())
        verify { navigator.back() }
    }

    @Test
    fun `comments notifier events are exposed as open comments action`() = runTest(dispatcher) {
        coEvery { releaseInteractor.loadRelease(any(), any()) } returns sampleRelease()
        val viewModel = createViewModel(release = sampleRelease())
        advanceUntilIdle()
        val events = mutableListOf<Unit>()
        backgroundScope.launch(dispatcher) { viewModel.openCommentsAction.collect { events += it } }

        viewModel.onCommentsSwipe()
        commentsNotifier.requireOpen()

        assertEquals(1, events.size)
    }
}
