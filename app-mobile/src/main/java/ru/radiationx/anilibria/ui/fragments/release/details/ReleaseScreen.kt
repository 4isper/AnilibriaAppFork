package ru.radiationx.anilibria.ui.fragments.release.details

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.adapters.release.detail.EpisodeControlPlace
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheetState
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.anilibria.ui.compose.rememberScreenInsetsPadding
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsPage
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsScreenState
import ru.radiationx.anilibria.ui.widgets.ExtendedWebView
import ru.radiationx.anilibria.utils.ToolbarHelper
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.shared_app.imageloader.loadImageBitmap

/**
 * Колбэки инфо-страницы релиза (ReleaseInfoScreen) — собираются во фрагменте
 * из ReleaseInfoViewModel.
 */
class ReleaseInfoActions(
    val onLinkClick: (String) -> Unit,
    val onGenreClick: (String, String) -> Unit,
    val onFavClick: () -> Unit,
    val onScheduleClick: (Int) -> Unit,
    val onDescriptionExpandClick: () -> Unit,
    val onEpisodeClick: (ReleaseEpisodeItemState, PlayerQuality?) -> Unit,
    val onEpisodeLongClick: (ReleaseEpisodeItemState) -> Unit,
    val onEpisodeDownloadClick: (ReleaseEpisodeItemState, PlayerQuality) -> Unit,
    val onEpisodeDownloadCancel: (ReleaseEpisodeItemState) -> Unit,
    val onEpisodeDownloadRemove: (ReleaseEpisodeItemState) -> Unit,
    val onEpisodeDownloadResume: (ReleaseEpisodeItemState) -> Unit,
    val onEpisodeDownloadQuickClick: (ReleaseEpisodeItemState) -> Unit,
    val onKodikDownloadClick: (ReleaseEpisodeItemState) -> Unit,
    val onKodikDownloadDismiss: () -> Unit,
    val onKodikDownloadSelect: (KodikDownloadOption) -> Unit,
    val onBatchDownloadClick: (List<ReleaseEpisodeItemState>) -> Unit,
    val onBatchDownloadDismiss: () -> Unit,
    val onBatchDownloadSelect: (PlayerQuality) -> Unit,
    val onEpisodeTabClick: (String) -> Unit,
    val onTorrentCancelClick: (TorrentId) -> Unit,
    val onWatchWebClick: () -> Unit,
    val onWatchAllClick: (EpisodeControlPlace) -> Unit,
    val onContinueClick: (EpisodeControlPlace) -> Unit,
    val onEpisodesMenuClick: () -> Unit,
    val onDonateClick: () -> Unit,
    val onRemindCloseClick: () -> Unit,
    val onCommentsClick: () -> Unit,
    val onTorrentInfoClick: () -> Unit,
    val onOpenAuthClick: () -> Unit,
    val onCheckAllEpisodesClick: () -> Unit,
    val onResetEpisodesHistoryClick: () -> Unit,
    val onMarkEpisodeUnviewedClick: (Episode) -> Unit,
    val onMarkKodikEpisodeUnviewedClick: (EpisodeId) -> Unit,
    val onTorrentActionClick: (TorrentId, TorrentAction) -> Unit,
    val onFileDonatePatreonClick: () -> Unit,
    val onFileDonateClick: () -> Unit,
    val onFileDownloadClick: (String) -> Unit,
    val unauthEvent: Flow<Unit>,
    val fileDonateEvent: Flow<String>,
    val episodesMenuEvent: Flow<Unit>,
    val episodeContextEvent: Flow<Episode>,
    val kodikEpisodeContextEvent: Flow<EpisodeId>,
)

/**
 * Колбэки страницы комментариев (VkCommentsPage) — WebView-часть живёт во фрагменте.
 */
class VkCommentsActions(
    val onReloadPage: () -> Unit,
    val onReloadData: () -> Unit,
    val onCloseVkBlocked: () -> Unit,
    val onCloseJsError: () -> Unit,
    val onWebViewCreated: (ExtendedWebView) -> Unit,
    val onWebViewDisposed: () -> Unit,
)

/**
 * Оболочка экрана релиза: сворачивающийся постер-хедер + закреплённый прозрачный
 * тулбар (замена CoordinatorLayout/CollapsingToolbarLayout и ViewPager) и две
 * страницы pager'а — информация и комментарии.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReleaseScreen(
    pagerState: ReleasePagerState,
    infoState: ReleaseDetailScreenState,
    kodikDownloadSheet: KodikDownloadSheetState?,
    batchDownloadSheet: BatchDownloadSheetState?,
    downloadQualityMode: DownloadQualityMode,
    commentsState: VkCommentsScreenState,
    infoActions: ReleaseInfoActions,
    commentsActions: VkCommentsActions,
    infoListState: LazyListState,
    defaultLightStatusBar: Boolean,
    isFragmentHidden: Boolean,
    openCommentsEvent: Flow<Unit>,
    pageRequests: Flow<Int>,
    onPageSelected: (Int) -> Unit,
    onBackClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    onShareClick: () -> Unit,
    onShortcutAddClick: () -> Unit,
    onStatusBarLightChange: (Boolean) -> Unit,
    onPosterLoaded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insets = rememberScreenInsetsPadding()
    val topInset = insets.calculateTopPadding()
    val startInset = insets.calculateStartPadding(layoutDirection)
    val endInset = insets.calculateEndPadding(layoutDirection)
    val toolbarHeight = topInset + 56.dp

    val screenWidthPx = context.resources.displayMetrics.widthPixels
    val screenHeightPx = context.resources.displayMetrics.heightPixels
    val headerHeightPx = remember(configuration, screenWidthPx, screenHeightPx) {
        minOf(screenWidthPx * 1.456f, screenHeightPx * 0.75f)
    }
    val headerHeight = with(density) { headerHeightPx.toDp() }
    val scrimTriggerPx = remember(density) { with(density) { 96.dp.toPx() } }

    val pager = rememberPagerState(pageCount = { 2 })

    val isScrim by remember(infoListState, pager, headerHeightPx, scrimTriggerPx) {
        derivedStateOf {
            when {
                pager.currentPage != 0 -> true
                infoListState.firstVisibleItemIndex > 0 -> true
                else -> headerHeightPx - infoListState.firstVisibleItemScrollOffset <= scrimTriggerPx
            }
        }
    }

    val posterUrl = pagerState.poster
    var posterBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var posterLoading by remember { mutableStateOf(false) }
    var posterDark by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(posterUrl) {
        posterBitmap = null
        posterDark = null
        if (posterUrl.isNullOrEmpty()) {
            posterLoading = false
            onPosterLoaded()
            return@LaunchedEffect
        }
        posterLoading = true
        try {
            val bitmap = context.loadImageBitmap(posterUrl)
            if (bitmap != null) {
                posterBitmap = bitmap.asImageBitmap()
                posterDark = ToolbarHelper.isDarkImage(bitmap)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ignore image load errors, header stays with placeholder background
        } finally {
            posterLoading = false
        }
        onPosterLoaded()
    }

    LaunchedEffect(openCommentsEvent) {
        openCommentsEvent.collect {
            if (pager.currentPage != 1) {
                pager.scrollToPage(1)
            }
        }
    }
    LaunchedEffect(pageRequests) {
        pageRequests.collect { page ->
            if (page in 0 until pager.pageCount && pager.currentPage != page) {
                pager.scrollToPage(page)
            }
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }
            .distinctUntilChanged()
            .collect { onPageSelected(it) }
    }

    val useDefaultStyle = isFragmentHidden || isScrim || posterDark == null
    val iconTint = when {
        useDefaultStyle -> colors.textPrimary
        posterDark == true -> Color.White
        else -> Color.Black
    }
    val lightStatusBar = if (useDefaultStyle) defaultLightStatusBar else posterDark == false
    SideEffect { onStatusBarLightChange(lightStatusBar) }

    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            if (page == 0) {
                ReleaseInfoScreen(
                    screenState = infoState,
                    listState = infoListState,
                    header = {
                        ReleasePosterHeader(
                            bitmap = posterBitmap,
                            loading = posterLoading,
                            height = headerHeight,
                            showBottomShadow = !useDefaultStyle,
                            listState = infoListState,
                        )
                    },
                    onLinkClick = infoActions.onLinkClick,
                    onGenreClick = infoActions.onGenreClick,
                    onFavClick = infoActions.onFavClick,
                    onScheduleClick = infoActions.onScheduleClick,
                    onDescriptionExpandClick = infoActions.onDescriptionExpandClick,
                    onEpisodeClick = infoActions.onEpisodeClick,
                    onEpisodeLongClick = infoActions.onEpisodeLongClick,
                    onEpisodeDownloadClick = infoActions.onEpisodeDownloadClick,
                    onEpisodeDownloadCancel = infoActions.onEpisodeDownloadCancel,
                    onEpisodeDownloadRemove = infoActions.onEpisodeDownloadRemove,
                    onEpisodeDownloadResume = infoActions.onEpisodeDownloadResume,
                    onEpisodeDownloadQuickClick = infoActions.onEpisodeDownloadQuickClick,
                    downloadQualityMode = downloadQualityMode,
                    kodikDownloadSheet = kodikDownloadSheet,
                    onKodikDownloadClick = infoActions.onKodikDownloadClick,
                    onKodikDownloadDismiss = infoActions.onKodikDownloadDismiss,
                    onKodikDownloadSelect = infoActions.onKodikDownloadSelect,
                    batchDownloadSheet = batchDownloadSheet,
                    onBatchDownloadClick = infoActions.onBatchDownloadClick,
                    onBatchDownloadDismiss = infoActions.onBatchDownloadDismiss,
                    onBatchDownloadSelect = infoActions.onBatchDownloadSelect,
                    onEpisodeTabClick = infoActions.onEpisodeTabClick,
                    onTorrentCancelClick = infoActions.onTorrentCancelClick,
                    onWatchWebClick = infoActions.onWatchWebClick,
                    onWatchAllClick = infoActions.onWatchAllClick,
                    onContinueClick = infoActions.onContinueClick,
                    onEpisodesMenuClick = infoActions.onEpisodesMenuClick,
                    onDonateClick = infoActions.onDonateClick,
                    onRemindCloseClick = infoActions.onRemindCloseClick,
                    onCommentsClick = infoActions.onCommentsClick,
                    onTorrentInfoClick = infoActions.onTorrentInfoClick,
                    onOpenAuthClick = infoActions.onOpenAuthClick,
                    onCheckAllEpisodesClick = infoActions.onCheckAllEpisodesClick,
                    onResetEpisodesHistoryClick = infoActions.onResetEpisodesHistoryClick,
                    onMarkEpisodeUnviewedClick = infoActions.onMarkEpisodeUnviewedClick,
                    onMarkKodikEpisodeUnviewedClick = infoActions.onMarkKodikEpisodeUnviewedClick,
                    onTorrentActionClick = infoActions.onTorrentActionClick,
                    onFileDonatePatreonClick = infoActions.onFileDonatePatreonClick,
                    onFileDonateClick = infoActions.onFileDonateClick,
                    onFileDownloadClick = infoActions.onFileDownloadClick,
                    unauthEvent = infoActions.unauthEvent,
                    fileDonateEvent = infoActions.fileDonateEvent,
                    episodesMenuEvent = infoActions.episodesMenuEvent,
                    episodeContextEvent = infoActions.episodeContextEvent,
                    kodikEpisodeContextEvent = infoActions.kodikEpisodeContextEvent,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surface)
                ) {
                    VkCommentsPage(
                        state = commentsState,
                        onReloadPage = commentsActions.onReloadPage,
                        onReloadData = commentsActions.onReloadData,
                        onCloseVkBlocked = commentsActions.onCloseVkBlocked,
                        onCloseJsError = commentsActions.onCloseJsError,
                        onWebViewCreated = commentsActions.onWebViewCreated,
                        onWebViewDisposed = commentsActions.onWebViewDisposed,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = toolbarHeight),
                    )
                }
            }
        }

        if (pagerState.loading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.TopCenter),
                color = colors.accent,
                trackColor = Color.Transparent,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isScrim) colors.surface else Color.Transparent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = startInset, end = endInset, top = topInset)
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.semantics { contentDescription = "Назад" },
                    ) {
                        Icon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    if (useDefaultStyle) {
                        Text(
                            text = pagerState.title ?: stringResource(R.string.fragment_title_release),
                            color = colors.textPrimary,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp, end = 8.dp)
                                .basicMarquee(iterations = 3),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.semantics { contentDescription = "Меню" },
                        ) {
                            Icon(
                                imageVector = AppIcons.MoreVert,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = colors.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Копировать ссылку") },
                                onClick = {
                                    menuExpanded = false
                                    onCopyLinkClick()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Поделиться") },
                                onClick = {
                                    menuExpanded = false
                                    onShareClick()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Добавить на главный экран") },
                                onClick = {
                                    menuExpanded = false
                                    onShortcutAddClick()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleasePosterHeader(
    bitmap: ImageBitmap?,
    loading: Boolean,
    height: Dp,
    showBottomShadow: Boolean,
    listState: LazyListState,
) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(colors.imageBackground)
            .clipToBounds()
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = if (listState.firstVisibleItemIndex == 0) {
                            listState.firstVisibleItemScrollOffset * 0.5f
                        } else {
                            0f
                        }
                    },
            )
        }
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center),
                color = colors.accent,
                strokeWidth = 3.dp,
            )
        }
        if (showBottomShadow) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0x44000000))
                        )
                    )
            )
        }
    }
}
