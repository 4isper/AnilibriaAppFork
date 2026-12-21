package ru.radiationx.anilibria.ui.fragments.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.data.entity.common.DownloadQualityMode

@RunWith(AndroidJUnit4::class)
class SettingsDownloadQualityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun downloadQualitySettingSelectsFixedMode() {
        var selected: DownloadQualityMode? = null
        composeRule.setContent {
            AppComposeTheme {
                SettingsScreen(
                    state = SettingsScreenState(),
                    onBackClick = {},
                    onNotificationsChange = {},
                    onTestNotificationClick = {},
                    onThemeSelect = {},
                    onEpisodesReverseChange = {},
                    onQualitySelect = {},
                    onDownloadQualitySelect = { selected = it },
                    onDownloadParallelSelect = {},
                    onPlayerSkipsChange = {},
                    onPlayerSkipsTimerChange = {},
                    onPlayerInactiveTimerChange = {},
                    onPlayerAutoplayChange = {},
                    onTransportSelect = {},
                    onKodikTokenChange = {},
                    onCheckUpdateClick = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Качество загрузок"))
        composeRule.onNodeWithText("Спрашивать каждый раз").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Скачивать сразу в 720p").assertIsDisplayed()
        composeRule.onNodeWithText("720p").performClick()
        assertEquals(DownloadQualityMode.HD, selected)
    }

    @Test
    fun downloadParallelSettingSelectsLimit() {
        var selected: Int? = null
        composeRule.setContent {
            AppComposeTheme {
                SettingsScreen(
                    state = SettingsScreenState(),
                    onBackClick = {},
                    onNotificationsChange = {},
                    onTestNotificationClick = {},
                    onThemeSelect = {},
                    onEpisodesReverseChange = {},
                    onQualitySelect = {},
                    onDownloadQualitySelect = {},
                    onDownloadParallelSelect = { selected = it },
                    onPlayerSkipsChange = {},
                    onPlayerSkipsTimerChange = {},
                    onPlayerInactiveTimerChange = {},
                    onPlayerAutoplayChange = {},
                    onTransportSelect = {},
                    onKodikTokenChange = {},
                    onCheckUpdateClick = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Одновременно загрузок"))
        composeRule.onNodeWithText("1 (по очереди)").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Две серии одновременно").assertIsDisplayed().performClick()
        assertEquals(2, selected)
    }
}
