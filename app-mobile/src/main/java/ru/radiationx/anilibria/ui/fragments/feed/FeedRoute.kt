package ru.radiationx.anilibria.ui.fragments.feed

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.compose.AlibriaSearchBar
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderScaffold
import ru.radiationx.anilibria.ui.compose.FastSearchDropdown
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.search.FastSearchViewModel
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect

@Composable
fun FeedRouteContent(
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val viewModel = koinViewModel<FeedViewModel> { parametersOf(navigator) }
    val searchViewModel = koinViewModel<FastSearchViewModel> { parametersOf(navigator) }
    val listState = rememberLazyListState()
    val headerState = rememberCollapsingHeaderState()
    val scope = rememberCoroutineScope()
    OnTabReselectEffect(reselectEvents) {
        headerState.expand()
        scope.launch { listState.scrollToItem(0) }
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current
    val insets = rememberScreenInsetsPadding()
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var searchFocused by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(searchFocused) {
        if (searchFocused) {
            headerState.expand()
        }
    }
    BackHandler(enabled = searchFocused) {
        query = ""
        searchFocused = false
        searchViewModel.onQueryChange("")
        focusManager.clearFocus(true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
        ) {
            CollapsingHeaderScaffold(
                state = headerState,
                enabled = { !searchFocused },
                header = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                    ) {
                        AlibriaSearchBar(
                            hint = "Поиск по названию",
                            query = query,
                            onQueryChange = { newQuery ->
                                query = newQuery
                                searchViewModel.onQueryChange(newQuery)
                            },
                            focused = searchFocused,
                            onFocusChange = { isFocused ->
                                searchFocused = isFocused
                                if (isFocused) {
                                    viewModel.onFastSearchOpen()
                                }
                            },
                            loading = searchState.loaderState.loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            onLeadingClick = {
                                searchFocused = false
                                focusManager.clearFocus(true)
                            },
                        )
                    }
                },
            ) { topPadding ->
                FeedScreen(
                    state = state,
                    listState = listState,
                    contentPadding = topPadding,
                    onRefresh = viewModel::refreshReleases,
                    onLoadMore = viewModel::loadMore,
                    onSchedulesClick = viewModel::onSchedulesClick,
                    onScheduleItemClick = viewModel::onScheduleItemClick,
                    onRandomClick = viewModel::onRandomClick,
                    onReleaseClick = viewModel::onItemClick,
                    onReleaseCopyClick = { viewModel.onCopyClick(it) },
                    onReleaseShareClick = { viewModel.onShareClick(it) },
                    onReleaseShortcutClick = viewModel::onShortcutClick,
                    onYoutubeClick = viewModel::onYoutubeClick,
                    onYoutubeCopyClick = { viewModel.onCopyClick(it) },
                    onYoutubeShareClick = { viewModel.onShareClick(it) },
                    onWarningClick = viewModel::appWarningClick,
                    onWarningCloseClick = viewModel::appWarningCloseClick,
                    onDonationClick = viewModel::onDonationClick,
                    onDonationCloseClick = viewModel::onDonationCloseClick,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            FastSearchDropdown(
                state = searchState,
                show = searchFocused && query.isNotEmpty(),
                onSuggestionClick = { suggestion ->
                    searchViewModel.onItemClick(suggestion)
                    query = ""
                    searchFocused = false
                    focusManager.clearFocus(true)
                },
                onLocalClick = { localItem ->
                    searchViewModel.onLocalItemClick(localItem)
                    query = ""
                    searchFocused = false
                    focusManager.clearFocus(true)
                },
                onRetry = searchViewModel::refresh,
                modifier = Modifier.padding(top = 56.dp),
            )
        }
    }
}
