package ru.radiationx.anilibria.ui.fragments.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.ui.activities.player.VideoPlayerActivity
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors

@Composable
fun DownloadsRouteContent(
    navigator: AppNavigator,
) {
    val context = LocalContext.current
    val viewModel = koinViewModel<DownloadsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalAppComposeColors.current

    LaunchedEffect(viewModel) {
        viewModel.playEvent.collect { event ->
            val intent = event.kodikRequest?.let { request ->
                VideoPlayerActivity.newIntent(context, request)
            } ?: VideoPlayerActivity.newIntent(context, event.episodeId)
            context.startActivity(intent)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        DownloadsScreen(
            state = state,
            onBackClick = { navigator.back() },
            onItemClick = viewModel::onItemClick,
            onCancelClick = viewModel::onCancelClick,
            onRemoveClick = viewModel::onRemoveClick,
            onRetryClick = viewModel::onRetryClick,
            onPauseClick = viewModel::onPauseClick,
            onResumeClick = viewModel::onResumeClick,
            onPauseAllClick = viewModel::onPauseAllClick,
            onResumeAllClick = viewModel::onResumeAllClick,
            onGroupClick = { group ->
                group.toTitleRoute()?.let { navigator.navigate(it) }
            },
        )
    }
}
