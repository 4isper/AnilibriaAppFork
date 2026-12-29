package ru.radiationx.anilibria.ui.fragments.history

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.compose.HistoryHeaders
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.ReleaseListScreen
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect

@Composable
fun HistoryRouteContent(
    importUri: String?,
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val viewModel = koinViewModel<HistoryViewModel> { parametersOf(navigator) }
    val fileViewModel = koinViewModel<HistoryFileViewModel>()
    val listState = rememberLazyListState()
    val headerState = rememberCollapsingHeaderState()
    val scope = rememberCoroutineScope()
    OnTabReselectEffect(reselectEvents) {
        headerState.expand()
        scope.launch { listState.scrollToItem(0) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            fileViewModel.onImportFileSelected(uri)
        }
    }

    var importApplied by rememberSaveable(importUri) { mutableStateOf(false) }
    LaunchedEffect(importUri) {
        if (!importUri.isNullOrEmpty() && !importApplied) {
            importApplied = true
            fileViewModel.onImportFileSelected(Uri.parse(importUri))
        }
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        ReleaseListScreen(
            title = "История",
            emptyIconRes = R.drawable.ic_history,
            emptyDesc = stringResource(R.string.placeholder_desc_nodata_history),
            data = state.data,
            searchItems = state.searchItems,
            refreshLoading = state.data.refreshLoading,
            listState = listState,
            headerState = headerState,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            onSearchQueryChange = viewModel::localSearch,
            onReleaseClick = viewModel::onItemClick,
            onReleaseCopyClick = { viewModel.onCopyClick(it) },
            onReleaseShareClick = { viewModel.onShareClick(it) },
            onReleaseShortcutClick = viewModel::onShortcutClick,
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
