package ru.radiationx.anilibria.ui.fragments.schedule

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.anilibria.model.ScheduleItemState
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderScaffold
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.compose.rememberUrlImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ScheduleScreen(
    state: ScheduleScreenState,
    scrollEvent: Flow<ScheduleDayState>,
    onRefresh: () -> Unit,
    onBackClick: () -> Unit,
    onItemClick: (ScheduleItemState, Int) -> Unit,
    onCopyClick: (ReleaseItemState) -> Unit,
    onShareClick: (ReleaseItemState) -> Unit,
    onShortcutClick: (ReleaseItemState) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    headerState: CollapsingHeaderState = rememberCollapsingHeaderState(),
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    var dialogItem by remember { mutableStateOf<ScheduleItemState?>(null) }
    val currentDays by rememberUpdatedState(state.dayItems)
    val refreshState = rememberPullToRefreshState()

    LaunchedEffect(scrollEvent) {
        scrollEvent.collect { day ->
            val index = currentDays.indexOfFirst { it.title == day.title }
            if (index >= 0) {
                listState.scrollToItem(index * 2)
            }
        }
    }

    CollapsingHeaderScaffold(
        state = headerState,
        modifier = modifier.background(colors.surface),
        header = {
            AlibriaToolbar(
                title = stringResource(R.string.fragment_title_schedule),
                onBackClick = onBackClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface),
            )
        },
    ) { topPadding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            state = refreshState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refreshState,
                    isRefreshing = state.refreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topPadding.calculateTopPadding()),
                )
            },
        ) {
            LazyColumn(
                state = listState,
                contentPadding = topPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                state.dayItems.forEachIndexed { dayIndex, day ->
                    item(key = "day_header_$dayIndex") {
                        Text(
                            text = day.title,
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 8.dp),
                        )
                    }
                    item(key = "day_row_$dayIndex") {
                        if (day.items.isEmpty()) {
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
                                    items = day.items,
                                    key = { index, item -> "${item.release.id}:$index" },
                                ) { index, item ->
                                    ScheduleCard(
                                        item = item,
                                        onClick = { onItemClick(item, index) },
                                        onLongClick = { dialogItem = item },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    dialogItem?.let { item ->
        ScheduleActionsSheet(
            onDismiss = { dialogItem = null },
            onCopy = {
                onCopyClick(item.release)
                dialogItem = null
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                onShareClick(item.release)
                dialogItem = null
            },
            onShortcut = {
                onShortcutClick(item.release)
                dialogItem = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScheduleCard(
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
private fun ScheduleActionsSheet(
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
        SheetActionRow(R.drawable.ic_baseline_content_copy_24, "Копировать ссылку", onCopy)
        SheetActionRow(R.drawable.ic_baseline_share_24, "Поделиться", onShare)
        SheetActionRow(R.drawable.ic_baseline_app_shortcut_24, "Добавить на главный экран", onShortcut)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SheetActionRow(iconRes: Int, title: String, onClick: () -> Unit) {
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
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 16.sp,
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun ScheduleScreenPreview() {
    AppComposeTheme {
        ScheduleScreen(
            state = ScheduleScreenState(
                dayItems = listOf(
                    ScheduleDayState(title = "Понедельник (сегодня)", items = emptyList()),
                    ScheduleDayState(title = "Вторник", items = emptyList()),
                ),
            ),
            scrollEvent = emptyFlow(),
            onRefresh = {},
            onBackClick = {},
            onItemClick = { _, _ -> },
            onCopyClick = {},
            onShareClick = {},
            onShortcutClick = {},
            listState = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
        )
    }
}
