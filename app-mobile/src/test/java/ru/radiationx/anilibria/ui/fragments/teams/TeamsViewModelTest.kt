package ru.radiationx.anilibria.ui.fragments.teams

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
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
import ru.radiationx.data.entity.domain.team.Team
import ru.radiationx.data.entity.domain.team.TeamRole
import ru.radiationx.data.entity.domain.team.TeamUser
import ru.radiationx.data.entity.domain.team.Teams
import ru.radiationx.data.repository.TeamsRepository
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TeamsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val repository = mockk<TeamsRepository>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)

    private val teamsFlow = MutableSharedFlow<Teams>(replay = 1)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { repository.observeTeams() } returns teamsFlow
        coEvery { repository.requestUpdate() } returns mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = TeamsViewModel(
        navigator = navigator,
        repository = repository,
        systemUtils = systemUtils,
    )

    private fun sampleTeams() = Teams(
        headerRoles = listOf(TeamRole("Главный", 0xFF0000)),
        teams = listOf(
            Team(
                title = "Разработка",
                description = "Описание команды",
                users = listOf(
                    TeamUser(
                        nickname = "Alice",
                        roles = listOf(TeamRole("Админ", 0xFF0000), TeamRole("Модератор", 0x123456)),
                        isIntern = false,
                        isVacation = false,
                    ),
                    TeamUser(
                        nickname = "Bob",
                        roles = listOf(TeamRole("Редактор", null), TeamRole("Художник", 0xABCDEF)),
                        isIntern = true,
                        isVacation = true,
                    ),
                ),
            ),
            Team(
                title = "Перевод",
                description = null,
                users = listOf(
                    TeamUser(
                        nickname = "Charlie",
                        roles = listOf(TeamRole("Переводчик", null)),
                        isIntern = false,
                        isVacation = false,
                    )
                ),
            ),
        ),
    )

    @Test
    fun `init shows loading, requests update and maps teams, roles and tags`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        assertTrue(viewModel.state.value.loading)
        assertNull(viewModel.state.value.data)
        coVerify { repository.requestUpdate() }

        teamsFlow.emit(sampleTeams())
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.loading)
        val data = requireNotNull(state.data)
        assertFalse(data.hasQuery)
        assertEquals(listOf(TeamRole("Главный", 0xFF0000)), data.headerRoles)
        assertEquals(2, data.teams.size)

        val dev = data.teams[0]
        assertEquals("Разработка", dev.section.title)
        assertEquals("Описание команды", dev.section.description)
        assertEquals(listOf("Alice", "Bob"), dev.users.map { it.nickname })

        val alice = dev.users[0]
        assertEquals(0xFF0000, alice.color)
        assertEquals(listOf("Админ", "Модератор"), alice.roles)
        assertTrue(alice.tags.isEmpty())

        val bob = dev.users[1]
        assertEquals(0xABCDEF, bob.color)
        assertEquals(listOf("Редактор", "Художник"), bob.roles)
        assertEquals(listOf("Стажер", "В отпуске"), bob.tags)

        val translate = data.teams[1]
        assertEquals("Перевод", translate.section.title)
        assertNull(translate.section.description)
        assertEquals(listOf("Charlie"), translate.users.map { it.nickname })
    }

    @Test
    fun `query filters teams by nickname, role and tag case insensitive`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        teamsFlow.emit(sampleTeams())
        advanceUntilIdle()
        val allTeams = requireNotNull(viewModel.state.value.data).teams

        viewModel.setQueryText("ALICE")
        advanceUntilIdle()
        var data = requireNotNull(viewModel.state.value.data)
        assertTrue(data.hasQuery)
        assertEquals(1, data.teams.size)
        assertEquals(listOf("Alice"), data.teams.single().users.map { it.nickname })

        viewModel.setQueryText("стаж")
        advanceUntilIdle()
        data = requireNotNull(viewModel.state.value.data)
        assertEquals(listOf("Bob"), data.teams.single().users.map { it.nickname })

        viewModel.setQueryText("худож")
        advanceUntilIdle()
        data = requireNotNull(viewModel.state.value.data)
        assertEquals(listOf("Bob"), data.teams.single().users.map { it.nickname })

        viewModel.setQueryText("перевод")
        advanceUntilIdle()
        data = requireNotNull(viewModel.state.value.data)
        assertEquals(1, data.teams.size)
        assertEquals("Перевод", data.teams.single().section.title)
        assertEquals(listOf("Charlie"), data.teams.single().users.map { it.nickname })

        viewModel.setQueryText("нет совпадений")
        advanceUntilIdle()
        data = requireNotNull(viewModel.state.value.data)
        assertTrue(data.hasQuery)
        assertTrue(data.teams.isEmpty())

        viewModel.setQueryText("")
        advanceUntilIdle()
        data = requireNotNull(viewModel.state.value.data)
        assertFalse(data.hasQuery)
        assertEquals(allTeams, data.teams)
    }

    @Test
    fun `update request failure is swallowed and cached teams still shown`() = runTest(dispatcher) {
        coEvery { repository.requestUpdate() } throws IOException("offline")
        val viewModel = createViewModel()
        teamsFlow.emit(sampleTeams())
        advanceUntilIdle()

        coVerify { repository.requestUpdate() }
        val state = viewModel.state.value
        assertFalse(state.loading)
        assertEquals(2, state.data?.teams?.size)
    }

    @Test
    fun `header action opens telegram bot and back navigates`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        teamsFlow.emit(sampleTeams())
        advanceUntilIdle()

        viewModel.onHeaderActionClick()
        verify { systemUtils.externalLink("https://t.me/joinlibria_bot") }

        viewModel.onBackPressed()
        verify { navigator.back() }
    }
}
