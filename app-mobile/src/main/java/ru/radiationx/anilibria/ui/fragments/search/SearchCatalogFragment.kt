package ru.radiationx.anilibria.ui.fragments.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.shared.ktx.android.getExtra
import ru.radiationx.shared.ktx.android.putExtra

class SearchCatalogFragment : Fragment(), TopScroller {

    companion object {
        private const val ARG_GENRE = "arg_genre"

        fun newInstance(genre: String? = null) = SearchCatalogFragment().putExtra {
            putString(ARG_GENRE, genre)
        }
    }

    private val argGenre by lazy { getExtra<String>(ARG_GENRE) }

    private val viewModel by viewModel<CatalogViewModel> {
        parametersOf(CatalogExtra(genre = argGenre), composeRouter())
    }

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
                    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
                    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
                    val colors = LocalAppComposeColors.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background)
                    ) {
                        SearchCatalogScreen(
                            state = state,
                            filterState = filterState,
                            searchState = searchState,
                            listState = listState,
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
            }
        }
    }

    override fun scrollToTop() {
        viewLifecycleOwner.lifecycleScope.launch {
            listState.scrollToItem(0)
        }
    }
}
