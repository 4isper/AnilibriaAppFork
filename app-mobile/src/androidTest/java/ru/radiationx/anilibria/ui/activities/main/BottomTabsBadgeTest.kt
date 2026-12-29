package ru.radiationx.anilibria.ui.activities.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.navigation.AllMainTabs
import ru.radiationx.anilibria.navigation.OtherTabRoute
import ru.radiationx.anilibria.ui.compose.AppComposeTheme

@RunWith(AndroidJUnit4::class)
class BottomTabsBadgeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun activeDownloadsBadgeIsShownOnOtherTab() {
        composeRule.setContent {
            AppComposeTheme {
                BottomTabsBar(
                    tabs = AllMainTabs,
                    selectedRoute = OtherTabRoute,
                    onTabClick = {},
                    onTabLongClick = {},
                    tabBadges = mapOf(OtherTabRoute to 2),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Активные загрузки: 2").assertIsDisplayed()
        composeRule.onNodeWithText("2").assertIsDisplayed()
    }

    @Test
    fun noBadgeWhenNoActiveDownloads() {
        composeRule.setContent {
            AppComposeTheme {
                BottomTabsBar(
                    tabs = AllMainTabs,
                    selectedRoute = OtherTabRoute,
                    onTabClick = {},
                    onTabLongClick = {},
                    tabBadges = emptyMap(),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Активные загрузки: 2").assertDoesNotExist()
    }
}
