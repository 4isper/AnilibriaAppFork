package ru.radiationx.anilibria.ui.activities.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import ru.radiationx.anilibria.notifications.showUpdateAvailableNotification
import ru.radiationx.anilibria.navigation.AllMainTabs
import ru.radiationx.anilibria.navigation.Auth2FaCodeRoute
import ru.radiationx.anilibria.navigation.AuthMainRoute
import ru.radiationx.anilibria.navigation.AuthRoute
import ru.radiationx.anilibria.navigation.AuthSocialRoute
import ru.radiationx.anilibria.navigation.AuthVkRoute
import ru.radiationx.anilibria.navigation.CatalogRoute
import ru.radiationx.anilibria.navigation.CatalogTabRoute
import ru.radiationx.anilibria.navigation.DonationDetailRoute
import ru.radiationx.anilibria.navigation.DownloadsRoute
import ru.radiationx.anilibria.navigation.FavoritesTabRoute
import ru.radiationx.anilibria.navigation.FeedTabRoute
import ru.radiationx.anilibria.navigation.HistoryRoute
import ru.radiationx.anilibria.navigation.KodikTabRoute
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.navigation.MainNavigator
import ru.radiationx.anilibria.navigation.OtherTabRoute
import ru.radiationx.anilibria.navigation.TabRoute
import ru.radiationx.anilibria.navigation.ReleaseRoute
import ru.radiationx.anilibria.navigation.ScheduleRoute
import ru.radiationx.anilibria.navigation.SettingsRoute
import ru.radiationx.anilibria.navigation.StaticPageRoute
import ru.radiationx.anilibria.navigation.TeamsRoute
import ru.radiationx.anilibria.navigation.UpdateCheckerRoute
import ru.radiationx.anilibria.navigation.YoutubeTabRoute
import ru.radiationx.anilibria.navigation.isFullscreenRoute
import ru.radiationx.anilibria.navigation.rememberNavigationState
import ru.radiationx.anilibria.presentation.common.ILinkHandler
import ru.radiationx.anilibria.ui.activities.updatechecker.CheckerExtra
import ru.radiationx.anilibria.ui.activities.updatechecker.CheckerViewModel
import ru.radiationx.anilibria.ui.activities.updatechecker.UpdateCheckerRouteContent
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.auth.main.Auth2FaCodeRouteContent
import ru.radiationx.anilibria.ui.fragments.auth.main.AuthMainRouteContent
import ru.radiationx.anilibria.ui.fragments.auth.social.AuthSocialRouteContent
import ru.radiationx.anilibria.ui.fragments.auth.vk.AuthVkRouteContent
import ru.radiationx.anilibria.ui.fragments.configuring.ConfiguringScreen
import ru.radiationx.anilibria.ui.fragments.configuring.ConfiguringViewModel
import ru.radiationx.anilibria.ui.fragments.donation.detail.DonationDetailRouteContent
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsRouteContent
import ru.radiationx.anilibria.ui.fragments.favorites.FavoritesRouteContent
import ru.radiationx.anilibria.ui.fragments.feed.FeedRouteContent
import ru.radiationx.anilibria.ui.fragments.history.HistoryRouteContent
import ru.radiationx.anilibria.ui.fragments.kodik.KodikDetailRouteContent
import ru.radiationx.anilibria.ui.fragments.kodik.KodikRouteContent
import ru.radiationx.anilibria.ui.fragments.other.OtherRouteContent
import ru.radiationx.anilibria.ui.fragments.page.PageRouteContent
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseRouteContent
import ru.radiationx.anilibria.ui.fragments.schedule.ScheduleRouteContent
import ru.radiationx.anilibria.ui.fragments.search.CatalogRouteContent
import ru.radiationx.anilibria.ui.fragments.settings.SettingsRouteContent
import ru.radiationx.anilibria.ui.fragments.teams.TeamsRouteContent
import ru.radiationx.anilibria.ui.fragments.youtube.YoutubeRouteContent
import ru.radiationx.anilibria.ui.navigation.findActivity
import ru.radiationx.anilibria.ui.navigation.koinGet
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.anilibria.utils.dimensions.Dimensions
import ru.radiationx.anilibria.utils.dimensions.DimensionsProvider
import ru.radiationx.anilibria.utils.messages.SystemMessenger
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.common.ConfigScreenState
import ru.radiationx.data.repository.AuthRepository

@Composable
fun MainApp(
    pendingLink: String?,
    onLinkHandled: () -> Unit,
    pendingUpdates: Boolean,
    onUpdatesHandled: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalAppComposeColors.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val activity = remember(context) { context.findActivity() }

    val navigationState = rememberNavigationState()
    val navigator = remember(navigationState) { MainNavigator(navigationState) }

    val mainViewModel: MainViewModel = koinViewModel { parametersOf(navigator) }
    LaunchedEffect(mainViewModel) {
        mainViewModel.init()
    }
    val mainState by mainViewModel.state.collectAsStateWithLifecycle()

    val dimensionsProvider = koinGet<DimensionsProvider>()
    val systemInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val insetsLeft = systemInsets.getLeft(density, layoutDirection)
    val insetsTop = systemInsets.getTop(density)
    val insetsRight = systemInsets.getRight(density, layoutDirection)
    SideEffect {
        dimensionsProvider.update(Dimensions(left = insetsLeft, top = insetsTop, right = insetsRight))
    }

    val bottomBars = with(density) { systemInsets.getBottom(density).toDp() }
    val imeBottom = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val footerHeight = 48.dp + bottomBars

    val authState = mainState.authState
    val tabs = remember(authState) {
        if (authState == AuthState.AUTH) {
            AllMainTabs
        } else {
            AllMainTabs.filterNot { it.route == FavoritesTabRoute }
        }
    }
    LaunchedEffect(authState) {
        navigator.onAuthStateChanged(authState == AuthState.AUTH)
    }

    val offlineDownloadManager = koinGet<OfflineDownloadManager>()
    val offlineDownloads by offlineDownloadManager.downloads.collectAsStateWithLifecycle()
    val activeDownloadsCount = remember(offlineDownloads) {
        offlineDownloads.count { it.isActive }
    }
    val tabBadges = remember(activeDownloadsCount) {
        if (activeDownloadsCount > 0) {
            mapOf<TabRoute, Int>(OtherTabRoute to activeDownloadsCount)
        } else {
            emptyMap()
        }
    }

    val linkHandler = koinGet<ILinkHandler>()
    LaunchedEffect(mainState.mainLogicCompleted, pendingLink) {
        val link = pendingLink
        if (mainState.mainLogicCompleted && link != null) {
            linkHandler.handle(link, navigator)
            onLinkHandled()
        }
    }
    LaunchedEffect(mainState.mainLogicCompleted, pendingUpdates) {
        if (mainState.mainLogicCompleted && pendingUpdates) {
            navigator.navigate(UpdateCheckerRoute(force = false))
            onUpdatesHandled()
        }
    }

    val checkerViewModel: CheckerViewModel = koinViewModel {
        parametersOf(CheckerExtra(forceLoad = true))
    }
    LaunchedEffect(mainState.mainLogicCompleted) {
        if (mainState.mainLogicCompleted) {
            checkerViewModel.checkUpdate()
        }
    }
    LaunchedEffect(checkerViewModel) {
        checkerViewModel.state
            .mapNotNull { it.data }
            .collect { data ->
                if (data.hasUpdate) {
                    showUpdateAvailableNotification(context, data)
                }
            }
    }

    val scope = rememberCoroutineScope()
    val messenger = koinGet<SystemMessenger>()
    val authRepository = koinGet<AuthRepository>()
    var exitArmed by remember { mutableStateOf(false) }
    val showResetTab = remember { mutableStateOf(false) }

    fun handleBack() {
        val top = navigationState.currentRoute
        if (top is AuthMainRoute) {
            scope.launch {
                if (authRepository.getAuthState() != AuthState.AUTH) {
                    authRepository.setAuthSkipped(true)
                }
            }
            navigator.back()
            return
        }
        if (navigator.back()) return
        if (!exitArmed) {
            exitArmed = true
            messenger.showMessage("Нажмите кнопку назад снова, чтобы выйти из программы")
            scope.launch {
                delay(3000)
                exitArmed = false
            }
        } else {
            activity?.finish()
        }
    }

    val entryProvider = entryProvider<NavKey> {
        entry<FeedTabRoute> {
            FeedRouteContent(navigator = navigator, reselectEvents = navigator.reselectEvents)
        }
        entry<FavoritesTabRoute> {
            FavoritesRouteContent(navigator = navigator, reselectEvents = navigator.reselectEvents)
        }
        entry<CatalogTabRoute> {
            CatalogRouteContent(
                genre = null,
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<YoutubeTabRoute> {
            YoutubeRouteContent(reselectEvents = navigator.reselectEvents)
        }
        entry<KodikTabRoute> {
            KodikRouteContent(
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<KodikTitleRoute> { key ->
            KodikDetailRouteContent(
                route = key,
                navigator = navigator,
            )
        }
        entry<DownloadsRoute> {
            DownloadsRouteContent(navigator = navigator)
        }
        entry<OtherTabRoute> {
            OtherRouteContent(navigator = navigator)
        }
        entry<CatalogRoute> { key ->
            CatalogRouteContent(
                genre = key.genre,
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<ReleaseRoute> { key ->
            ReleaseRouteContent(
                route = key,
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<ScheduleRoute> { key ->
            ScheduleRouteContent(
                day = key.day,
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<HistoryRoute> { key ->
            HistoryRouteContent(
                importUri = key.importUri,
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<DonationDetailRoute> {
            DonationDetailRouteContent(navigator = navigator)
        }
        entry<TeamsRoute> { key ->
            TeamsRouteContent(
                queryArg = key.query,
                navigator = navigator,
                reselectEvents = navigator.reselectEvents,
            )
        }
        entry<StaticPageRoute> { key ->
            PageRouteContent(
                path = key.path,
                titleArg = key.title,
                navigator = navigator,
            )
        }
        entry<SettingsRoute> {
            SettingsRouteContent(
                onBackClick = { navigator.back() },
                onCheckUpdateClick = { navigator.navigate(UpdateCheckerRoute(force = true)) },
                onDownloadsClick = { navigator.navigate(DownloadsRoute) },
            )
        }
        entry<UpdateCheckerRoute> { key ->
            UpdateCheckerRouteContent(
                force = key.force,
                onBackClick = { navigator.back() },
            )
        }
        entry<AuthMainRoute> {
            AuthRouteInsetContainer {
                AuthMainRouteContent(navigator = navigator)
            }
        }
        entry<Auth2FaCodeRoute> { key ->
            AuthRouteInsetContainer {
                Auth2FaCodeRouteContent(route = key, navigator = navigator)
            }
        }
        entry<AuthSocialRoute> { key ->
            AuthRouteInsetContainer {
                AuthSocialRouteContent(route = key, navigator = navigator)
            }
        }
        entry<AuthVkRoute> { key ->
            AuthRouteInsetContainer {
                AuthVkRouteContent(route = key, navigator = navigator)
            }
        }
    }
    val entries = navigationState.toDecoratedEntries(entryProvider)

    // NavDisplay обрабатывает back только когда в стеке есть предыдущий экран;
    // на корне вкладки back (история вкладок / двойной back для выхода) берём на себя.
    BackHandler(
        enabled = !mainState.needConfig && navigationState.currentStack.size == 1,
    ) {
        handleBack()
    }

    val currentRoute = navigationState.currentRoute
    val fullscreen = currentRoute.isFullscreenRoute
    val contentBottomPadding = if (fullscreen) 0.dp else maxOf(footerHeight, imeBottom)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (mainState.needConfig) {
            ConfiguringOverlay(modifier = Modifier.fillMaxSize())
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = contentBottomPadding)
            ) {
                NavDisplay(
                    entries = entries,
                    onBack = { handleBack() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!fullscreen) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x11000000))
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .windowInsetsPadding(
                                systemInsets.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                )
                            )
                    ) {
                        BottomTabsBar(
                            tabs = tabs,
                            selectedRoute = navigationState.selectedTab,
                            tabBadges = tabBadges,
                            onTabClick = { tab ->
                                if (navigationState.selectedTab == tab.route) {
                                    navigator.onTabReselect(tab.route)
                                } else {
                                    navigator.selectTab(tab.route)
                                }
                            },
                            onTabLongClick = { tab ->
                                if (navigationState.selectedTab == tab.route &&
                                    navigationState.currentStack.size > 1
                                ) {
                                    showResetTab.value = true
                                }
                            },
                        )
                    }
                }
            }
        }

        if (showResetTab.value) {
            ResetTabSheetOverlay(
                onConfirm = {
                    showResetTab.value = false
                    navigator.resetCurrentTab()
                },
                onDismiss = { showResetTab.value = false },
            )
        }
    }
}

@Composable
private fun AuthRouteInsetContainer(content: @Composable () -> Unit) {
    val colors = LocalAppComposeColors.current
    val insets = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.ime)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .windowInsetsPadding(insets)
    ) {
        content()
    }
}

@Composable
private fun ConfiguringOverlay(modifier: Modifier = Modifier) {
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) {
        onDispose { owner.viewModelStore.clear() }
    }
    val colors = LocalAppComposeColors.current
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val configuringViewModel: ConfiguringViewModel = koinViewModel(
        viewModelStoreOwner = owner,
    )
    val state by configuringViewModel.state.collectAsStateWithLifecycle(
        initialValue = ConfigScreenState()
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .windowInsetsPadding(insets)
    ) {
        ConfiguringScreen(
            state = state,
            onRefreshClick = configuringViewModel::continueCheck,
            onSkipClick = configuringViewModel::skipCheck,
            onNextClick = configuringViewModel::nextCheck,
        )
    }
}

@Composable
private fun ResetTabSheetOverlay(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = colors.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Закрыть все экраны во вкладке?",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onConfirm) {
                        Text(
                            text = "Да",
                            color = colors.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Нет",
                            color = colors.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
