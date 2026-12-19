package ru.radiationx.anilibria.ui.fragments.feed

import android.os.Bundle
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.Insets
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.databinding.FragmentFeedComposeBinding
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.BaseSearchFragment
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.anilibria.ui.fragments.search.FastSearchAdapter
import ru.radiationx.anilibria.ui.fragments.search.FastSearchViewModel
import ru.radiationx.anilibria.utils.dimensions.Dimensions
import searchbar.NavigationIcon

/**
 * Лента: контент (предупреждения, расписание, донат-карточка, релизы/YouTube,
 * «Случайный релиз», футеры, плейсхолдеры) на Compose. Строка поиска и оверлей
 * fast-search пока остаются на View-компоненте BaseSearchFragment/SearchView.
 */
class FeedFragment : BaseSearchFragment<FragmentFeedComposeBinding>(R.layout.fragment_feed_compose), TopScroller {

    private val searchAdapter = FastSearchAdapter(
        clickListener = { searchViewModel.onItemClick(it) },
        localClickListener = { searchViewModel.onLocalItemClick(it) },
        retryClickListener = { searchViewModel.refresh() }
    )

    private val viewModel by viewModel<FeedViewModel> { parametersOf(composeRouter()) }

    private val searchViewModel by viewModel<FastSearchViewModel> { parametersOf(composeRouter()) }

    private val listState = LazyListState()

    override fun onCreateBinding(view: View): FragmentFeedComposeBinding {
        return FragmentFeedComposeBinding.bind(view)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        baseBinding.toolbar.title = "Лента"

        baseBinding.searchView.apply {
            setHint("Поиск по названию")
            setNavigationIcon(NavigationIcon.Search)
            setOnFocusChangeListener { hasFocus ->
                if (hasFocus) {
                    setNavigationIcon(NavigationIcon.Arrow)
                    viewModel.onFastSearchOpen()
                    baseBinding.appbarLayout.setExpanded(true)
                } else {
                    setNavigationIcon(NavigationIcon.Search)
                }
            }
            setOnQueryTextListener { newText ->
                searchViewModel.onQueryChange(newText)
            }
            setContentAdapter(searchAdapter)
        }

        searchViewModel.state.onEach { state ->
            baseBinding.searchView.setLoading(state.loaderState.loading)
            searchAdapter.bindItems(state)
        }.launchIn(viewLifecycleOwner.lifecycleScope)

        binding.root.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        binding.root.setContent {
            AppComposeTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val colors = LocalAppComposeColors.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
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
        }
    }

    override fun updateDimens(dimensions: Dimensions) {
        super.updateDimens(dimensions)
        baseBinding.searchView.updateLayoutParams<CoordinatorLayout.LayoutParams> {
            topMargin = dimensions.top
        }
        baseBinding.searchView.setFieldInsets(Insets.of(dimensions.left, 0, dimensions.right, 0))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        baseBinding.searchView.setContentAdapter(null)
    }

    override fun scrollToTop() {
        viewLifecycleOwner.lifecycleScope.launch {
            listState.scrollToItem(0)
        }
        baseBinding.appbarLayout.setExpanded(true, true)
    }
}
