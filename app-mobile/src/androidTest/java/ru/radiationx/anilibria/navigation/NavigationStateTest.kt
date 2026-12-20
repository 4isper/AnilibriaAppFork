package ru.radiationx.anilibria.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavBackStack
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.ui.common.LinkRouter

@RunWith(AndroidJUnit4::class)
class NavigationStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createState(): NavigationState {
        val backStacks = MainTabRoutes.associateWith { tab -> NavBackStack<AppRoute>(tab) }
        return NavigationState(
            startRoute = FeedTabRoute,
            topLevelRouteState = mutableStateOf<TabRoute>(FeedTabRoute),
            backStacks = backStacks,
            tabHistory = mutableStateListOf(FeedTabRoute),
        )
    }

    @Test
    fun backPopsCurrentTabThenSwitchesTabHistory() {
        val state = createState()
        val navigator = MainNavigator(state)

        assertEquals(FeedTabRoute, state.selectedTab)
        assertEquals(FeedTabRoute, state.currentRoute)
        assertFalse(navigator.back())

        navigator.navigate(ReleaseRoute(id = 1))
        assertEquals(ReleaseRoute(id = 1), state.currentRoute)
        assertTrue(navigator.back())
        assertEquals(FeedTabRoute, state.currentRoute)
        assertFalse(navigator.back())

        navigator.selectTab(CatalogTabRoute)
        navigator.navigate(CatalogRoute(genre = "action"))
        navigator.selectTab(YoutubeTabRoute)
        assertEquals(YoutubeTabRoute, state.currentRoute)

        // На корне вкладки back возвращает на предыдущую вкладку, сохраняя её стек.
        assertTrue(navigator.back())
        assertEquals(CatalogTabRoute, state.selectedTab)
        assertEquals(CatalogRoute(genre = "action"), state.currentRoute)

        // Внутри вкладки back сначала снимает вложенный экран.
        assertTrue(navigator.back())
        assertEquals(CatalogTabRoute, state.currentRoute)
        assertTrue(navigator.back())
        assertEquals(FeedTabRoute, state.selectedTab)
        assertFalse(navigator.back())
    }

    @Test
    fun navigateToTabRouteSelectsTabInsteadOfPushing() {
        val state = createState()
        val navigator = MainNavigator(state)

        navigator.navigate(OtherTabRoute)

        assertEquals(OtherTabRoute, state.selectedTab)
        assertEquals(listOf<AppRoute>(OtherTabRoute), state.currentStack.toList())
        assertEquals(listOf<TabRoute>(FeedTabRoute, OtherTabRoute), state.tabHistory.toList())
    }

    @Test
    fun finishChainRemovesOnlyTrailingAuthScreens() {
        val state = createState()
        val navigator = MainNavigator(state)

        navigator.navigate(AuthMainRoute)
        navigator.navigate(Auth2FaCodeRoute(login = "login", password = "password"))
        navigator.finishChain()
        assertEquals(listOf<AppRoute>(FeedTabRoute), state.currentStack.toList())

        navigator.navigate(ReleaseRoute(id = 5))
        navigator.navigate(AuthMainRoute)
        navigator.navigate(AuthSocialRoute(key = "vk"))
        navigator.finishChain()
        assertEquals(
            listOf<AppRoute>(FeedTabRoute, ReleaseRoute(id = 5)),
            state.currentStack.toList(),
        )
    }

    @Test
    fun resetCurrentTabReturnsToRootOnly() {
        val state = createState()
        val navigator = MainNavigator(state)

        navigator.navigate(ReleaseRoute(id = 1))
        navigator.navigate(SettingsRoute)
        navigator.resetCurrentTab()

        assertEquals(listOf<AppRoute>(FeedTabRoute), state.currentStack.toList())
    }

    @Test
    fun authSignOutRemovesFavoritesTabAndFallsBackToHistory() {
        val state = createState()
        val navigator = MainNavigator(state)

        navigator.selectTab(FavoritesTabRoute)
        navigator.navigate(ReleaseRoute(id = 7))
        assertEquals(FavoritesTabRoute, state.selectedTab)

        navigator.onAuthStateChanged(isAuthorized = false)

        assertEquals(FeedTabRoute, state.selectedTab)
        assertEquals(listOf<TabRoute>(FeedTabRoute), state.tabHistory.toList())

        // Повторная авторизация ничего не меняет в истории вкладок.
        navigator.selectTab(CatalogTabRoute)
        val history = state.tabHistory.toList()
        navigator.onAuthStateChanged(isAuthorized = true)
        assertEquals(history, state.tabHistory.toList())
        assertEquals(CatalogTabRoute, state.selectedTab)
    }

    @Test
    fun linkRouterNavigatesToReleaseAndHistoryImport() {
        val state = createState()
        val navigator = MainNavigator(state)
        val router = LinkRouter()

        assertTrue(router.handle("https://anilibria.top/anime/releases/release/2281", navigator))
        assertEquals(ReleaseRoute(code = "2281"), state.currentRoute)

        val importUri = "content://downloads/backup/history.json"
        assertTrue(router.handle(importUri, navigator))
        assertEquals(HistoryRoute(importUri = importUri), state.currentRoute)

        assertFalse(router.handle("https://anilibria.top/communication/forum/topic", navigator))
        assertEquals(HistoryRoute(importUri = importUri), state.currentRoute)
    }

    @Test
    fun navigationStateAndStacksRestoreAfterRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        var currentState: NavigationState? = null
        var currentNavigator: MainNavigator? = null

        restorationTester.setContent {
            val state = rememberNavigationState()
            val navigator = remember(state) { MainNavigator(state) }
            SideEffect {
                currentState = state
                currentNavigator = navigator
            }
            Box(modifier = Modifier.testTag("root"))
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            currentNavigator!!.navigate(ReleaseRoute(id = 42))
            currentNavigator!!.selectTab(CatalogTabRoute)
            currentNavigator!!.navigate(CatalogRoute(genre = "action"))
            currentNavigator!!.selectTab(YoutubeTabRoute)
        }
        composeRule.waitForIdle()
        val stateBeforeRestore = currentState!!

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        val restored = currentState!!

        assertNotSame(stateBeforeRestore, restored)
        assertEquals(YoutubeTabRoute, restored.selectedTab)
        assertEquals(
            listOf<TabRoute>(FeedTabRoute, CatalogTabRoute, YoutubeTabRoute),
            restored.tabHistory.toList(),
        )
        assertEquals(
            listOf<AppRoute>(FeedTabRoute, ReleaseRoute(id = 42)),
            restored.backStacks.getValue(FeedTabRoute).toList(),
        )
        assertEquals(
            listOf<AppRoute>(CatalogTabRoute, CatalogRoute(genre = "action")),
            restored.backStacks.getValue(CatalogTabRoute).toList(),
        )
        assertEquals(
            listOf<AppRoute>(YoutubeTabRoute),
            restored.backStacks.getValue(YoutubeTabRoute).toList(),
        )
        assertEquals(
            listOf<AppRoute>(FavoritesTabRoute),
            restored.backStacks.getValue(FavoritesTabRoute).toList(),
        )
        assertEquals(
            listOf<AppRoute>(OtherTabRoute),
            restored.backStacks.getValue(OtherTabRoute).toList(),
        )
    }
}
