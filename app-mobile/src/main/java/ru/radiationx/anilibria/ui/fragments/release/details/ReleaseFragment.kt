package ru.radiationx.anilibria.ui.fragments.release.details

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.navigation.Screens
import ru.radiationx.anilibria.navigation.composeRouter
import ru.radiationx.anilibria.ui.common.BackButtonListener
import ru.radiationx.anilibria.ui.common.webpage.WebPageStateWebViewClient
import ru.radiationx.anilibria.ui.common.webpage.compositeWebViewClientOf
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.SharedReceiver
import ru.radiationx.anilibria.ui.fragments.TopScroller
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsCss
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsViewModel
import ru.radiationx.anilibria.ui.fragments.comments.webview.VkWebChromeClient
import ru.radiationx.anilibria.ui.fragments.comments.webview.VkWebViewClient
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.di.MainClientQualifier
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.shared.ktx.android.getExtra
import ru.radiationx.shared.ktx.android.launchInResumed
import ru.radiationx.shared.ktx.android.postopneEnterTransitionWithTimout
import ru.radiationx.shared.ktx.android.putExtra
import ru.radiationx.shared.ktx.android.setWebViewClientCompat
import ru.radiationx.shared_app.common.SystemUtils

/* Created by radiationx on 16.11.17. */
open class ReleaseFragment : Fragment(),
    SharedReceiver, BackButtonListener, TopScroller {

    companion object {
        private const val ARG_ID: String = "release_id"
        private const val ARG_ID_CODE: String = "release_id_code"
        private const val ARG_ITEM: String = "release_item"

        private const val WEB_VIEW_SCROLL_Y = "wvsy"

        private const val PAGE_INFO = 0
        private const val PAGE_COMMENTS = 1

        fun newInstance(
            id: ReleaseId? = null,
            code: ReleaseCode? = null,
            item: Release? = null,
        ) = ReleaseFragment().putExtra {
            putParcelable(ARG_ID, id)
            putParcelable(ARG_ID_CODE, code)
            putParcelable(ARG_ITEM, item)
        }
    }

    private val shortcutHelper by inject<ShortcutHelper>()
    private val systemUtils by inject<SystemUtils>()
    private val appThemeController by inject<AppThemeController>()

    val releaseExtra: ReleaseExtra by lazy {
        ReleaseExtra(
            id = getExtra(ARG_ID),
            code = getExtra(ARG_ID_CODE),
            release = getExtra(ARG_ITEM)
        )
    }

    private val viewModel by viewModel<ReleaseViewModel> {
        parametersOf(releaseExtra, composeRouter())
    }

    private val infoViewModel by viewModel<ReleaseInfoViewModel> {
        parametersOf(releaseExtra, composeRouter())
    }

    private val commentsViewModel by viewModel<VkCommentsViewModel> {
        parametersOf(releaseExtra, composeRouter())
    }

    private val insetsController: WindowInsetsControllerCompat by lazy {
        val window = requireActivity().window
        WindowCompat.getInsetsController(window, window.decorView)
    }

    private val infoListState = LazyListState()

    private val pageRequests = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    private val hiddenState = mutableStateOf(false)

    private var defaultLightStatusBar = false
    private var enterTransitionStarted = false
    private var currentPage = PAGE_INFO
    private var webViewScrollPos = 0
    private var webView: ExtendedWebView? = null

    override var transitionNameLocal = ""

    override fun setTransitionName(name: String) {
        transitionNameLocal = name
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        webViewScrollPos = savedInstanceState?.getInt(WEB_VIEW_SCROLL_Y, 0) ?: 0
        enterTransitionStarted = false
        defaultLightStatusBar = insetsController.isAppearanceLightStatusBars
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            transitionName = transitionNameLocal
            setContent {
                AppComposeTheme {
                    val pagerState by viewModel.state.collectAsStateWithLifecycle()
                    val infoState by infoViewModel.state.collectAsStateWithLifecycle()
                    val commentsState by commentsViewModel.state.collectAsStateWithLifecycle()
                    val colors = LocalAppComposeColors.current
                    val infoActions = remember(infoViewModel) { createInfoActions() }
                    val commentsActions = remember(commentsViewModel) { createCommentsActions() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background)
                    ) {
                        ReleaseScreen(
                            pagerState = pagerState,
                            infoState = infoState,
                            commentsState = commentsState,
                            infoActions = infoActions,
                            commentsActions = commentsActions,
                            infoListState = infoListState,
                            defaultLightStatusBar = defaultLightStatusBar,
                            isFragmentHidden = hiddenState.value,
                            openCommentsEvent = viewModel.openCommentsAction,
                            pageRequests = pageRequests,
                            onPageSelected = ::onPageSelected,
                            onBackClick = { viewModel.onBackPressed() },
                            onCopyLinkClick = { viewModel.onCopyLinkClick() },
                            onShareClick = { viewModel.onShareClick() },
                            onShortcutAddClick = { viewModel.onShortcutAddClick() },
                            onStatusBarLightChange = { light ->
                                insetsController.isAppearanceLightStatusBars = light
                            },
                            onPosterLoaded = { startPostponedTransitionIfNeeded() },
                        )
                    }
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        postopneEnterTransitionWithTimout()

        viewModel.shareAction.observe().onEach {
            systemUtils.shareText(it)
        }.launchInResumed(viewLifecycleOwner)

        viewModel.copyAction.observe().onEach {
            systemUtils.copyToClipBoard(it)
            Toast.makeText(requireContext(), "Ссылка скопирована", Toast.LENGTH_SHORT).show()
        }.launchInResumed(viewLifecycleOwner)

        viewModel.shortcutAction.observe().onEach {
            shortcutHelper.addShortcut(it)
        }.launchInResumed(viewLifecycleOwner)

        infoViewModel.playWebAction.observe().onEach {
            playWeb(it.link, it.code)
        }.launchInResumed(viewLifecycleOwner)

        infoViewModel.playEpisodeAction.observe().onEach {
            playEpisode(it.id)
        }.launchInResumed(viewLifecycleOwner)

        infoViewModel.openDownloadedFileAction.observe().onEach {
            systemUtils.openLocalFile(it)
        }.launchInResumed(viewLifecycleOwner)

        infoViewModel.shareDownloadedFileAction.observe().onEach {
            systemUtils.shareLocalFile(it)
        }.launchInResumed(viewLifecycleOwner)

        commentsViewModel.reloadEvent.onEach {
            webView?.reload()
        }.launchInResumed(viewLifecycleOwner)
    }

    private fun createInfoActions(): ReleaseInfoActions {
        return ReleaseInfoActions(
            onLinkClick = infoViewModel::onClickLink,
            onGenreClick = infoViewModel::openSearch,
            onFavClick = infoViewModel::onClickFav,
            onScheduleClick = infoViewModel::onScheduleClick,
            onDescriptionExpandClick = infoViewModel::onDescriptionExpandClick,
            onEpisodeClick = infoViewModel::onEpisodeClick,
            onEpisodeLongClick = infoViewModel::onLongClickEpisode,
            onEpisodeTabClick = infoViewModel::onEpisodeTabClick,
            onTorrentCancelClick = infoViewModel::onCancelTorrentClick,
            onWatchWebClick = infoViewModel::onClickWatchWeb,
            onWatchAllClick = infoViewModel::onPlayAllClick,
            onContinueClick = infoViewModel::onClickContinue,
            onEpisodesMenuClick = { infoViewModel.onClickEpisodesMenu() },
            onDonateClick = { infoViewModel.onClickDonate() },
            onRemindCloseClick = infoViewModel::onRemindCloseClick,
            onCommentsClick = { infoViewModel.onCommentsClick() },
            onTorrentInfoClick = { showTorrentInfoDialog() },
            onOpenAuthClick = infoViewModel::openAuth,
            onCheckAllEpisodesClick = infoViewModel::onCheckAllEpisodesHistoryClick,
            onResetEpisodesHistoryClick = infoViewModel::onResetEpisodesHistoryClick,
            onMarkEpisodeUnviewedClick = infoViewModel::markEpisodeUnviewed,
            onTorrentActionClick = infoViewModel::onTorrentClick,
            onFileDonatePatreonClick = infoViewModel::onDialogPatreonClick,
            onFileDonateClick = infoViewModel::onDialogDonateClick,
            onFileDownloadClick = infoViewModel::downloadFile,
            unauthEvent = infoViewModel.showUnauthAction.observe(),
            fileDonateEvent = infoViewModel.showFileDonateAction.observe(),
            episodesMenuEvent = infoViewModel.showEpisodesMenuAction.observe(),
            episodeContextEvent = infoViewModel.showContextEpisodeAction.observe(),
        )
    }

    private fun createCommentsActions(): VkCommentsActions {
        return VkCommentsActions(
            onReloadPage = commentsViewModel::pageReload,
            onReloadData = commentsViewModel::refresh,
            onCloseVkBlocked = commentsViewModel::closeVkBlockedError,
            onCloseJsError = commentsViewModel::closeJsError,
            onWebViewCreated = { view ->
                setupWebView(view)
            },
            onWebViewDisposed = {
                webView = null
            },
        )
    }

    private fun startPostponedTransitionIfNeeded() {
        if (!enterTransitionStarted) {
            enterTransitionStarted = true
            startPostponedEnterTransition()
        }
    }

    private fun onPageSelected(page: Int) {
        currentPage = page
        if (page == PAGE_COMMENTS) {
            viewModel.onCommentsSwipe()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                commentsViewModel.setVisibleToUser(true)
            }
        } else {
            commentsViewModel.setVisibleToUser(false)
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        hiddenState.value = hidden
    }

    override fun onBackPressed(): Boolean {
        if (currentPage != PAGE_INFO) {
            pageRequests.tryEmit(PAGE_INFO)
            return true
        }
        return false
    }

    override fun onResume() {
        super.onResume()
        if (currentPage == PAGE_COMMENTS) {
            commentsViewModel.setVisibleToUser(true)
        }
    }

    override fun onPause() {
        commentsViewModel.setVisibleToUser(false)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.let { view ->
            outState.putInt(WEB_VIEW_SCROLL_Y, view.scrollY)
        }
    }

    override fun onDestroyView() {
        insetsController.isAppearanceLightStatusBars = defaultLightStatusBar
        webView?.setJsLifeCycleListener(null)
        webView?.setWebViewClientCompat(null)
        webView?.webChromeClient = android.webkit.WebChromeClient()
        webView?.endWork()
        webView = null
        super.onDestroyView()
    }

    override fun scrollToTop() {
        if (currentPage == PAGE_COMMENTS) {
            webView?.scrollTo(0, 0)
        } else {
            viewLifecycleOwner.lifecycleScope.launch {
                infoListState.scrollToItem(0)
            }
        }
    }

    private fun setupWebView(view: ExtendedWebView) {
        webView = view
        val jsListener = object : ExtendedWebView.JsLifeCycleListener {
            override fun onDomContentComplete(actions: ArrayList<String>?) {
            }

            override fun onPageComplete(actions: ArrayList<String>?) {
                view.syncWithJs {
                    view.scrollTo(0, webViewScrollPos)
                }
            }
        }
        view.setJsLifeCycleListener(jsListener)
        view.settings.apply {
            databaseEnabled = true
        }
        val webViewClient = compositeWebViewClientOf(
            WebPageStateWebViewClient { commentsViewModel.onNewPageState(it) },
            VkWebViewClient(
                commentsViewModel,
                systemUtils,
                GlobalContext.get().get<IClient>(qualifier = MainClientQualifier),
                GlobalContext.get().get<VkCommentsCss>(),
                appThemeController,
            )
        )
        view.setWebViewClientCompat(webViewClient)
        view.webChromeClient = VkWebChromeClient(commentsViewModel)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(view, true)
    }

    private fun playEpisode(id: EpisodeId) {
        val intent = Screens.Player(id).createIntent(requireContext())
        startActivity(intent)
    }

    private fun playWeb(link: String, code: String) {
        infoViewModel.onWebPlayerClick()
        val intent = Screens.WebPlayer(link, code).createIntent(requireContext())
        startActivity(intent)
    }

    private fun showTorrentInfoDialog() {
        TorrentInfoDialogFragment().show(childFragmentManager, "torrents")
    }
}
