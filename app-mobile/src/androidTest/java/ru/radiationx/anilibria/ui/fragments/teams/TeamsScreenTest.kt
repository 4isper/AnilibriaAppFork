package ru.radiationx.anilibria.ui.fragments.teams

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.data.entity.domain.team.TeamRole

@RunWith(AndroidJUnit4::class)
class TeamsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val loadedState = TeamsScreenState(
        data = TeamsState(
            headerRoles = listOf(TeamRole("Актёры", null)),
            teams = listOf(
                TeamState(
                    section = TeamSectionState("I Лига", "Совет"),
                    users = listOf(TeamUserState("Silv", null, listOf("Актёр"), emptyList())),
                )
            ),
        )
    )

    @Test
    fun showsHeaderAndUsers() {
        composeRule.setContent {
            AppComposeTheme {
                TeamsScreen(
                    state = loadedState,
                    query = "",
                    onQueryChange = {},
                    onBackClick = {},
                    onApplyClick = {},
                    listState = LazyListState(),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Команда проекта").assertIsDisplayed()
        composeRule.onNodeWithText("Актёры").assertIsDisplayed()
        composeRule.onNodeWithText("Подать заявку").assertIsDisplayed()
        composeRule.onNodeWithText("I Лига").assertIsDisplayed()
        composeRule.onNodeWithText("Совет").assertIsDisplayed()
        composeRule.onNodeWithText("Silv – Актёр").assertIsDisplayed()
    }

    @Test
    fun hidesHeaderWhenQueryActive() {
        composeRule.setContent {
            AppComposeTheme {
                TeamsScreen(
                    state = TeamsScreenState(data = loadedState.data!!.copy(hasQuery = true)),
                    query = "Silv",
                    onQueryChange = {},
                    onBackClick = {},
                    onApplyClick = {},
                    listState = LazyListState(),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithText("Silv – Актёр").assertIsDisplayed()
        composeRule.onNodeWithText("Подать заявку").assertDoesNotExist()
        composeRule.onNodeWithText("Актёры").assertDoesNotExist()
    }

    @Test
    fun callbacksAreWired() {
        var query by mutableStateOf("")
        var applyClicks = 0
        var backClicks = 0

        composeRule.setContent {
            AppComposeTheme {
                TeamsScreen(
                    state = loadedState,
                    query = query,
                    onQueryChange = { query = it },
                    onBackClick = { backClicks++ },
                    onApplyClick = { applyClicks++ },
                    listState = LazyListState(),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Назад").performClick()
        composeRule.runOnIdle { assertEquals(1, backClicks) }

        composeRule.onNodeWithText("Подать заявку").performClick()
        composeRule.runOnIdle { assertEquals(1, applyClicks) }

        composeRule.onNode(hasSetTextAction()).performTextInput("Silv")
        composeRule.runOnIdle { assertEquals("Silv", query) }

        composeRule.onNodeWithContentDescription("Очистить").performClick()
        composeRule.runOnIdle { assertEquals("", query) }
    }
}
