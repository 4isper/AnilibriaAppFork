package ru.radiationx.anilibria.ui.fragments.feed

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AlibriaSearchBar
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.FastSearchDropdown
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.anilibria.ui.fragments.search.FastSearchViewModel

class FeedFragment : Fragment(), TopScroller {

    private val viewModel by viewModel<FeedViewModel> { parametersOf(composeRouter()) }

    private val searchViewModel by viewModel<FastSearchViewModel> { parametersOf(composeRouter()) }

    private val listState = LazyListState()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AppComposeTheme {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
                    val colors = LocalAppComposeColors.current
                    val insets = rememberScreenInsetsPadding()
                    val focusManager = LocalFocusManager.current
                    var query by rememberSaveable { mutableStateOf("") }
                    var searchFocused by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(insets)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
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
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        onLeadingClick = {
                                            searchFocused = false
                                            focusManager.clearFocus(true)
                                        },
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    FeedScreen(
                                        state = state,
                                        listState = listState,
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
                                    )
                                }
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
                                modifier = Modifier.padding(top = 64.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    override fun scrollToTop() {
        viewLifecycleOwner.lifecycleScope.launch {
            listState.scrollToItem(0)
        }
    }
}
