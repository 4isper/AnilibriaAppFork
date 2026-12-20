package ru.radiationx.anilibria.ui.fragments.youtube

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.YoutubeItemState
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderScaffold
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.AppLoadErrorRow
import ru.radiationx.anilibria.ui.compose.AppLoadMoreRow
import ru.radiationx.anilibria.ui.compose.AppLoadingIndicator
import ru.radiationx.anilibria.ui.compose.AppPlaceholder
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.YoutubeCard
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.compose.rememberUrlImage
import ru.radiationx.shared_app.controllers.loaderpage.PageLoaderState
import ru.radiationx.shared_app.imageloader.loadImageBitmap

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun YoutubeScreen(
    state: YoutubeScreenState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onItemClick: (YoutubeItemState) -> Unit,
    onCopyClick: (YoutubeItemState) -> Unit,
    onShareClick: (YoutubeItemState) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    headerState: CollapsingHeaderState = rememberCollapsingHeaderState(),
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val data = state.data
    val items = data.data.orEmpty()
    var dialogItem by remember { mutableStateOf<YoutubeItemState?>(null) }

    val showPlaceholder = items.isEmpty() && !data.emptyLoading && !data.initialState
    val refreshState = rememberPullToRefreshState()

    CollapsingHeaderScaffold(
        state = headerState,
        modifier = modifier.background(colors.surface),
        header = {
            AlibriaToolbar(
                title = stringResource(R.string.fragment_title_youtube),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface),
            )
        },
    ) { topPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            PullToRefreshBox(
                isRefreshing = data.refreshLoading,
                onRefresh = onRefresh,
                state = refreshState,
                modifier = Modifier.fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = refreshState,
                        isRefreshing = data.refreshLoading,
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
                    if (showPlaceholder) {
                        item(key = "placeholder") {
                            if (data.error != null) {
                                AppPlaceholder(
                                    iconRes = R.drawable.ic_youtube,
                                    title = stringResource(R.string.placeholder_title_errordata_base),
                                    description = stringResource(R.string.placeholder_desc_nodata_base),
                                )
                            } else {
                                AppPlaceholder(
                                    iconRes = R.drawable.ic_youtube,
                                    title = stringResource(R.string.placeholder_title_nodata_base),
                                    description = stringResource(R.string.placeholder_desc_nodata_base),
                                )
                            }
                        }
                    }
                    itemsIndexed(
                        items = items,
                        key = { index, item -> "${item.id}:$index" },
                    ) { _, item ->
                        YoutubeCard(
                            item = item,
                            onClick = { onItemClick(item) },
                            onLongClick = { dialogItem = item },
                        )
                    }
                    if (data.hasMoreData) {
                        item(key = "footer") {
                            if (data.error != null) {
                                AppLoadErrorRow(onRetry = onLoadMore)
                            } else {
                                AppLoadMoreRow()
                                LaunchedEffect(items.size) {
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
    }

    dialogItem?.let { item ->
        YoutubeActionsSheet(
            onDismiss = { dialogItem = null },
            onCopy = {
                onCopyClick(item)
                dialogItem = null
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                onShareClick(item)
                dialogItem = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YoutubeActionsSheet(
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
        SheetActionRow(
            iconRes = R.drawable.ic_baseline_content_copy_24,
            title = "Копировать ссылку",
            onClick = onCopy,
        )
        SheetActionRow(
            iconRes = R.drawable.ic_baseline_share_24,
            title = "Поделиться",
            onClick = onShare,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SheetActionRow(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
) {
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
private fun YoutubeScreenPreview() {
    AppComposeTheme {
        YoutubeScreen(
            state = YoutubeScreenState(
                data = PageLoaderState(
                    initialState = false,
                    emptyLoading = false,
                    refreshLoading = false,
                    moreLoading = false,
                    hasMoreData = true,
                    isFirstPage = true,
                    error = null,
                    data = listOf(
                        YoutubeItemState(
                            id = ru.radiationx.data.entity.domain.types.YoutubeId(1),
                            title = "Анонс сезона: что посмотреть",
                            image = "",
                            views = "12K",
                            comments = "48",
                        ),
                    ),
                ),
            ),
            onRefresh = {},
            onLoadMore = {},
            onItemClick = {},
            onCopyClick = {},
            onShareClick = {},
            listState = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
        )
    }
}
