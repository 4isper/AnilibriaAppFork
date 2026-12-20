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
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.databinding.DialogFileDownloadBinding
import ru.radiationx.anilibria.navigation.Screens
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared_app.common.SystemUtils
import taiwa.TaiwaAction
import taiwa.alert.alert
import taiwa.bottomsheet.bottomSheetTaiwa

class ReleaseInfoFragment : Fragment(), TopScroller {

    private val systemUtils by inject<SystemUtils>()

    private val viewModel by viewModel<ReleaseInfoViewModel> {
        parametersOf(requireReleaseExtra(), composeRouter())
    }

    private val listState = LazyListState()

    private val episodeMenuTaiwa by bottomSheetTaiwa {
        body {
            item {
                icon(R.drawable.ic_baseline_done_all_24)
                title("Отметить все как просмотренные")
                action(TaiwaAction.Close)
                onClick { viewModel.onCheckAllEpisodesHistoryClick() }
            }
            item {
                icon(R.drawable.ic_baseline_remove_done_24)
                title("Сбросить историю просмотров")
                tint(androidx.appcompat.R.attr.colorError)
                action(TaiwaAction.Close)
                onClick { viewModel.onResetEpisodesHistoryClick() }
            }
        }
    }

    private val episodeTaiwa by bottomSheetTaiwa()

    private val torrentTaiwa by bottomSheetTaiwa()

    private val favoriteTaiwa by bottomSheetTaiwa {
        body {
            message {
                text("Для выполнения действия необходимо авторизоваться. Авторизоваться?")
            }
            buttons {
                action(TaiwaAction.Close)
                button {
                    text("Да")
                    onClick { viewModel.openAuth() }
                }
                button {
                    text("Нет")
                }
            }
        }
    }

    private val fileDonateAlert by alert()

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
                            onTorrentClick = { showTorrentDialog(it) },
                            onTorrentCancelClick = viewModel::onCancelTorrentClick,
                            onWatchWebClick = viewModel::onClickWatchWeb,
                            onWatchAllClick = viewModel::onPlayAllClick,
                            onContinueClick = viewModel::onClickContinue,
                            onEpisodesMenuClick = { viewModel.onClickEpisodesMenu() },
                            onDonateClick = { viewModel.onClickDonate() },
                            onRemindCloseClick = viewModel::onRemindCloseClick,
                            onCommentsClick = viewModel::onCommentsClick,
                            onTorrentInfoClick = { showTorrentInfoDialog() },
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

        viewModel.showUnauthAction.observe().onEach {
            showFavoriteDialog()
        }.launchInResumed(viewLifecycleOwner)

        viewModel.showFileDonateAction.observe().onEach {
            showFileDonateDialog(it)
        }.launchInResumed(viewLifecycleOwner)

        viewModel.showEpisodesMenuAction.observe().onEach {
            showEpisodesMenuDialog()
        }.launchInResumed(viewLifecycleOwner)

        viewModel.showContextEpisodeAction.observe().onEach {
            showLongPressEpisodeDialog(it)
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

    private fun showFileDonateDialog(url: String) {
        val dialogBinding = fileDonateAlert.setContentBinding {
            DialogFileDownloadBinding.inflate(it, null, false)
        }
        dialogBinding.dialogFilePatreonBtn.setOnClickListener {
            viewModel.onDialogPatreonClick()
            fileDonateAlert.close()
        }
        dialogBinding.dialogFileDonateBtn.setOnClickListener {
            viewModel.onDialogDonateClick()
            fileDonateAlert.close()
        }
        dialogBinding.dialogFileDownloadBtn.setOnClickListener {
            viewModel.downloadFile(url)
            fileDonateAlert.close()
        }
        fileDonateAlert.show()
    }

    private fun showEpisodesMenuDialog() {
        episodeMenuTaiwa.show()
    }

    private fun showLongPressEpisodeDialog(episode: Episode) {
        episodeTaiwa.setContent {
            body {
                item {
                    icon(R.drawable.ic_baseline_remove_done_24)
                    title("Отметить как непросмотренная")
                    tint(androidx.appcompat.R.attr.colorError)
                    action(TaiwaAction.Close)
                    onClick { viewModel.markEpisodeUnviewed(episode) }
                }
            }
        }
        episodeTaiwa.show()
    }

    private fun showTorrentDialog(id: TorrentId) {
        torrentTaiwa.setContent {
            body {
                item {
                    icon(R.drawable.ic_outline_file_open_24)
                    title("Открыть файл")
                    action(TaiwaAction.Close)
                    onClick { viewModel.onTorrentClick(id, TorrentAction.Open) }
                }
                item {
                    icon(R.drawable.ic_baseline_share_24)
                    title("Поделиться файлом")
                    action(TaiwaAction.Close)
                    onClick { viewModel.onTorrentClick(id, TorrentAction.Share) }
                }
                item {
                    icon(R.drawable.ic_baseline_open_in_new_24)
                    title("Открыть ссылку на файл")
                    action(TaiwaAction.Close)
                    onClick { viewModel.onTorrentClick(id, TorrentAction.OpenUrl) }
                }
                item {
                    icon(R.drawable.ic_baseline_share_24)
                    title("Поделиться ссылкой на файл")
                    action(TaiwaAction.Close)
                    onClick { viewModel.onTorrentClick(id, TorrentAction.ShareUrl) }
                }
            }
        }
        torrentTaiwa.show()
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

    private fun showFavoriteDialog() {
        favoriteTaiwa.show()
    }

    private fun showTorrentInfoDialog() {
        TorrentInfoDialogFragment().show(childFragmentManager, "torrents")
    }
}
