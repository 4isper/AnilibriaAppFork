package ru.radiationx.anilibria.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

class EntryCounterViewModel : ViewModel() {
    var counter by mutableStateOf(0)
        private set

    fun increment() {
        counter++
    }
}

private val entryCounterVmFactory = viewModelFactory {
    initializer { EntryCounterViewModel() }
}

@RunWith(AndroidJUnit4::class)
class NavigationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class Holder {
        var state: NavigationState? = null
        var navigator: MainNavigator? = null
    }

    @Composable
    private fun NavHarness(holder: Holder) {
        val state = rememberNavigationState()
        val navigator = remember(state) { MainNavigator(state) }
        SideEffect {
            holder.state = state
            holder.navigator = navigator
        }
        val entryProvider = entryProvider<NavKey> {
            entry<FeedTabRoute> { TabScreen("tab-feed") }
            entry<FavoritesTabRoute> { TabScreen("tab-favorites") }
            entry<CatalogTabRoute> { TabScreen("tab-catalog") }
            entry<KodikTabRoute> { TabScreen("tab-kodik") }
            entry<YoutubeTabRoute> { TabScreen("tab-youtube") }
            entry<OtherTabRoute> { TabScreen("tab-other") }
            entry<ReleaseRoute> { key -> ReleaseScreen(key) }
        }
        NavDisplay(
            entries = state.toDecoratedEntries(entryProvider),
            onBack = { navigator.back() },
            modifier = Modifier.fillMaxSize(),
        )
    }

    @Composable
    private fun TabScreen(label: String) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(text = label, modifier = Modifier.testTag("tab"))
        }
    }

    @Composable
    private fun ReleaseScreen(route: ReleaseRoute) {
        val viewModel: EntryCounterViewModel = viewModel(factory = entryCounterVmFactory)
        var savedCount by rememberSaveable { mutableStateOf(0) }
        Column(modifier = Modifier.fillMaxSize()) {
            Text(text = "release-${route.id}", modifier = Modifier.testTag("release-id"))
            Text(text = "vm=${viewModel.counter}", modifier = Modifier.testTag("release-vm"))
            Text(text = "saved=$savedCount", modifier = Modifier.testTag("release-saved"))
            Button(
                onClick = {
                    viewModel.increment()
                    savedCount++
                },
                modifier = Modifier.testTag("release-inc"),
            ) {
                Text("inc")
            }
        }
    }

    @Test
    fun tabsKeepIndependentStateAndViewModelsForSameRoute() {
        val holder = Holder()
        composeRule.setContent { NavHarness(holder) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab").assertTextEquals("tab-feed")

        composeRule.runOnIdle { holder.navigator!!.navigate(ReleaseRoute(id = 1)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-vm").assertTextEquals("vm=0")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=0")
        composeRule.onNodeWithTag("release-inc").performClick()
        composeRule.onNodeWithTag("release-inc").performClick()
        composeRule.onNodeWithTag("release-vm").assertTextEquals("vm=2")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=2")

        composeRule.runOnIdle { holder.navigator!!.selectTab(CatalogTabRoute) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab").assertTextEquals("tab-catalog")

        composeRule.runOnIdle { holder.navigator!!.navigate(ReleaseRoute(id = 1)) }
        composeRule.waitForIdle()
        // Тот же маршрут в другой вкладке не должен делить ViewModel и saved state с первой.
        composeRule.onNodeWithTag("release-vm").assertTextEquals("vm=0")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=0")
        composeRule.onNodeWithTag("release-inc").performClick()
        composeRule.onNodeWithTag("release-vm").assertTextEquals("vm=1")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=1")

        // Переключение вкладок сохраняет стек и состояние каждой вкладки.
        composeRule.runOnIdle { holder.navigator!!.selectTab(FeedTabRoute) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-id").assertTextEquals("release-1")
        composeRule.onNodeWithTag("release-vm").assertTextEquals("vm=2")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=2")

        composeRule.runOnIdle { holder.navigator!!.selectTab(CatalogTabRoute) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-id").assertTextEquals("release-1")
        composeRule.onNodeWithTag("release-vm").assertTextEquals("vm=1")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=1")
    }

    @Test
    fun restoresSelectedTabStacksAndSavedStateAfterRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        val holder = Holder()
        restorationTester.setContent { NavHarness(holder) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { holder.navigator!!.navigate(ReleaseRoute(id = 1)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-inc").performClick()
        composeRule.onNodeWithTag("release-inc").performClick()
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=2")

        composeRule.runOnIdle { holder.navigator!!.selectTab(CatalogTabRoute) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { holder.navigator!!.navigate(ReleaseRoute(id = 1)) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-inc").performClick()
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=1")

        composeRule.runOnIdle { holder.navigator!!.selectTab(YoutubeTabRoute) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab").assertTextEquals("tab-youtube")

        val stateBeforeRestore = holder.state
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        val restored = holder.state!!

        assertNotSame(stateBeforeRestore, restored)
        assertEquals(YoutubeTabRoute, restored.selectedTab)
        assertEquals(
            listOf<TabRoute>(FeedTabRoute, CatalogTabRoute, YoutubeTabRoute),
            restored.tabHistory.toList(),
        )
        assertEquals(
            listOf<AppRoute>(FeedTabRoute, ReleaseRoute(id = 1)),
            restored.backStacks.getValue(FeedTabRoute).toList(),
        )
        assertEquals(
            listOf<AppRoute>(CatalogTabRoute, ReleaseRoute(id = 1)),
            restored.backStacks.getValue(CatalogTabRoute).toList(),
        )

        // Состояние rememberSaveable восстановлено раздельно для одинаковых маршрутов в разных вкладках.
        composeRule.runOnIdle { holder.navigator!!.selectTab(FeedTabRoute) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-id").assertTextEquals("release-1")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=2")

        composeRule.runOnIdle { holder.navigator!!.selectTab(CatalogTabRoute) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("release-id").assertTextEquals("release-1")
        composeRule.onNodeWithTag("release-saved").assertTextEquals("saved=1")
    }
}
