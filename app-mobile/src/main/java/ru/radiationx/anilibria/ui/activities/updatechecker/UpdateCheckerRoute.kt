package ru.radiationx.anilibria.ui.activities.updatechecker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.shared_app.common.SystemUtils

@Composable
fun UpdateCheckerRouteContent(
    force: Boolean,
    onBackClick: () -> Unit,
) {
    val viewModel = koinViewModel<CheckerViewModel> {
        parametersOf(CheckerExtra(forceLoad = force))
    }
    val systemUtils = koinGet<SystemUtils>()
    val state by viewModel.state.collectAsStateWithLifecycle(
        initialValue = CheckerScreenState()
    )

    LaunchedEffect(viewModel) {
        viewModel.checkUpdate()
    }
    LaunchedEffect(viewModel) {
        viewModel.openDownloadedFileAction.observe().collect {
            systemUtils.openLocalFile(it)
        }
    }

    UpdateCheckerScreen(
        state = state,
        onBackClick = onBackClick,
        onRetryClick = { viewModel.checkUpdate(true) },
        onLinkClick = viewModel::onLinkClick,
        onCancelDownloadClick = viewModel::onCancelDownloadClick,
    )
}
