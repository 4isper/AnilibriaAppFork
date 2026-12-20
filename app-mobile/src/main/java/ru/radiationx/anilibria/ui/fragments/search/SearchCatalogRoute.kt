package ru.radiationx.anilibria.ui.fragments.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect

@Composable
fun CatalogRouteContent(
    genre: String?,
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val viewModel = koinViewModel<CatalogViewModel> {
        parametersOf(CatalogExtra(genre = genre), navigator)
    }
    val searchViewModel = koinViewModel<FastSearchViewModel> { parametersOf(navigator) }
    val listState = rememberLazyListState()
    val headerState = rememberCollapsingHeaderState()
    val scope = rememberCoroutineScope()
    OnTabReselectEffect(reselectEvents) {
        headerState.expand()
        scope.launch { listState.scrollToItem(0) }
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        SearchCatalogScreen(
            state = state,
            filterState = filterState,
            searchState = searchState,
            listState = listState,
            headerState = headerState,
            onRefresh = viewModel::refreshReleases,
            onLoadMore = viewModel::loadMore,
            onReleaseClick = { viewModel.onItemClick(it) },
            onReleaseCopyClick = { viewModel.onCopyClick(it) },
            onReleaseShareClick = { viewModel.onShareClick(it) },
            onReleaseShortcutClick = { viewModel.onShortcutClick(it) },
            onRemindClose = viewModel::onRemindClose,
            onAcceptFilter = viewModel::onAcceptDialog,
            onFastSearchOpen = viewModel::onFastSearchOpen,
            onFastSearchQueryChange = searchViewModel::onQueryChange,
            onFastSearchSuggestionClick = { searchViewModel.onItemClick(it) },
            onFastSearchLocalClick = { searchViewModel.onLocalItemClick(it) },
            onFastSearchRetry = searchViewModel::refresh,
            modifier = Modifier.padding(rememberScreenInsetsPadding()),
        )
    }
}
