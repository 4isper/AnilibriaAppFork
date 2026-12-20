package ru.radiationx.anilibria.ui.fragments.release.details

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.navigation.Screens
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared_app.common.SystemUtils

class ReleaseInfoFragment : Fragment(), TopScroller {

    private val systemUtils by inject<SystemUtils>()

    private val viewModel by viewModel<ReleaseInfoViewModel> {
        parametersOf(requireReleaseExtra(), composeRouter())
    }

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
                        ReleaseInfoScreen(
                            screenState = state,
                            listState = listState,
                            onLinkClick = viewModel::onClickLink,
                            onGenreClick = viewModel::openSearch,
                            onFavClick = viewModel::onClickFav,
                            onScheduleClick = viewModel::onScheduleClick,
                            onDescriptionExpandClick = viewModel::onDescriptionExpandClick,
                            onEpisodeClick = viewModel::onEpisodeClick,
                            onEpisodeLongClick = viewModel::onLongClickEpisode,
                            onEpisodeTabClick = viewModel::onEpisodeTabClick,
                            onTorrentCancelClick = viewModel::onCancelTorrentClick,
                            onWatchWebClick = viewModel::onClickWatchWeb,
                            onWatchAllClick = viewModel::onPlayAllClick,
                            onContinueClick = viewModel::onClickContinue,
                            onEpisodesMenuClick = { viewModel.onClickEpisodesMenu() },
                            onDonateClick = { viewModel.onClickDonate() },
                            onRemindCloseClick = viewModel::onRemindCloseClick,
                            onCommentsClick = viewModel::onCommentsClick,
                            onTorrentInfoClick = { showTorrentInfoDialog() },
                            onOpenAuthClick = viewModel::openAuth,
                            onCheckAllEpisodesClick = viewModel::onCheckAllEpisodesHistoryClick,
                            onResetEpisodesHistoryClick = viewModel::onResetEpisodesHistoryClick,
                            onMarkEpisodeUnviewedClick = viewModel::markEpisodeUnviewed,
                            onTorrentActionClick = viewModel::onTorrentClick,
                            onFileDonatePatreonClick = viewModel::onDialogPatreonClick,
                            onFileDonateClick = viewModel::onDialogDonateClick,
                            onFileDownloadClick = viewModel::downloadFile,
                            unauthEvent = viewModel.showUnauthAction.observe(),
                            fileDonateEvent = viewModel.showFileDonateAction.observe(),
                            episodesMenuEvent = viewModel.showEpisodesMenuAction.observe(),
                            episodeContextEvent = viewModel.showContextEpisodeAction.observe(),
                        )
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.playWebAction.observe().onEach {
            playWeb(it.link, it.code)
        }.launchInResumed(viewLifecycleOwner)

        viewModel.playEpisodeAction.observe().onEach {
            playEpisode(it.id)
        }.launchInResumed(viewLifecycleOwner)

        viewModel.openDownloadedFileAction.observe().onEach {
            systemUtils.openLocalFile(it)
        }.launchInResumed(viewLifecycleOwner)

        viewModel.shareDownloadedFileAction.observe().onEach {
            systemUtils.shareLocalFile(it)
        }.launchInResumed(viewLifecycleOwner)
    }

    override fun scrollToTop() {
        viewLifecycleOwner.lifecycleScope.launch {
            listState.scrollToItem(0)
        }
    }

    private fun playEpisode(id: EpisodeId) {
        val intent = Screens.Player(id).createIntent(requireContext())
        startActivity(intent)
    }

    private fun playWeb(link: String, code: String) {
        viewModel.onWebPlayerClick()
        val intent = Screens.WebPlayer(link, code).createIntent(requireContext())
        startActivity(intent)
    }

    private fun showTorrentInfoDialog() {
        TorrentInfoDialogFragment().show(childFragmentManager, "torrents")
    }
}
