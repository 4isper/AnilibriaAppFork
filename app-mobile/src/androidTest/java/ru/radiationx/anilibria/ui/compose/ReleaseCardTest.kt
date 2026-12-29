package ru.radiationx.anilibria.ui.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.data.entity.domain.types.ReleaseId

@RunWith(AndroidJUnit4::class)
class ReleaseCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val release = ReleaseItemState(
        id = ReleaseId(1),
        title = "Тестовый релиз",
        description = "Описание релиза",
        posterUrl = "",
        isNew = true,
    )

    @Test
    fun showsContentAndBadge() {
        composeRule.setContent {
            AppComposeTheme {
                ReleaseCard(
                    release = release,
                    onClick = {},
                    onLongClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Тестовый релиз").assertIsDisplayed()
        composeRule.onNodeWithText("Описание релиза").assertIsDisplayed()
        composeRule.onNodeWithText("Обновлено").assertIsDisplayed()
    }

    @Test
    fun clicksAndBadgeVisibility() {
        var clicks = 0
        var longClicks = 0
        composeRule.setContent {
            AppComposeTheme {
                ReleaseCard(
                    release = release.copy(isNew = false),
                    onClick = { clicks++ },
                    onLongClick = { longClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Обновлено").assertDoesNotExist()
        composeRule.onNodeWithText("Тестовый релиз").performClick()
        composeRule.runOnIdle { assertEquals(1, clicks) }
        composeRule.onNodeWithText("Тестовый релиз").performTouchInput { longClick() }
        composeRule.runOnIdle { assertEquals(1, longClicks) }
    }
}
