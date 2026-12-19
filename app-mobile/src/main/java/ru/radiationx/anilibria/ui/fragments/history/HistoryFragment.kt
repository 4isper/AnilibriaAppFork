package ru.radiationx.anilibria.ui.fragments.history

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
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
import ru.radiationx.anilibria.ui.compose.HistoryHeaders
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.ReleaseListScreen
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.shared.ktx.android.getExtra
import ru.radiationx.shared.ktx.android.putExtra

class HistoryFragment : Fragment(), TopScroller {

    companion object {
        private const val ARG_IMPORT_URI = "import_uri"

        fun newInstance(importUri: Uri?) = HistoryFragment().putExtra {
            putParcelable(ARG_IMPORT_URI, importUri)
        }
    }

    private val viewModel by viewModel<HistoryViewModel> { parametersOf(composeRouter()) }

    private val fileViewModel by viewModel<HistoryFileViewModel>()

    private val listState = LazyListState()

    private val importLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) {
        if (it != null) {
            fileViewModel.onImportFileSelected(it)
        }
    }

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
                            title = "История",
                            emptyIconRes = R.drawable.ic_history,
                            emptyDesc = stringResource(R.string.placeholder_desc_nodata_history),
                            data = state.data,
                            searchItems = state.searchItems,
                            refreshLoading = state.data.refreshLoading,
                            listState = listState,
                            onRefresh = viewModel::refresh,
                            onLoadMore = viewModel::loadMore,
                            onSearchQueryChange = viewModel::localSearch,
                            onReleaseClick = viewModel::onItemClick,
                            onReleaseCopyClick = { viewModel.onCopyClick(it) },
                            onReleaseShareClick = { viewModel.onShareClick(it) },
                            onReleaseShortcutClick = { viewModel.onShortcutClick(it) },
                            onReleaseDeleteClick = viewModel::onDeleteClick,
                            onBackClick = viewModel::onBackPressed,
                            historyHeaders = HistoryHeaders(
                                onImportClick = { importLauncher.launch("application/json") },
                                onExportClick = fileViewModel::onExportClick,
                            ),
                            modifier = Modifier.padding(rememberScreenInsetsPadding()),
                        )
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val importUri = getExtra<Uri>(ARG_IMPORT_URI)
        if (importUri != null) {
            fileViewModel.onImportFileSelected(importUri)
            arguments?.remove(ARG_IMPORT_URI)
        }
    }

    override fun scrollToTop() {
        viewLifecycleOwner.lifecycleScope.launch {
            listState.scrollToItem(0)
        }
    }
}
