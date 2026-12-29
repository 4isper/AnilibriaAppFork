package ru.radiationx.anilibria.ui.fragments.youtube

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
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect

@Composable
fun YoutubeRouteContent(reselectEvents: Flow<TabRoute>) {
    val viewModel = koinViewModel<YoutubeViewModel>()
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
        YoutubeScreen(
            state = state,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            onItemClick = viewModel::onItemClick,
            onCopyClick = viewModel::onCopyClick,
            onShareClick = viewModel::onShareClick,
            listState = listState,
            headerState = headerState,
            modifier = Modifier.padding(rememberScreenInsetsPadding()),
        )
    }
}
