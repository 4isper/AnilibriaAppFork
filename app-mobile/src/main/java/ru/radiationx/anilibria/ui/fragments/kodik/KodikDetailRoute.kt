package ru.radiationx.anilibria.ui.fragments.kodik

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.ui.activities.player.VideoPlayerActivity
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.downloads.rememberNotificationPermissionRequest
import ru.radiationx.data.entity.domain.kodik.KodikPlayEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest

@Composable
fun KodikDetailRouteContent(
    route: KodikTitleRoute,
    navigator: AppNavigator,
) {
    val context = LocalContext.current
    val requestNotificationPermission = rememberNotificationPermissionRequest()
    val viewModel = koinViewModel<KodikDetailViewModel> { parametersOf(route) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val colors = LocalAppComposeColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        KodikDetailScreen(
            state = state,
            listState = listState,
            onBackClick = { navigator.back() },
            onRetry = viewModel::load,
            onTranslationSelect = viewModel::onTranslationSelect,
            onPlay = { link, episodeTitle ->
                context.startActivity(
                    VideoPlayerActivity.newIntent(
                        context,
                        KodikPlayRequest.create(
                            embedLink = link,
                            releaseTitle = state.title,
                            episodeTitle = episodeTitle,
                            episodeId = KodikPlayIds.episodeId(link, state.releaseId),
                            playlist = buildKodikPlaylist(state),
                        ),
                    )
                )
            },
            onDownloadClick = { link, episodeTitle ->
                requestNotificationPermission()
                viewModel.onEpisodeDownloadClick(link, episodeTitle)
            },
            onDownloadCancel = viewModel::onDownloadCancel,
            onDownloadSelect = { option ->
                requestNotificationPermission()
                viewModel.onDownloadSelect(option)
            },
            onDownloadRemove = viewModel::onDownloadRemove,
            onDownloadDismiss = viewModel::onDownloadDismiss,
            onBatchDownloadClick = { episodes ->
                requestNotificationPermission()
                viewModel.onBatchDownloadClick(episodes)
            },
            onBatchDownloadDismiss = viewModel::onBatchDownloadDismiss,
            onBatchDownloadSelect = { quality ->
                requestNotificationPermission()
                viewModel.onBatchDownloadSelect(quality)
            },
        )
    }
}

/** Упорядоченный плейлист выбранной озвучки для нативного плеера (плейлист и автопереход). */
private fun buildKodikPlaylist(state: KodikDetailScreenState): List<KodikPlayEpisode> {
    val selected = state.translations.firstOrNull { it.key == state.selectedTranslationKey }
        ?: state.translations.firstOrNull()
        ?: return emptyList()
    if (selected.episodes.isNotEmpty()) {
        return selected.episodes.map { episode ->
            KodikPlayEpisode(
                episodeId = KodikPlayIds.episodeId(episode.link, state.releaseId),
                title = episode.title,
                embedLink = episode.link,
            )
        }
    }
    val singleLink = selected.singleLink?.takeIf { it.isNotBlank() } ?: return emptyList()
    return listOf(
        KodikPlayEpisode(
            episodeId = KodikPlayIds.episodeId(singleLink, state.releaseId),
            title = state.title.ifBlank { "Смотреть" },
            embedLink = singleLink,
        )
    )
}
