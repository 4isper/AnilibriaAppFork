package ru.radiationx.anilibria.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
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
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavBackStackSerializer

/**
 * Стабильный ключ вкладки для saveable-состояния. Не зависит от hashCode/имени класса,
 * поэтому переживает process death и не ломается при обфускации.
 */
internal val TabRoute.stableKey: String
    get() = when (this) {
        FeedTabRoute -> "feed"
        FavoritesTabRoute -> "favorites"
        CatalogTabRoute -> "catalog"
        KodikTabRoute -> "kodik"
        YoutubeTabRoute -> "youtube"
        OtherTabRoute -> "other"
    }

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
private fun rememberSelectedTab(initialTab: TabRoute): MutableState<TabRoute> {
    return rememberSerializable(stateSerializer = TabRoute.serializer()) {
        mutableStateOf(initialTab)
    }
}

/**
 * Состояние навигации: у каждой вкладки свой бэкстек Navigation 3, выбранная
 * вкладка и история вкладок сохраняются при пересоздании и process death.
 */
class NavigationState(
    val startRoute: TabRoute,
    private val topLevelRouteState: MutableState<TabRoute>,
    val backStacks: Map<TabRoute, NavBackStack<AppRoute>>,
    val tabHistory: SnapshotStateList<TabRoute>,
) {
    var selectedTab: TabRoute
        get() = topLevelRouteState.value
        set(value) {
            topLevelRouteState.value = value
        }

    val currentStack: NavBackStack<AppRoute>
        get() = backStacks.getValue(selectedTab)

    val currentRoute: AppRoute
        get() = currentStack.lastOrNull() ?: selectedTab

    @Composable
    fun toDecoratedEntries(
        entryProvider: (NavKey) -> NavEntry<NavKey>,
    ): List<NavEntry<NavKey>> {
        // key(stableKey) даёт каждой вкладке собственные composite key / SaveableStateHolder /
        // ViewModelStoreProvider: без этого вкладки делят store и состояние экранов.
        val decoratedByTab = backStacks.mapValues { (tab, stack) ->
            key(tab.stableKey) {
                // contentKey по умолчанию зависит только от ключа маршрута, поэтому одинаковый
                // ReleaseRoute в разных вкладках получал бы общий SaveableState/ViewModelStore.
                val tabEntryProvider: (NavKey) -> NavEntry<NavKey> = { entryKey ->
                    val entry = entryProvider(entryKey)
                    NavEntry(
                        key = entryKey,
                        contentKey = "${tab.stableKey}|${entry.contentKey}",
                        metadata = entry.metadata,
                    ) {
                        entry.Content()
                    }
                }
                val decorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                    rememberViewModelStoreNavEntryDecorator<NavKey>(),
                )
                rememberDecoratedNavEntries(
                    backStack = stack,
                    entryDecorators = decorators,
                    entryProvider = tabEntryProvider,
                )
            }
        }
        return decoratedByTab[selectedTab].orEmpty()
    }
}

@Composable
fun rememberNavigationState(): NavigationState {
    val topLevelRoute = rememberSelectedTab(FeedTabRoute)
    val stackSerializer = remember {
        NavBackStackSerializer<AppRoute>(AppRoute.serializer())
    }
    val backStacks = MainTabRoutes.associateWith { route ->
        key(route.stableKey) {
            rememberSerializable(serializer = stackSerializer) {
                NavBackStack<AppRoute>(route)
            }
        }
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
