package ru.radiationx.anilibria.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer

private val tabHistorySaver = listSaver<SnapshotStateList<TabRoute>, Int>(
    save = { list -> list.map { MainTabRoutes.indexOf(it) } },
    restore = { ids ->
        mutableStateListOf<TabRoute>().apply {
            addAll(ids.mapNotNull { MainTabRoutes.getOrNull(it) })
            if (isEmpty()) add(FeedTabRoute)
        }
    },
)

@Composable
private fun rememberSelectedTab(initialKey: NavKey): MutableState<NavKey> {
    return rememberSerializable(stateSerializer = NavKeySerializer()) {
        mutableStateOf(initialKey)
    }
}

/**
 * Состояние навигации: у каждой вкладки свой бэкстек Navigation 3, выбранная
 * вкладка и история вкладок сохраняются при пересоздании и process death.
 */
class NavigationState(
    val startRoute: TabRoute,
    private val topLevelRouteState: MutableState<NavKey>,
    val backStacks: Map<TabRoute, NavBackStack<NavKey>>,
    val tabHistory: SnapshotStateList<TabRoute>,
) {
    var selectedTab: TabRoute
        get() = topLevelRouteState.value as? TabRoute ?: startRoute
        set(value) {
            topLevelRouteState.value = value
        }

    val currentStack: NavBackStack<NavKey>
        get() = backStacks.getValue(selectedTab)

    val currentRoute: NavKey
        get() = currentStack.lastOrNull() ?: selectedTab

    @Composable
    fun toDecoratedEntries(
        entryProvider: (NavKey) -> NavEntry<NavKey>,
    ): List<NavEntry<NavKey>> {
        val decoratedByTab = backStacks.mapValues { (_, stack) ->
            val decorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                rememberViewModelStoreNavEntryDecorator<NavKey>(),
            )
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = decorators,
                entryProvider = entryProvider,
            )
        }
        return decoratedByTab[selectedTab].orEmpty()
    }
}

@Composable
fun rememberNavigationState(): NavigationState {
    val topLevelRoute = rememberSelectedTab(FeedTabRoute)
    val backStacks = MainTabRoutes.associateWith { route ->
        rememberNavBackStack(route)
    }
    val tabHistory = rememberSaveable(saver = tabHistorySaver) {
        mutableStateListOf<TabRoute>(FeedTabRoute)
    }
    return remember {
        NavigationState(
            startRoute = FeedTabRoute,
            topLevelRouteState = topLevelRoute,
            backStacks = backStacks,
            tabHistory = tabHistory,
        )
    }
}
