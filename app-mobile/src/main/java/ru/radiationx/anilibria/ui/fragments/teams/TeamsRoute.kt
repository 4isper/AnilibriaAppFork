package ru.radiationx.anilibria.ui.fragments.teams

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
fun TeamsRouteContent(
    queryArg: String?,
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val viewModel = koinViewModel<TeamsViewModel> { parametersOf(navigator) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    OnTabReselectEffect(reselectEvents) {
        scope.launch { listState.scrollToItem(0) }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(queryArg.orEmpty()) }
    LaunchedEffect(Unit) {
        viewModel.setQueryText(query)
    }
    val colors = LocalAppComposeColors.current
    val insetsPadding = rememberScreenInsetsPadding()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        TeamsScreen(
            state = state,
            query = query,
            onQueryChange = {
                query = it
                viewModel.setQueryText(it)
            },
            onBackClick = viewModel::onBackPressed,
            onApplyClick = viewModel::onHeaderActionClick,
            listState = listState,
            modifier = Modifier.padding(insetsPadding),
        )
    }
}
