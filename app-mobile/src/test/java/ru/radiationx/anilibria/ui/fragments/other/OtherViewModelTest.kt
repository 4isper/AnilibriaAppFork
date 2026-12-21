package ru.radiationx.anilibria.ui.fragments.other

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AuthMainRoute
import ru.radiationx.anilibria.navigation.DonationDetailRoute
import ru.radiationx.anilibria.navigation.DownloadsRoute
import ru.radiationx.anilibria.navigation.HistoryRoute
import ru.radiationx.anilibria.navigation.SettingsRoute
import ru.radiationx.anilibria.navigation.StaticPageRoute
import ru.radiationx.anilibria.navigation.TeamsRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.utils.messages.SystemMessenger
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.domain.other.LinkMenuItem
import ru.radiationx.data.entity.domain.other.ProfileItem
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.MenuRepository
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class OtherViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val systemMessenger = mockk<SystemMessenger>(relaxed = true)
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val menuRepository = mockk<MenuRepository>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)

    private val authFlow = MutableStateFlow(AuthState.NO_AUTH)
    private val userFlow = MutableStateFlow<ProfileItem?>(null)
    private val menuFlow = MutableStateFlow<List<LinkMenuItem>>(emptyList())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { authRepository.observeAuthState() } returns authFlow
        every { authRepository.observeUser() } returns userFlow
        every { menuRepository.observeMenu() } returns menuFlow
        coEvery { menuRepository.getMenu() } returns emptyList()
        coEvery { authRepository.getAuthState() } returns AuthState.NO_AUTH
        coEvery { authRepository.loadUser() } returns ProfileItem(1, "Nick", "//avatar")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = OtherViewModel(
        navigator = navigator,
        systemMessenger = systemMessenger,
        authRepository = authRepository,
        errorHandler = errorHandler,
        menuRepository = menuRepository,
        systemUtils = systemUtils,
    )

    @Test
    fun `init loads menu and maps unauthenticated profile and main menu`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        coVerify { menuRepository.getMenu() }
        val state = viewModel.state.value
        assertFalse(state.profile.hasAuth)
        assertEquals("Гость", state.profile.title)
        assertEquals("Авторизоваться", state.profile.subtitle)
        assertEquals("file:///android_asset/res/alib_new_or_b.png", state.profile.avatar)
        assertTrue(state.profileMenuGroups.isEmpty())

        assertEquals(2, state.menuGroups.size)
        assertEquals(
            listOf(
                OtherViewModel.MENU_DOWNLOADS,
                OtherViewModel.MENU_HISTORY,
                OtherViewModel.MENU_TEAM,
                OtherViewModel.MENU_DONATE,
            ),
            state.menuGroups[0].map { it.id }
        )
        assertEquals(listOf("Загрузки", "История", "Команда проекта", "Поддержать"), state.menuGroups[0].map { it.title })
        assertEquals(listOf(OtherViewModel.MENU_SETTINGS), state.menuGroups[1].map { it.id })
        assertEquals(listOf("Настройки"), state.menuGroups[1].map { it.title })
    }

    @Test
    fun `authenticated profile shows otp menu and user data`() = runTest(dispatcher) {
        authFlow.value = AuthState.AUTH
        userFlow.value = ProfileItem(7, "User", "//avatar/user")
        val viewModel = createViewModel()
        advanceUntilIdle()

        val profile = viewModel.state.value.profile
        assertTrue(profile.hasAuth)
        assertEquals("User", profile.title)
        assertNull(profile.subtitle)
        assertEquals("//avatar/user", profile.avatar)
        assertEquals(listOf(OtherViewModel.MENU_OTP_CODE), viewModel.state.value.profileMenuGroups.map { it.id })
        assertEquals(listOf("Привязать устройство"), viewModel.state.value.profileMenuGroups.map { it.title })
    }

    @Test
    fun `empty avatar falls back to bundled image and profile updates react to flows`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.profile.hasAuth)

        userFlow.value = ProfileItem(3, "Nick", "")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.profile.hasAuth)
        assertEquals("Nick", viewModel.state.value.profile.title)
        assertEquals("file:///android_asset/res/alib_new_or_b.png", viewModel.state.value.profile.avatar)
    }

    @Test
    fun `link menu items map icons and clicks open links or static pages`() = runTest(dispatcher) {
        val vk = LinkMenuItem("VK", absoluteLink = "https://vk.com/anilibria", icon = "vk")
        val about = LinkMenuItem("О проекте", sitePagePath = "about", icon = "unknown")
        val empty = LinkMenuItem("Пустая ссылка", icon = null)
        menuFlow.value = listOf(vk, about, empty)
        val viewModel = createViewModel()
        advanceUntilIdle()

        val linkStates = viewModel.state.value.menuGroups.last()
        assertEquals(3, linkStates.size)
        assertEquals("VK", linkStates[0].title)
        assertEquals(R.drawable.ic_logo_vk, linkStates[0].iconRes)
        assertEquals(R.drawable.ic_link, linkStates[1].iconRes)
        assertEquals(R.drawable.ic_link, linkStates[2].iconRes)

        viewModel.onMenuClick(linkStates[0])
        verify { systemUtils.externalLink("https://vk.com/anilibria") }
        verify(exactly = 0) { navigator.navigate(any()) }

        viewModel.onMenuClick(linkStates[1])
        verify { navigator.navigate(StaticPageRoute("about")) }
        verify(exactly = 1) { systemUtils.externalLink(any()) }

        viewModel.onMenuClick(linkStates[2])
        verify(exactly = 1) { systemUtils.externalLink(any()) }
        verify(exactly = 1) { navigator.navigate(any()) }
    }

    @Test
    fun `menu click navigates main sections and emits otp event`() = runTest(dispatcher) {
        authFlow.value = AuthState.AUTH
        val viewModel = createViewModel()
        advanceUntilIdle()
        val otpEvents = mutableListOf<Unit>()
        backgroundScope.launch(dispatcher) { viewModel.otpEvent.collect { otpEvents += it } }

        val main = viewModel.state.value.menuGroups[0].associateBy { it.id }
        viewModel.onMenuClick(main.getValue(OtherViewModel.MENU_DOWNLOADS))
        verify { navigator.navigate(DownloadsRoute) }

        viewModel.onMenuClick(main.getValue(OtherViewModel.MENU_HISTORY))
        verify { navigator.navigate(HistoryRoute()) }

        viewModel.onMenuClick(main.getValue(OtherViewModel.MENU_TEAM))
        verify { navigator.navigate(TeamsRoute()) }

        viewModel.onMenuClick(main.getValue(OtherViewModel.MENU_DONATE))
        verify { navigator.navigate(DonationDetailRoute) }

        val settings = viewModel.state.value.menuGroups[1].single()
        viewModel.onMenuClick(settings)
        verify { navigator.navigate(SettingsRoute) }

        viewModel.onMenuClick(viewModel.state.value.profileMenuGroups.single())
        assertEquals(1, otpEvents.size)
    }

    @Test
    fun `unknown menu id does nothing`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onMenuClick(OtherMenuItemState(999, "Неизвестный", 0))

        verify(exactly = 0) { navigator.navigate(any()) }
        verify(exactly = 0) { systemUtils.externalLink(any()) }
    }

    @Test
    fun `profile click navigates only when not authenticated`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onProfileClick()
        advanceUntilIdle()
        verify(exactly = 1) { navigator.navigate(AuthMainRoute) }

        coEvery { authRepository.getAuthState() } returns AuthState.AUTH
        viewModel.onProfileClick()
        advanceUntilIdle()
        verify(exactly = 1) { navigator.navigate(AuthMainRoute) }
    }

    @Test
    fun `refresh loads user and failures are swallowed`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()
        coVerify { authRepository.loadUser() }

        val error = IOException("offline")
        coEvery { authRepository.loadUser() } throws error
        viewModel.refresh()
        advanceUntilIdle()
        verify(exactly = 0) { errorHandler.handle(any()) }
    }

    @Test
    fun `menu load failure does not break screen`() = runTest(dispatcher) {
        coEvery { menuRepository.getMenu() } throws IOException("offline")
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value.menuGroups.size)
        verify(exactly = 0) { errorHandler.handle(any()) }
    }
}
