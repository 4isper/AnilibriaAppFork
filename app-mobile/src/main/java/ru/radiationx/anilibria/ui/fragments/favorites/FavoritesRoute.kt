package ru.radiationx.anilibria.ui.fragments.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.ReleaseListScreen
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect

@Composable
fun FavoritesRouteContent(
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val viewModel = koinViewModel<FavoritesViewModel> { parametersOf(navigator) }
    val listState = rememberLazyListState()
    val headerState = rememberCollapsingHeaderState()
    val scope = rememberCoroutineScope()
    OnTabReselectEffect(reselectEvents) {
        headerState.expand()
        scope.launch { listState.scrollToItem(0) }
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        ReleaseListScreen(
            title = stringResource(R.string.fragment_title_favorites),
            emptyIconRes = R.drawable.ic_fav_border,
            emptyDesc = stringResource(R.string.placeholder_desc_nodata_favorites),
            data = state.data,
            searchItems = state.searchItems,
            refreshLoading = state.data.refreshLoading || state.deletingItemIds.isNotEmpty(),
            listState = listState,
            headerState = headerState,
            onRefresh = viewModel::refreshReleases,
            onLoadMore = viewModel::loadMore,
            onSearchQueryChange = viewModel::localSearch,
            onReleaseClick = viewModel::onItemClick,
            onReleaseCopyClick = { viewModel.onCopyClick(it) },
            onReleaseShareClick = { viewModel.onShareClick(it) },
            onReleaseShortcutClick = viewModel::onShortcutClick,
            onReleaseDeleteClick = { viewModel.deleteFav(it.id) },
            modifier = Modifier.padding(rememberScreenInsetsPadding()),
        )
    }
}
