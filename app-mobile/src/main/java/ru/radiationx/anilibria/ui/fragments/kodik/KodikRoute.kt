package ru.radiationx.anilibria.ui.fragments.kodik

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
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect

@Composable
fun KodikRouteContent(
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val viewModel = koinViewModel<KodikViewModel> { parametersOf(navigator) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    OnTabReselectEffect(reselectEvents) {
        scope.launch { listState.scrollToItem(0) }
    }
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        KodikScreen(
            state = state,
            listState = listState,
            onQueryChange = viewModel::onQueryChange,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            onRetry = viewModel::retry,
            onItemClick = viewModel::onItemClick,
            onOpenSettings = viewModel::onOpenSettings,
            modifier = Modifier.padding(rememberScreenInsetsPadding()),
        )
    }
}
