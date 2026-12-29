package ru.radiationx.anilibria.ui.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseDetailModifiersState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseFavoriteState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseInfoState
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
class ReleaseHeadTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsInfoAndHandlesCallbacks() {
        var favClicks = 0
        var expandClicks = 0
        var scheduleDay = -1
        val longDescription = List(40) {
            "Очень длинное описание релиза для проверки сворачивания текста"
        }.joinToString(" ")
        val info = ReleaseInfoState(
            titleRus = "Небеса у берегов Красной реки",
            titleEng = "Sora wa Akai Kawa no Hotori",
            updatedAt = null,
            description = longDescription,
            info = "Сезон: 2026 лето",
            days = listOf(Calendar.MONDAY),
            isOngoing = true,
            announce = null,
            favorite = ReleaseFavoriteState(rating = "9.5", isAdded = false),
        )
        composeRule.setContent {
            AppComposeTheme {
                ReleaseHead(
                    info = info,
                    modifiers = ReleaseDetailModifiersState(detailLoading = false),
                    onClickLink = {},
                    onClickGenre = { _, _ -> },
                    onClickFav = { favClicks++ },
                    onScheduleClick = { scheduleDay = it },
                    onExpandClick = { expandClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Небеса у берегов Красной реки").assertIsDisplayed()
        composeRule.onNodeWithText("Sora wa Akai Kawa no Hotori").assertIsDisplayed()
        composeRule.onNodeWithText("Сезон: 2026 лето").assertIsDisplayed()
        composeRule.onNodeWithText("9.5").performClick()
        composeRule.runOnIdle { assertEquals(1, favClicks) }
        composeRule.onNodeWithText("пн", ignoreCase = true).performClick()
        composeRule.runOnIdle { assertEquals(Calendar.MONDAY, scheduleDay) }
        composeRule.onNodeWithText("РАСКРЫТЬ").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(1, expandClicks) }
    }
}
