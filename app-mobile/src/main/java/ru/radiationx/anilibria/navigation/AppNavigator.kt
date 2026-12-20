package ru.radiationx.anilibria.navigation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Интерфейс навигации для ViewModel'ей: заменяет Cicerone Router.
 */
interface AppNavigator {
    val currentRoute: AppRoute?

    fun navigate(route: AppRoute)

    /** Шаг назад; false — если назад обрабатывать нечем (корень последней вкладки). */
    fun back(): Boolean

    /** Закрыть всю цепочку экранов авторизации (успешный вход/скип). */
    fun finishChain()
}

class MainNavigator(
    val state: NavigationState,
) : AppNavigator {

    private val _reselectEvents = MutableSharedFlow<TabRoute>(extraBufferCapacity = 1)
    val reselectEvents: Flow<TabRoute> = _reselectEvents.asSharedFlow()

    override val currentRoute: AppRoute?
        get() = state.currentRoute as? AppRoute

    override fun navigate(route: AppRoute) {
        if (route is TabRoute) {
            selectTab(route)
        } else {
            state.currentStack.add(route)
        }
    }

    fun selectTab(tab: TabRoute) {
        if (state.selectedTab != tab) {
            state.tabHistory.remove(tab)
            state.tabHistory.add(tab)
            state.selectedTab = tab
        }
    }

    fun onTabReselect(tab: TabRoute) {
        _reselectEvents.tryEmit(tab)
    }

    override fun back(): Boolean {
        val stack = state.currentStack
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            return true
        }
        val history = state.tabHistory
        if (history.size > 1) {
            history.removeAt(history.lastIndex)
            state.selectedTab = history.last()
            return true
        }
        return false
    }

    override fun finishChain() {
        val stack = state.currentStack
        while (stack.size > 1 && stack.lastOrNull() is AuthRoute) {
            stack.removeAt(stack.lastIndex)
        }
    }

    fun resetCurrentTab() {
        val stack = state.currentStack
        if (stack.size > 1) {
            val root = stack.first()
            stack.clear()
            stack.add(root)
        }
    }

    /** При выходе из аккаунта убирает вкладку «Избранное» из истории. */
    fun onAuthStateChanged(isAuthorized: Boolean) {
        if (isAuthorized) return
        state.tabHistory.remove(FavoritesTabRoute)
        if (state.selectedTab == FavoritesTabRoute) {
            val target = state.tabHistory.lastOrNull() ?: FeedTabRoute
            state.tabHistory.remove(target)
            state.tabHistory.add(target)
            state.selectedTab = target
        }
    }
}
