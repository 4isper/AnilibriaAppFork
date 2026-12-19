package ru.radiationx.anilibria.ui.fragments.favorites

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
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.ReleaseListScreen
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.TopScroller

class FavoritesFragment : Fragment(), TopScroller {

    private val viewModel by viewModel<FavoritesViewModel> { parametersOf(composeRouter()) }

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
                    val colors = LocalAppComposeColors.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background)
                    ) {
                        ReleaseListScreen(
                            title = stringResource(R.string.fragment_title_favorites),
                            emptyIconRes = R.drawable.ic_fav_border,
                            emptyDesc = stringResource(R.string.placeholder_desc_nodata_favorites),
                            data = state.data,
                            searchItems = state.searchItems,
                            refreshLoading = state.data.refreshLoading || state.deletingItemIds.isNotEmpty(),
                            listState = listState,
                            onRefresh = viewModel::refreshReleases,
                            onLoadMore = viewModel::loadMore,
                            onSearchQueryChange = viewModel::localSearch,
                            onReleaseClick = viewModel::onItemClick,
                            onReleaseCopyClick = { viewModel.onCopyClick(it) },
                            onReleaseShareClick = { viewModel.onShareClick(it) },
                            onReleaseShortcutClick = { viewModel.onShortcutClick(it) },
                            onReleaseDeleteClick = { viewModel.deleteFav(it.id) },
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
