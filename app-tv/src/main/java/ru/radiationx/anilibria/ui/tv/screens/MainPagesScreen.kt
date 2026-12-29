package ru.radiationx.anilibria.ui.tv.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import ru.radiationx.anilibria.common.BaseCardsViewModel
import ru.radiationx.anilibria.screen.main.MainFavoritesViewModel
import ru.radiationx.anilibria.screen.main.MainFeedViewModel
import ru.radiationx.anilibria.screen.main.MainScheduleViewModel
import ru.radiationx.anilibria.screen.main.MainViewModel
import ru.radiationx.anilibria.screen.main.MainYouTubeViewModel
import ru.radiationx.anilibria.screen.mainpages.MainPagesViewModel
import ru.radiationx.anilibria.screen.profile.ProfileViewModel
import ru.radiationx.anilibria.screen.watching.WatchingContinueViewModel
import ru.radiationx.anilibria.screen.watching.WatchingFavoritesViewModel
import ru.radiationx.anilibria.screen.watching.WatchingHistoryViewModel
import ru.radiationx.anilibria.screen.watching.WatchingRecommendsViewModel
import ru.radiationx.anilibria.screen.watching.WatchingViewModel
import ru.radiationx.anilibria.ui.tv.LocalGuidedRouter
import ru.radiationx.anilibria.ui.tv.LocalTvBackground
import ru.radiationx.anilibria.ui.tv.ObserveLifecycle
import ru.radiationx.anilibria.ui.tv.RequestFocusOnResume
import ru.radiationx.anilibria.ui.tv.TvButton
import ru.radiationx.anilibria.ui.tv.TvColors
import ru.radiationx.anilibria.ui.tv.TvIcons
import ru.radiationx.anilibria.ui.tv.TvIconButton
import ru.radiationx.anilibria.ui.tv.TvLogo
import ru.radiationx.anilibria.ui.tv.TvRowsList
import ru.radiationx.anilibria.ui.tv.TvSearchOrb
import ru.radiationx.anilibria.ui.tv.rememberUrlImage

@Composable
fun MainPagesScreenContent() {
    val viewModel: MainPagesViewModel = koinViewModel()
    ObserveLifecycle(viewModel)

    val background = LocalTvBackground.current
    val pages = viewModel.pages
    val selectedPage by viewModel.selectedPage.collectAsStateWithLifecycle()
    val hasUpdates by viewModel.hasUpdatesData.collectAsStateWithLifecycle()

    var headersVisible by rememberSaveable { mutableStateOf(true) }
    val tabRequesters = remember { pages.map { FocusRequester() } }


    BackHandler(enabled = !headersVisible) {
        headersVisible = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (headersVisible) {
                Column(
                    modifier = Modifier
                        .width(266.dp)
                        .fillMaxHeight()
                        .padding(start = 16.dp, top = 16.dp, bottom = 16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x33000000))
                        .padding(horizontal = 40.dp, vertical = 24.dp),
                ) {
                    Spacer(Modifier.height(138.dp))
                    pages.forEachIndexed { index, page ->
                        SidebarTab(
                            title = page.title,
                            selected = page == selectedPage,
                            focusRequester = tabRequesters[index],
                            onClick = {
                                viewModel.onPageSelected(page)
                                headersVisible = false
                            },
                        )
                        if (headersVisible && page == selectedPage) {
                            RequestFocusOnResume(tabRequesters[index])
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val contentStartPadding = if (headersVisible) 16.dp else 48.dp
                when (selectedPage) {
                    MainPagesViewModel.Page.MAIN -> MainPage(
                        showTitles = !headersVisible,
                        autoFocus = !headersVisible,
                        contentStartPadding = contentStartPadding,
                        onContentFocused = { headersVisible = false },
                    )

                    MainPagesViewModel.Page.MY -> WatchingPage(
                        showTitles = !headersVisible,
                        autoFocus = !headersVisible,
                        contentStartPadding = contentStartPadding,
                        onContentFocused = { headersVisible = false },
                    )

                    MainPagesViewModel.Page.PROFILE -> ProfilePage(
                        autoFocus = !headersVisible,
                    )
                }
            }
        }

        // Заголовок BrowseTitleView: орб слева поверх сайдбара, кнопки «Каталог»/«Обновление»
        // и плашка/название страницы справа.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .padding(horizontal = 56.dp)
                .align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvSearchOrb(onClick = viewModel::onSearchClick)
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasUpdates) {
                    TvButton(
                        text = "Обновление",
                        icon = TvIcons.AlertCircle,
                        outlined = true,
                        onClick = viewModel::onAppUpdateClick,
                        fontSize = 13,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                TvButton(
                    text = "Каталог",
                    outlined = true,
                    onClick = viewModel::onCatalogClick,
                    fontSize = 13,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (headersVisible) {
                Spacer(Modifier.width(16.dp))
                TvLogo(size = 60.dp)
            } else {
                Spacer(Modifier.width(30.dp))
                Text(
                    text = selectedPage.title,
                    color = TvColors.textDefault,
                    fontSize = 44.sp,
                    maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun SidebarTab(
    title: String,
    selected: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) Color(0x33FFFFFF) else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .focusRequester(focusRequester)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = title,
            color = if (selected || focused) TvColors.textDefault else TvColors.textSecond,
            fontSize = 22.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun MainPage(
    showTitles: Boolean,
    autoFocus: Boolean,
    contentStartPadding: androidx.compose.ui.unit.Dp,
    onContentFocused: () -> Unit,
) {
    val background = LocalTvBackground.current
    val mainViewModel: MainViewModel = koinViewModel()
    val feedViewModel: MainFeedViewModel = koinViewModel()
    val scheduleViewModel: MainScheduleViewModel = koinViewModel()
    val favoritesViewModel: MainFavoritesViewModel = koinViewModel()
    val youtubeViewModel: MainYouTubeViewModel = koinViewModel()
    ObserveLifecycle(
        mainViewModel,
        feedViewModel,
        scheduleViewModel,
        favoritesViewModel,
        youtubeViewModel,
    )
    val rowIds by mainViewModel.rowListData.collectAsStateWithLifecycle()
    val rows = remember(
        rowIds,
        feedViewModel,
        scheduleViewModel,
        favoritesViewModel,
        youtubeViewModel,
    ) {
        rowIds.mapNotNull { id ->
            val viewModel: BaseCardsViewModel? = when (id) {
                MainViewModel.FEED_ROW_ID -> feedViewModel
                MainViewModel.SCHEDULE_ROW_ID -> scheduleViewModel
                MainViewModel.FAVORITE_ROW_ID -> favoritesViewModel
                MainViewModel.YOUTUBE_ROW_ID -> youtubeViewModel
                else -> null
            }
            viewModel?.let { id to it }
        }
    }
    TvRowsList(
        rows = rows,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (showTitles) 130.dp else 161.dp),
        showTitles = showTitles,
        autoFocus = autoFocus,
        contentStartPadding = contentStartPadding,
        onCardFocused = {
            background.applyCard(it)
            onContentFocused()
        },
        onFirstCardSelected = { background.applyCard(it) },
    )
}

@Composable
private fun WatchingPage(
    showTitles: Boolean,
    autoFocus: Boolean,
    contentStartPadding: androidx.compose.ui.unit.Dp,
    onContentFocused: () -> Unit,
) {
    val background = LocalTvBackground.current
    val watchingViewModel: WatchingViewModel = koinViewModel()
    val continueViewModel: WatchingContinueViewModel = koinViewModel()
    val historyViewModel: WatchingHistoryViewModel = koinViewModel()
    val favoritesViewModel: WatchingFavoritesViewModel = koinViewModel()
    val recommendsViewModel: WatchingRecommendsViewModel = koinViewModel()
    ObserveLifecycle(
        watchingViewModel,
        continueViewModel,
        historyViewModel,
        favoritesViewModel,
        recommendsViewModel,
    )
    val rowIds by watchingViewModel.rowListData.collectAsStateWithLifecycle()
    val rows = remember(
        rowIds,
        continueViewModel,
        historyViewModel,
        favoritesViewModel,
        recommendsViewModel,
    ) {
        rowIds.mapNotNull { id ->
            val viewModel: BaseCardsViewModel? = when (id) {
                WatchingViewModel.CONTINUE_ROW_ID -> continueViewModel
                WatchingViewModel.HISTORY_ROW_ID -> historyViewModel
                WatchingViewModel.FAVORITES_ROW_ID -> favoritesViewModel
                WatchingViewModel.RECOMMENDS_ROW_ID -> recommendsViewModel
                else -> null
            }
            viewModel?.let { id to it }
        }
    }
    TvRowsList(
        rows = rows,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (showTitles) 130.dp else 161.dp),
        showTitles = showTitles,
        autoFocus = autoFocus,
        contentStartPadding = contentStartPadding,
        onCardFocused = {
            background.applyCard(it)
            onContentFocused()
        },
        onFirstCardSelected = { background.applyCard(it) },
    )
}

@Composable
private fun ProfilePage(autoFocus: Boolean) {
    val background = LocalTvBackground.current
    val viewModel: ProfileViewModel = koinViewModel()
    ObserveLifecycle(viewModel)
    val profile by viewModel.profileData.collectAsStateWithLifecycle()
    val avatar = rememberUrlImage(profile?.avatarUrl)
    val buttonFocus = remember { FocusRequester() }
    val guidedStack = LocalGuidedRouter.current.stack
    var wasGuidedOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        background.clearGradient()
    }
    RequestFocusOnResume(buttonFocus, enabled = autoFocus)
    LaunchedEffect(guidedStack.size) {
        if (guidedStack.isNotEmpty()) {
            wasGuidedOpen = true
        } else if (wasGuidedOpen) {
            wasGuidedOpen = false
            delay(60)
            buttonFocus.requestFocus()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (profile != null) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(TvColors.cardBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatar != null) {
                        androidx.compose.foundation.Image(
                            bitmap = avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TvLogo(size = 64.dp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = profile?.nick.orEmpty(),
                    color = TvColors.textDefault,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(32.dp))
                TvButton(
                    text = "Выйти",
                    onClick = viewModel::onSignOutClick,
                    primary = true,
                    focusRequester = buttonFocus,
                    modifier = Modifier.width(200.dp),
                    fontSize = 14,
                    cornerRadius = 4.dp,
                    focusScale = 1.04f,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                TvButton(
                    text = "Авторизоваться",
                    onClick = viewModel::onSignInClick,
                    primary = true,
                    focusRequester = buttonFocus,
                    modifier = Modifier.width(200.dp),
                    fontSize = 14,
                    cornerRadius = 4.dp,
                    focusScale = 1.04f,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
