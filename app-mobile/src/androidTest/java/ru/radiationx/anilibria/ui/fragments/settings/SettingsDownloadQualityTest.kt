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
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsUsage
import ru.radiationx.anilibria.utils.Utils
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
                    onDownloadsClick = {},
                    onCacheClearClick = {},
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
                    onDownloadsClick = {},
                    onCacheClearClick = {},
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

    @Test
    fun cacheSettingShowsDialogAndClears() {
        var cleared = false
        composeRule.setContent {
            AppComposeTheme {
                SettingsScreen(
                    state = SettingsScreenState(
                        cacheSizeBytes = 5L * 1024 * 1024,
                        cacheStatsText = "Kodik (hits/misses, записей): каталог 2/1 (1)",
                        debug = true,
                    ),
                    onBackClick = {},
                    onNotificationsChange = {},
                    onTestNotificationClick = {},
                    onThemeSelect = {},
                    onEpisodesReverseChange = {},
                    onQualitySelect = {},
                    onDownloadQualitySelect = {},
                    onDownloadParallelSelect = {},
                    onPlayerSkipsChange = {},
                    onPlayerSkipsTimerChange = {},
                    onPlayerInactiveTimerChange = {},
                    onPlayerAutoplayChange = {},
                    onTransportSelect = {},
                    onKodikTokenChange = {},
                    onDownloadsClick = {},
                    onCacheClearClick = { cleared = true },
                    onCheckUpdateClick = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Кэш"))
        composeRule.onNodeWithText("Кэш").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Очистить кэш?").assertIsDisplayed()
        composeRule.onNodeWithText("Очистить").performClick()
        assertEquals(true, cleared)
    }

    @Test
    fun storageShowsDownloadsUsageAndOpensDownloads() {
        val totalBytes = 3L * 1024L * 1024L * 512L
        var downloadsClicked = false
        composeRule.setContent {
            AppComposeTheme {
                SettingsScreen(
                    state = SettingsScreenState(
                        downloadsUsage = DownloadsUsage(
                            releasesCount = 2,
                            episodesCount = 7,
                            totalBytes = totalBytes,
                        ),
                        cacheSizeBytes = 5L * 1024 * 1024,
                    ),
                    onBackClick = {},
                    onNotificationsChange = {},
                    onTestNotificationClick = {},
                    onThemeSelect = {},
                    onEpisodesReverseChange = {},
                    onQualitySelect = {},
                    onDownloadQualitySelect = {},
                    onDownloadParallelSelect = {},
                    onPlayerSkipsChange = {},
                    onPlayerSkipsTimerChange = {},
                    onPlayerInactiveTimerChange = {},
                    onPlayerAutoplayChange = {},
                    onTransportSelect = {},
                    onKodikTokenChange = {},
                    onDownloadsClick = { downloadsClicked = true },
                    onCacheClearClick = {},
                    onCheckUpdateClick = {},
                )
            }
        }

        val summary = "7 серий · ${Utils.readableFileSize(totalBytes)}"
        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText(summary))
        composeRule.onNodeWithText(summary).assertIsDisplayed()
        composeRule.onNodeWithText("Скачанные тайтлы").assertIsDisplayed().performClick()
        assertEquals(true, downloadsClicked)
    }
}
