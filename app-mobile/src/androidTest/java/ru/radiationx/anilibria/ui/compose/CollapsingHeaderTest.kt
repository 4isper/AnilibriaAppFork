package ru.radiationx.anilibria.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CollapsingHeaderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun collapsesOnScrollDownAndExpandsOnScrollUp() {
        var headerState: CollapsingHeaderState? = null
        composeRule.setContent {
            AppComposeTheme {
                val state = rememberCollapsingHeaderState()
                val colors = LocalAppComposeColors.current
                SideEffect { headerState = state }
                CollapsingHeaderScaffold(
                    state = state,
                    header = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(colors.surface)
                                .testTag("header")
                        )
                    },
                ) { padding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("list"),
                        contentPadding = padding,
                    ) {
                        items((0 until 100).toList()) { index ->
                            Text(
                                text = "item-$index",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse(headerState!!.isCollapsed) }

        composeRule.onNodeWithTag("list").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue(headerState!!.isCollapsed) }

        composeRule.onNodeWithTag("list").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse(headerState!!.isCollapsed) }
    }
}
