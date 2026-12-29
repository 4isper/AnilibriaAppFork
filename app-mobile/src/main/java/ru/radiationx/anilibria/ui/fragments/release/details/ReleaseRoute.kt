package ru.radiationx.anilibria.ui.fragments.release.details

import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.ui.activities.player.VideoPlayerActivity
import ru.radiationx.anilibria.ui.activities.WebPlayerActivity
import ru.radiationx.anilibria.ui.common.webpage.WebPageStateWebViewClient
import ru.radiationx.anilibria.ui.common.webpage.compositeWebViewClientOf
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsCss
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsViewModel
import ru.radiationx.anilibria.ui.fragments.comments.webview.VkWebChromeClient
import ru.radiationx.anilibria.ui.fragments.comments.webview.VkWebViewClient
import ru.radiationx.anilibria.ui.fragments.downloads.rememberNotificationPermissionRequest
import ru.radiationx.anilibria.ui.navigation.OnTabReselectEffect
import ru.radiationx.anilibria.ui.navigation.findActivity
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.di.MainClientQualifier
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.shared.ktx.android.setWebViewClientCompat
import ru.radiationx.shared_app.common.SystemUtils

@Composable
fun ReleaseRouteContent(
    route: ReleaseRoute,
    navigator: AppNavigator,
    reselectEvents: Flow<TabRoute>,
) {
    val context = LocalContext.current
    val systemUtils = koinGet<SystemUtils>()
    val shortcutHelper = koinGet<ShortcutHelper>()
    val appThemeController = koinGet<AppThemeController>()
    val extra = remember(route) {
        ReleaseExtra(
            id = route.id?.let(::ReleaseId),
            code = route.code?.let(::ReleaseCode),
            release = null,
        )
    }
    val viewModel = koinViewModel<ReleaseViewModel> { parametersOf(extra, navigator) }
    val infoViewModel = koinViewModel<ReleaseInfoViewModel> { parametersOf(extra, navigator) }
    val commentsViewModel = koinViewModel<VkCommentsViewModel> { parametersOf(extra, navigator) }

    val pagerState by viewModel.state.collectAsStateWithLifecycle()
    val infoState by infoViewModel.state.collectAsStateWithLifecycle()
    val kodikDownloadSheet by infoViewModel.kodikDownloadSheet.collectAsStateWithLifecycle()
    val batchDownloadSheet by infoViewModel.batchDownloadSheet.collectAsStateWithLifecycle()
    val preferences = koinGet<PreferencesHolder>()
    val downloadQualityMode by preferences.downloadQuality.collectAsStateWithLifecycle()
    val requestNotificationPermission = rememberNotificationPermissionRequest()
    val commentsState by commentsViewModel.state.collectAsStateWithLifecycle()

    val infoListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val pageRequests = remember { MutableSharedFlow<Int>(extraBufferCapacity = 1) }
    var currentPage by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<ExtendedWebView?>(null) }
    var webViewScrollPos by rememberSaveable { mutableIntStateOf(0) }
    val showTorrentInfo = remember { mutableStateOf(false) }

    val activity = remember(context) { context.findActivity() }
    val windowInsetsController = remember(activity) {
        activity?.window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    val defaultLightStatusBar = remember {
        windowInsetsController?.isAppearanceLightStatusBars ?: false
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    fun setupWebView(view: ExtendedWebView) {
        webView = view
        view.setJsLifeCycleListener(object : ExtendedWebView.JsLifeCycleListener {
            override fun onDomContentComplete(actions: ArrayList<String>?) {
            }

            override fun onPageComplete(actions: ArrayList<String>?) {
                view.syncWithJs {
                    view.scrollTo(0, webViewScrollPos)
                }
            }
        })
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

    val infoActions = remember(infoViewModel) {
        ReleaseInfoActions(
            onLinkClick = infoViewModel::onClickLink,
            onGenreClick = infoViewModel::openSearch,
            onFavClick = infoViewModel::onClickFav,
            onScheduleClick = infoViewModel::onScheduleClick,
            onDescriptionExpandClick = infoViewModel::onDescriptionExpandClick,
            onEpisodeClick = infoViewModel::onEpisodeClick,
            onEpisodeLongClick = infoViewModel::onLongClickEpisode,
            onEpisodeDownloadClick = { episodeState, quality ->
                requestNotificationPermission()
                infoViewModel.onEpisodeDownloadClick(episodeState, quality)
            },
            onEpisodeDownloadCancel = infoViewModel::onEpisodeDownloadCancel,
            onEpisodeDownloadRemove = infoViewModel::onEpisodeDownloadRemove,
            onEpisodeDownloadResume = infoViewModel::onEpisodeDownloadResume,
            onEpisodeDownloadQuickClick = { episodeState ->
                requestNotificationPermission()
                infoViewModel.onEpisodeDownloadQuickClick(episodeState)
            },
            onKodikDownloadClick = { episodeState ->
                requestNotificationPermission()
                infoViewModel.onKodikDownloadClick(episodeState)
            },
            onKodikDownloadDismiss = infoViewModel::onKodikDownloadDismiss,
            onKodikDownloadSelect = { option ->
                requestNotificationPermission()
                infoViewModel.onKodikDownloadSelect(option)
            },
            onBatchDownloadClick = { episodes ->
                requestNotificationPermission()
                infoViewModel.onBatchDownloadClick(episodes)
            },
            onBatchDownloadDismiss = infoViewModel::onBatchDownloadDismiss,
            onBatchDownloadSelect = { quality ->
                requestNotificationPermission()
                infoViewModel.onBatchDownloadSelect(quality)
            },
            onEpisodeTabClick = infoViewModel::onEpisodeTabClick,
            onTorrentCancelClick = infoViewModel::onCancelTorrentClick,
            onWatchWebClick = infoViewModel::onClickWatchWeb,
            onWatchAllClick = infoViewModel::onPlayAllClick,
            onContinueClick = infoViewModel::onClickContinue,
            onEpisodesMenuClick = { infoViewModel.onClickEpisodesMenu() },
            onDonateClick = { infoViewModel.onClickDonate() },
            onRemindCloseClick = infoViewModel::onRemindCloseClick,
            onCommentsClick = { infoViewModel.onCommentsClick() },
            onTorrentInfoClick = { showTorrentInfo.value = true },
            onOpenAuthClick = infoViewModel::openAuth,
            onCheckAllEpisodesClick = infoViewModel::onCheckAllEpisodesHistoryClick,
            onResetEpisodesHistoryClick = infoViewModel::onResetEpisodesHistoryClick,
            onMarkEpisodeUnviewedClick = infoViewModel::markEpisodeUnviewed,
            onMarkKodikEpisodeUnviewedClick = infoViewModel::markKodikEpisodeUnviewed,
            onTorrentActionClick = infoViewModel::onTorrentClick,
            onFileDonatePatreonClick = infoViewModel::onDialogPatreonClick,
            onFileDonateClick = infoViewModel::onDialogDonateClick,
            onFileDownloadClick = infoViewModel::downloadFile,
            unauthEvent = infoViewModel.showUnauthAction.observe(),
            fileDonateEvent = infoViewModel.showFileDonateAction.observe(),
            episodesMenuEvent = infoViewModel.showEpisodesMenuAction.observe(),
            episodeContextEvent = infoViewModel.showContextEpisodeAction.observe(),
            kodikEpisodeContextEvent = infoViewModel.showContextKodikEpisodeAction.observe(),
        )
    }
    val commentsActions = remember(commentsViewModel) {
        VkCommentsActions(
            onReloadPage = commentsViewModel::pageReload,
            onReloadData = commentsViewModel::refresh,
            onCloseVkBlocked = commentsViewModel::closeVkBlockedError,
            onCloseJsError = commentsViewModel::closeJsError,
            onWebViewCreated = { view -> setupWebView(view) },
            onWebViewDisposed = { webView = null },
        )
    }

    LaunchedEffect(viewModel) {
        launch {
            viewModel.shareAction.observe().collect { systemUtils.shareText(it) }
        }
        launch {
            viewModel.copyAction.observe().collect {
                systemUtils.copyToClipBoard(it)
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            }
        }
        launch {
            viewModel.shortcutAction.observe().collect { shortcutHelper.addShortcut(it) }
        }
    }
    LaunchedEffect(infoViewModel) {
        launch {
            infoViewModel.playWebAction.observe().collect {
                infoViewModel.onWebPlayerClick()
                context.startActivity(WebPlayerActivity.newIntent(context, it.link, it.code))
            }
        }
        launch {
            infoViewModel.playEpisodeAction.observe().collect {
                context.startActivity(VideoPlayerActivity.newIntent(context, it.id))
            }
        }
        launch {
            infoViewModel.kodikPlayAction.observe().collect {
                context.startActivity(VideoPlayerActivity.newIntent(context, it))
            }
        }
        launch {
            infoViewModel.openDownloadedFileAction.observe().collect {
                systemUtils.openLocalFile(it)
            }
        }
        launch {
            infoViewModel.shareDownloadedFileAction.observe().collect {
                systemUtils.shareLocalFile(it)
            }
        }
    }
    LaunchedEffect(commentsViewModel) {
        commentsViewModel.reloadEvent.collect {
            webView?.reload()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (currentPage == 1) commentsViewModel.setVisibleToUser(true)
                }

                Lifecycle.Event.ON_PAUSE -> commentsViewModel.setVisibleToUser(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            commentsViewModel.setVisibleToUser(false)
            windowInsetsController?.isAppearanceLightStatusBars = defaultLightStatusBar
            webView?.let { view ->
                webViewScrollPos = view.scrollY
                view.setJsLifeCycleListener(null)
                view.setWebViewClientCompat(null)
                view.webChromeClient = android.webkit.WebChromeClient()
                view.endWork()
            }
            webView = null
        }
    }

    OnTabReselectEffect(reselectEvents) {
        if (currentPage == 1) {
            webView?.scrollTo(0, 0)
        } else {
            scope.launch { infoListState.scrollToItem(0) }
        }
    }

    BackHandler(enabled = currentPage == 1) {
        pageRequests.tryEmit(0)
    }

    ReleaseScreen(
        pagerState = pagerState,
        infoState = infoState,
        kodikDownloadSheet = kodikDownloadSheet,
        batchDownloadSheet = batchDownloadSheet,
        downloadQualityMode = downloadQualityMode,
        commentsState = commentsState,
        infoActions = infoActions,
        commentsActions = commentsActions,
        infoListState = infoListState,
        defaultLightStatusBar = defaultLightStatusBar,
        isFragmentHidden = false,
        openCommentsEvent = viewModel.openCommentsAction,
        pageRequests = pageRequests,
        onPageSelected = { page ->
            currentPage = page
            if (page == 1) {
                viewModel.onCommentsSwipe()
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    commentsViewModel.setVisibleToUser(true)
                }
            } else {
                commentsViewModel.setVisibleToUser(false)
            }
        },
        onBackClick = viewModel::onBackPressed,
        onCopyLinkClick = viewModel::onCopyLinkClick,
        onShareClick = viewModel::onShareClick,
        onShortcutAddClick = viewModel::onShortcutAddClick,
        onStatusBarLightChange = { light ->
            windowInsetsController?.isAppearanceLightStatusBars = light
        },
        onPosterLoaded = {},
    )

    if (showTorrentInfo.value) {
        Dialog(
            onDismissRequest = { showTorrentInfo.value = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            TorrentInfoDialog(
                onSearch = {
                    systemUtils.externalLink(
                        "https://play.google.com/store/search?q=torrent&c=apps"
                    )
                },
                onDismiss = { showTorrentInfo.value = false },
            )
        }
    }
}
