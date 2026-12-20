package ru.radiationx.anilibria.ui.fragments.feed

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.DonationCardItemState
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.anilibria.model.ScheduleItemState
import ru.radiationx.anilibria.model.YoutubeItemState
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.AppLoadErrorRow
import ru.radiationx.anilibria.ui.compose.AppLoadMoreRow
import ru.radiationx.anilibria.ui.compose.AppLoadingIndicator
import ru.radiationx.anilibria.ui.compose.AppPlaceholder
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.ReleaseCard
import ru.radiationx.anilibria.ui.compose.YoutubeCard
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.compose.rememberUrlImage
import ru.radiationx.shared_app.controllers.loaderpage.PageLoaderState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    state: FeedScreenState,
    listState: LazyListState,
    contentPadding: PaddingValues = PaddingValues(),
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSchedulesClick: () -> Unit,
    onScheduleItemClick: (ScheduleItemState, Int) -> Unit,
    onRandomClick: () -> Unit,
    onReleaseClick: (ReleaseItemState) -> Unit,
    onReleaseCopyClick: (ReleaseItemState) -> Unit,
    onReleaseShareClick: (ReleaseItemState) -> Unit,
    onReleaseShortcutClick: (ReleaseItemState) -> Unit,
    onYoutubeClick: (YoutubeItemState) -> Unit,
    onYoutubeCopyClick: (YoutubeItemState) -> Unit,
    onYoutubeShareClick: (YoutubeItemState) -> Unit,
    onWarningClick: (FeedAppWarning) -> Unit,
    onWarningCloseClick: (FeedAppWarning) -> Unit,
    onDonationClick: (DonationCardItemState) -> Unit,
    onDonationCloseClick: (DonationCardItemState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val data = state.data
    val feedData = data.data
    val pageItems = feedData?.feedItems.orEmpty()
    val schedule = feedData?.schedule
    var releaseDialog by remember { mutableStateOf<ReleaseItemState?>(null) }
    var youtubeDialog by remember { mutableStateOf<YoutubeItemState?>(null) }

    val hasData = pageItems.isNotEmpty() || schedule != null
    val showPlaceholder = !hasData && !data.emptyLoading && !data.initialState

    val background = colors.background
    val gradientTop = colors.surface
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(background)
                val gradientHeight = 240.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(gradientTop, background),
                        startY = 0f,
                        endY = gradientHeight,
                    ),
                    size = Size(width = size.width, height = minOf(gradientHeight, size.height)),
                )
            }
    ) {
        PullToRefreshBox(
            isRefreshing = data.refreshLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (feedData != null || data.error != null) {
                    state.warnings.forEachIndexed { index, warning ->
                        item(key = "warning_${warning.tag}_$index") {
                            WarningCard(
                                warning = warning,
                                onClick = { onWarningClick(warning) },
                                onClose = { onWarningCloseClick(warning) },
                            )
                        }
                    }
                }

                if (showPlaceholder) {
                    item(key = "placeholder") {
                        if (data.error != null) {
                            AppPlaceholder(
                                iconRes = R.drawable.ic_newspaper,
                                title = stringResource(R.string.placeholder_title_errordata_base),
                                description = stringResource(R.string.placeholder_desc_nodata_base),
                            )
                        } else {
                            AppPlaceholder(
                                iconRes = R.drawable.ic_newspaper,
                                title = stringResource(R.string.placeholder_title_nodata_base),
                                description = stringResource(R.string.placeholder_desc_nodata_search),
                            )
                        }
                    }
                }

                schedule?.let { scheduleState ->
                    item(key = "schedule_header") {
                        FeedSectionHeader(
                            title = scheduleState.title,
                            route = "Расписание",
                            hasBg = false,
                            onClick = onSchedulesClick,
                        )
                    }
                    item(key = "schedule_row") {
                        if (scheduleState.items.isEmpty()) {
                            Text(
                                text = "На этот день ничего нет",
                                color = colors.textSecondary,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                            )
                        } else {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                itemsIndexed(
                                    items = scheduleState.items,
                                    key = { index, item -> "${item.release.id}:$index" },
                                ) { index, item ->
                                    SchedulePosterCard(
                                        item = item,
                                        onClick = { onScheduleItemClick(item, index) },
                                        onLongClick = { releaseDialog = item.release },
                                    )
                                }
                            }
                        }
                    }
                }

                val donation = state.donationCardItemState
                if (donation != null && feedData != null) {
                    item(key = "donation") {
                        DonationInfoCard(
                            state = donation,
                            onClick = { onDonationClick(donation) },
                            onClose = { onDonationCloseClick(donation) },
                        )
                    }
                }

                if (pageItems.isNotEmpty()) {
                    item(key = "feed_header") {
                        FeedSectionHeader(
                            title = "Обновления",
                            route = null,
                            hasBg = true,
                            onClick = null,
                        )
                    }
                    item(key = "random") {
                        RandomReleaseRow(onClick = onRandomClick)
                    }
                    var lastType: String? = null
                    pageItems.forEachIndexed { index, feedItem ->
                        val release = feedItem.release
                        val youtube = feedItem.youtube
                        val type = if (release != null) "release" else "youtube"
                        if (lastType != null && lastType != type) {
                            item(key = "divider_$index") { FeedShadow() }
                        }
                        lastType = type
                        when {
                            release != null -> item(
                                key = "release_${feedItem.id}_$index",
                                contentType = "release",
                            ) {
                                ReleaseCard(
                                    release = release,
                                    onClick = { onReleaseClick(release) },
                                    onLongClick = { releaseDialog = release },
                                )
                            }

                            youtube != null -> item(
                                key = "youtube_${feedItem.id}_$index",
                                contentType = "youtube",
                            ) {
                                YoutubeCard(
                                    item = youtube,
                                    onClick = { onYoutubeClick(youtube) },
                                    onLongClick = { youtubeDialog = youtube },
                                )
                            }
                        }
                    }
                }

                if (data.hasMoreData) {
                    item(key = "footer") {
                        if (data.error != null) {
                            AppLoadErrorRow(onRetry = onLoadMore)
                        } else {
                            AppLoadMoreRow()
                            LaunchedEffect(pageItems.size) {
                                if (!data.moreLoading) {
                                    onLoadMore()
                                }
                            }
                        }
                    }
                }
            }
        }
        if (data.emptyLoading) {
            AppLoadingIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }

    releaseDialog?.let { item ->
        FeedReleaseSheet(
            item = item,
            onDismiss = { releaseDialog = null },
            onCopy = {
                onReleaseCopyClick(item)
                releaseDialog = null
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                onReleaseShareClick(item)
                releaseDialog = null
            },
            onShortcut = {
                onReleaseShortcutClick(item)
                releaseDialog = null
            },
        )
    }
    youtubeDialog?.let { item ->
        FeedYoutubeSheet(
            onDismiss = { youtubeDialog = null },
            onCopy = {
                onYoutubeCopyClick(item)
                youtubeDialog = null
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                onYoutubeShareClick(item)
                youtubeDialog = null
            },
        )
    }
}

@Composable
private fun FeedSectionHeader(
    title: String,
    route: String?,
    hasBg: Boolean,
    onClick: (() -> Unit)?,
) {
    val colors = LocalAppComposeColors.current
    val base = Modifier
        .fillMaxWidth()
        .background(if (hasBg) colors.surface else Color.Transparent)
    val clickableModifier = if (onClick != null) base.clickable(onClick = onClick) else base
    Row(
        modifier = clickableModifier.padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (route != null) {
                Text(
                    text = route,
                    color = colors.accent,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 4.dp),
                )
                val chevron = rememberDrawableBitmap(R.drawable.ic_chevron_right, sizeDp = 18)
                if (chevron != null) {
                    Image(
                        bitmap = chevron,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colors.accent),
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
private fun RandomReleaseRow(onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp),
            shape = RoundedCornerShape(4.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
        ) {
            Text(text = "Случайный релиз".uppercase(), fontSize = 14.sp)
        }
    }
}

@Composable
private fun DonationInfoCard(
    state: DonationCardItemState,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = state.title,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                )
                if (!state.subtitle.isNullOrEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.subtitle,
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                    )
                }
            }
            DonationIconsRow()
        }
        if (state.canClose) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(32.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = "Закрыть",
                    tint = LocalAppComposeColors.current.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DonationIconsRow() {
    val icons = listOf(
        Triple(R.drawable.ic_logo_boosty, Color(0xFFF15F2C), "Boosty"),
        Triple(R.drawable.ic_logo_patreon, Color(0xFFF96854), "Patreon"),
        Triple(R.drawable.ic_logo_yoomoney, Color(0xFF8B3FFD), "Yoomoney"),
        Triple(R.drawable.ic_logo_donationalerts, Color(0xFFF57D07), "DonationAlerts"),
    )
    Box(
        modifier = Modifier
            .width(104.dp)
            .height(32.dp)
    ) {
        icons.forEachIndexed { index, (resId, color, _) ->
            val icon = rememberDrawableBitmap(resId, sizeDp = 16)
            Box(
                modifier = Modifier
                    .offset(x = (index * 24).dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WarningCard(
    warning: FeedAppWarning,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val background = when (warning.type) {
        FeedAppWarningType.INFO -> Color(0xFF448AFF)
        FeedAppWarningType.WARNING -> Color(0xFFFF9800)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = warning.title,
            color = Color.White,
            fontSize = 16.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 64.dp, bottom = 12.dp),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp),
        ) {
            Icon(
                imageVector = AppIcons.Close,
                contentDescription = "Закрыть",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun FeedShadow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val lineColor = Color(0x11000000)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(lineColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(lineColor)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SchedulePosterCard(
    item: ScheduleItemState,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val image = rememberUrlImage(item.release.posterUrl)
    Box(
        modifier = Modifier
            .width(112.dp)
            .aspectRatio(1f / 1.456f)
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (item.isCompleted) {
            val check = rememberDrawableBitmap(R.drawable.ic_checkbox_marked_circle, sizeDp = 24)
            if (check != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Image(
                        bitmap = check,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorResource(R.color.alib_red)),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedReleaseSheet(
    item: ReleaseItemState,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShortcut: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        SheetAction(R.drawable.ic_baseline_content_copy_24, "Копировать ссылку", onCopy)
        SheetAction(R.drawable.ic_baseline_share_24, "Поделиться", onShare)
        SheetAction(R.drawable.ic_baseline_app_shortcut_24, "Добавить на главный экран", onShortcut)
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedYoutubeSheet(
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        SheetAction(R.drawable.ic_baseline_content_copy_24, "Копировать ссылку", onCopy)
        SheetAction(R.drawable.ic_baseline_share_24, "Поделиться", onShare)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SheetAction(iconRes: Int, title: String, onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = rememberDrawableBitmap(iconRes, sizeDp = 24)
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(text = title, color = colors.textPrimary, fontSize = 16.sp)
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun FeedScreenPreview() {
    AppComposeTheme {
        FeedScreen(
            state = FeedScreenState(
                data = PageLoaderState(
                    initialState = false,
                    emptyLoading = false,
                    refreshLoading = false,
                    moreLoading = false,
                    hasMoreData = false,
                    isFirstPage = true,
                    error = null,
                    data = FeedDataState(
                        feedItems = emptyList(),
                        schedule = null,
                    ),
                ),
                donationCardItemState = DonationCardItemState(
                    tag = "donation",
                    title = "Поддержать АниЛиберти",
                    subtitle = "Теперь все способы поддержки доступны в приложении",
                    canClose = true,
                ),
            ),
            listState = rememberLazyListState(),
            onRefresh = {},
            onLoadMore = {},
            onSchedulesClick = {},
            onScheduleItemClick = { _, _ -> },
            onRandomClick = {},
            onReleaseClick = {},
            onReleaseCopyClick = {},
            onReleaseShareClick = {},
            onReleaseShortcutClick = {},
            onYoutubeClick = {},
            onYoutubeCopyClick = {},
            onYoutubeShareClick = {},
            onWarningClick = {},
            onWarningCloseClick = {},
            onDonationClick = {},
            onDonationCloseClick = {},
        )
    }
}
