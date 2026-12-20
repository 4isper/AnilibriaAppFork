package ru.radiationx.anilibria.ui.compose

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.shared_app.controllers.loaderpage.PageLoaderState
import ru.radiationx.shared_app.controllers.loaderpage.hasAnyLoading

/**
 * Список релизов с поиском для «Избранного» и «Истории» (локальный поиск
 * вместо старого ReleasesAdapter + SearchView).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseListScreen(
    title: String,
    emptyIconRes: Int,
    emptyDesc: String,
    data: PageLoaderState<List<ReleaseItemState>>,
    searchItems: List<ReleaseItemState>,
    refreshLoading: Boolean,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onReleaseClick: (ReleaseItemState) -> Unit,
    onReleaseCopyClick: (ReleaseItemState) -> Unit,
    onReleaseShareClick: (ReleaseItemState) -> Unit,
    onReleaseShortcutClick: (ReleaseItemState) -> Unit,
    modifier: Modifier = Modifier,
    headerState: CollapsingHeaderState = rememberCollapsingHeaderState(),
    onBackClick: (() -> Unit)? = null,
    onReleaseDeleteClick: ((ReleaseItemState) -> Unit)? = null,
    historyHeaders: HistoryHeaders? = null,
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var searchMode by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var dialogItem by remember { mutableStateOf<ReleaseItemState?>(null) }
    val refreshState = rememberPullToRefreshState()

    val closeSearch = {
        searchMode = false
        focused = false
        query = ""
        onSearchQueryChange("")
        focusManager.clearFocus(true)
        headerState.expand()
    }
    LaunchedEffect(searchMode) {
        if (searchMode) headerState.expand()
    }
    BackHandler(enabled = searchMode) { closeSearch() }

    val items = data.data.orEmpty()
    val showPlaceholder = !(data.data?.isNotEmpty() == true) && !data.emptyLoading && !data.initialState
    val loading = data.hasAnyLoading()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        CollapsingHeaderScaffold(
            state = headerState,
            enabled = { !searchMode },
            header = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                ) {
                    if (searchMode) {
                        AlibriaSearchBar(
                            hint = "Название релиза",
                            query = query,
                            onQueryChange = { newQuery ->
                                query = newQuery
                                onSearchQueryChange(newQuery)
                            },
                            focused = focused,
                            onFocusChange = { focused = it },
                            loading = loading,
                            modifier = Modifier.fillMaxWidth(),
                            autoFocus = true,
                            menuStyle = true,
                            onLeadingClick = closeSearch,
                        )
                    } else {
                        SimpleListToolbar(
                            title = title,
                            onBackClick = onBackClick,
                            onSearchClick = { searchMode = true },
                        )
                    }
                }
            },
        ) { topPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                PullToRefreshBox(
                    isRefreshing = refreshLoading,
                    onRefresh = onRefresh,
                    state = refreshState,
                    modifier = Modifier.fillMaxSize(),
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = refreshState,
                            isRefreshing = refreshLoading,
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
                        if (historyHeaders != null) {
                            item(key = "history_import") {
                                HistoryHeaderRow("Импортировать историю", historyHeaders.onImportClick)
                            }
                            item(key = "history_export") {
                                HistoryHeaderRow("Экспортировать историю", historyHeaders.onExportClick)
                            }
                        }
                        if (showPlaceholder) {
                            item(key = "placeholder") {
                                if (data.error != null) {
                                    AppPlaceholder(
                                        iconRes = emptyIconRes,
                                        title = stringResource(R.string.placeholder_title_errordata_base),
                                        description = stringResource(R.string.placeholder_desc_nodata_base),
                                    )
                                } else {
                                    AppPlaceholder(
                                        iconRes = emptyIconRes,
                                        title = stringResource(R.string.placeholder_title_nodata_base),
                                        description = emptyDesc,
                                    )
                                }
                            }
                        }
                        if (historyHeaders != null) {
                            item(key = "history_shadow") {
                                ListShadow(double = items.isNotEmpty())
                            }
                        }
                        itemsIndexed(
                            items = items,
                            key = { index, item -> "${item.id}:$index" },
                        ) { _, release ->
                            ReleaseCard(
                                release = release,
                                onClick = { onReleaseClick(release) },
                                onLongClick = { dialogItem = release },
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

        if (searchMode && focused && query.isNotEmpty() && searchItems.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 56.dp, end = 16.dp)
                    .shadow(elevation = 6.dp, shape = RoundedCornerShape(8.dp)),
                shape = RoundedCornerShape(8.dp),
                color = colors.surface,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(
                        items = searchItems,
                        key = { index, item -> "search_$index:${item.id}" },
                    ) { _, release ->
                        ReleaseCard(
                            release = release,
                            onClick = {
                                onReleaseClick(release)
                                query = ""
                                focused = false
                                focusManager.clearFocus(true)
                            },
                            onLongClick = { dialogItem = release },
                        )
                    }
                }
            }
        }
    }

    dialogItem?.let { release ->
        ReleaseListActionsSheet(
            onDismiss = { dialogItem = null },
            onCopy = {
                onReleaseCopyClick(release)
                dialogItem = null
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                onReleaseShareClick(release)
                dialogItem = null
            },
            onShortcut = {
                onReleaseShortcutClick(release)
                dialogItem = null
            },
            onDelete = onReleaseDeleteClick?.let { delete ->
                {
                    delete(release)
                    dialogItem = null
                }
            },
        )
    }
}

data class HistoryHeaders(
    val onImportClick: () -> Unit,
    val onExportClick: () -> Unit,
)

@Composable
private fun SimpleListToolbar(
    title: String,
    onBackClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Назад" },
            ) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (onBackClick != null) 4.dp else 16.dp),
        )
        val searchIcon = rememberDrawableBitmap(R.drawable.ic_toolbar_search, sizeDp = 24)
        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .size(48.dp)
                .padding(end = 4.dp)
                .semantics { contentDescription = "Поиск" },
        ) {
            if (searchIcon != null) {
                Image(
                    bitmap = searchIcon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colors.textPrimary),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun HistoryHeaderRow(title: String, onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun ListShadow(double: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val lineColor = Color(0x11000000)
        if (double) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(lineColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(lineColor)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleaseListActionsSheet(
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShortcut: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        if (onDelete != null) {
            SheetActionRow(R.drawable.ic_baseline_delete_outline_24, "Удалить", onDelete)
        }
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
        Text(text = title, color = colors.textPrimary, fontSize = 16.sp)
    }
}
