package ru.radiationx.anilibria.ui.fragments.search

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.emptyFlow
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.anilibria.model.SuggestionItemState
import ru.radiationx.anilibria.model.SuggestionLocalItemState
import ru.radiationx.anilibria.ui.compose.AlibriaSearchBar
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderScaffold
import ru.radiationx.anilibria.ui.compose.CollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.AppLoadErrorRow
import ru.radiationx.anilibria.ui.compose.AppLoadMoreRow
import ru.radiationx.anilibria.ui.compose.AppLoadingIndicator
import ru.radiationx.anilibria.ui.compose.AppPlaceholder
import ru.radiationx.anilibria.ui.compose.FastSearchDropdown
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.ReleaseCard
import ru.radiationx.anilibria.ui.compose.rememberCollapsingHeaderState
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.release.GenreItem
import ru.radiationx.data.entity.domain.release.SeasonItem
import ru.radiationx.data.entity.domain.release.YearItem
import ru.radiationx.shared_app.controllers.loaderpage.PageLoaderState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchCatalogScreen(
    state: SearchScreenState,
    filterState: CatalogFilterState,
    searchState: FastSearchScreenState,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onReleaseClick: (ReleaseItemState) -> Unit,
    onReleaseCopyClick: (ReleaseItemState) -> Unit,
    onReleaseShareClick: (ReleaseItemState) -> Unit,
    onReleaseShortcutClick: (ReleaseItemState) -> Unit,
    onRemindClose: () -> Unit,
    onAcceptFilter: (CatalogFilterState) -> Unit,
    onFastSearchOpen: () -> Unit,
    onFastSearchQueryChange: (String) -> Unit,
    onFastSearchSuggestionClick: (SuggestionItemState) -> Unit,
    onFastSearchLocalClick: (SuggestionLocalItemState) -> Unit,
    onFastSearchRetry: () -> Unit,
    modifier: Modifier = Modifier,
    headerState: CollapsingHeaderState = rememberCollapsingHeaderState(),
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var searchMode by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var releaseDialog by remember { mutableStateOf<ReleaseItemState?>(null) }
    val refreshState = rememberPullToRefreshState()

    val closeSearch = {
        searchMode = false
        focused = false
        query = ""
        onFastSearchQueryChange("")
        focusManager.clearFocus(true)
        headerState.expand()
    }
    LaunchedEffect(searchMode) {
        if (searchMode) headerState.expand()
    }
    BackHandler(enabled = searchMode) { closeSearch() }

    val data = state.data
    val items = data.data.orEmpty()
    val showPlaceholder = items.isEmpty() && !data.emptyLoading && !data.initialState
    val form = filterState.form
    val filtersCount = form.genres.size + form.years.size + form.seasons.size
    val sortTitle = when (form.sort) {
        SearchForm.Sort.DATE -> "По новизне"
        SearchForm.Sort.RATING -> "По популярности"
    }
    val subtitle = "$sortTitle, Фильтров: $filtersCount"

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
                                onFastSearchQueryChange(newQuery)
                            },
                            focused = focused,
                            onFocusChange = { isFocused ->
                                focused = isFocused
                                if (isFocused) {
                                    onFastSearchOpen()
                                }
                            },
                            loading = searchState.loaderState.loading,
                            modifier = Modifier.fillMaxWidth(),
                            autoFocus = true,
                            menuStyle = true,
                            onLeadingClick = closeSearch,
                        )
                    } else {
                        CatalogToolbar(
                            title = "Поиск",
                            subtitle = subtitle,
                            onSearchClick = { searchMode = true },
                            onFilterClick = { showFilters = true },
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
                        if (data.data?.isEmpty() == true && !data.emptyLoading) {
                            state.remindText?.let { remind ->
                                item(key = "remind") {
                                    RemindCard(text = remind, onClose = onRemindClose)
                                }
                            }
                        }
                        if (showPlaceholder) {
                            item(key = "placeholder") {
                                if (data.error != null) {
                                    AppPlaceholder(
                                        iconRes = R.drawable.ic_toolbar_search,
                                        title = stringResource(R.string.placeholder_title_errordata_base),
                                        description = stringResource(R.string.placeholder_desc_nodata_base),
                                    )
                                } else {
                                    AppPlaceholder(
                                        iconRes = R.drawable.ic_toolbar_search,
                                        title = stringResource(R.string.placeholder_title_nodata_base),
                                        description = stringResource(R.string.placeholder_desc_nodata_search),
                                    )
                                }
                            }
                        }
                        itemsIndexed(
                            items = items,
                            key = { index, item -> "${item.id}:$index" },
                        ) { _, release ->
                            ReleaseCard(
                                release = release,
                                onClick = { onReleaseClick(release) },
                                onLongClick = { releaseDialog = release },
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

        FastSearchDropdown(
            state = searchState,
            show = searchMode && focused && query.isNotEmpty(),
            onSuggestionClick = { suggestion ->
                onFastSearchSuggestionClick(suggestion)
                query = ""
                focused = false
                focusManager.clearFocus(true)
            },
            onLocalClick = { localItem ->
                onFastSearchLocalClick(localItem)
                query = ""
                focused = false
                focusManager.clearFocus(true)
            },
            onRetry = onFastSearchRetry,
            modifier = Modifier.padding(top = 56.dp),
        )
    }

    if (showFilters) {
        CatalogFilterSheet(
            current = filterState,
            onDismiss = { showFilters = false },
            onAccept = { draft ->
                showFilters = false
                onAcceptFilter(draft)
            },
        )
    }

    releaseDialog?.let { release ->
        ReleaseActionsSheet(
            item = release,
            onDismiss = { releaseDialog = null },
            onCopy = {
                onReleaseCopyClick(release)
                releaseDialog = null
                Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
            },
            onShare = {
                onReleaseShareClick(release)
                releaseDialog = null
            },
            onShortcut = {
                onReleaseShortcutClick(release)
                releaseDialog = null
            },
        )
    }
}

@Composable
private fun CatalogToolbar(
    title: String,
    subtitle: String,
    onSearchClick: () -> Unit,
    onFilterClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ToolbarIconButton(iconRes = R.drawable.ic_toolbar_search, description = "Поиск", onClick = onSearchClick)
        ToolbarIconButton(iconRes = R.drawable.ic_filter_toolbar, description = "Фильтры", onClick = onFilterClick)
    }
}

@Composable
private fun ToolbarIconButton(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val bitmap = rememberDrawableBitmap(iconRes, sizeDp = 24)
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = description,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(colors.textPrimary),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun RemindCard(text: String, onClose: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(4.dp),
        color = colors.surface,
        border = BorderStroke(2.dp, colors.accent),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = text,
                color = colors.textPrimary,
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 48.dp, bottom = 16.dp),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(40.dp),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = "Закрыть",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleaseActionsSheet(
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogFilterSheet(
    current: CatalogFilterState,
    onDismiss: () -> Unit,
    onAccept: (CatalogFilterState) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    var draft by remember(current) { mutableStateOf(current) }
    val form = draft.form
    val counter = form.genres.size + form.years.size + form.seasons.size
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
        ) {
            FilterSectionTitle("Фильтр")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        draft = draft.copy(form = form.copy(onlyCompleted = !form.onlyCompleted))
                    }
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = form.onlyCompleted,
                    onCheckedChange = { checked ->
                        draft = draft.copy(form = form.copy(onlyCompleted = checked))
                    },
                    modifier = Modifier.padding(start = 8.dp),
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.accent,
                        uncheckedColor = colors.textSecondary,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = "Релиз завершен", color = colors.textPrimary, fontSize = 16.sp)
            }

            FilterSectionTitle("Сортировка")
            SortRow(
                title = "По популярности",
                selected = form.sort == SearchForm.Sort.RATING,
                onClick = { draft = draft.copy(form = form.copy(sort = SearchForm.Sort.RATING)) },
            )
            SortRow(
                title = "По новизне",
                selected = form.sort == SearchForm.Sort.DATE,
                onClick = { draft = draft.copy(form = form.copy(sort = SearchForm.Sort.DATE)) },
            )

            FilterSectionTitle("Год")
            FilterChipsRow(
                items = draft.years,
                selected = form.years,
                titleOf = { it.title },
                onClick = { item, checked ->
                    draft = draft.copy(form = form.copy(years = form.years.modify(item, checked)))
                },
            )

            FilterSectionTitle("Сезон")
            FilterChipsRow(
                items = draft.seasons,
                selected = form.seasons,
                titleOf = { it.title },
                onClick = { item, checked ->
                    draft = draft.copy(form = form.copy(seasons = form.seasons.modify(item, checked)))
                },
            )

            FilterSectionTitle("Жанры")
            FilterChipsRow(
                items = draft.genres,
                selected = form.genres,
                titleOf = { it.title },
                onClick = { item, checked ->
                    draft = draft.copy(form = form.copy(genres = form.genres.modify(item, checked)))
                },
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAccept(draft) }
                .height(56.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Применить",
                color = colors.accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            if (counter > 0) {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = counter.toString(),
                        color = colors.onAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FilterSectionTitle(title: String) {
    Text(
        text = title,
        color = LocalAppComposeColors.current.textSecondary,
        fontSize = 16.sp,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SortRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            modifier = Modifier.padding(start = 8.dp),
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.accent,
                unselectedColor = colors.textSecondary,
            ),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = title, color = colors.textPrimary, fontSize = 16.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> FilterChipsRow(
    items: List<T>,
    selected: Set<T>,
    titleOf: (T) -> String,
    onClick: (T, Boolean) -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            val checked = selected.contains(item)
            FilterChipItem(
                text = titleOf(item),
                checked = checked,
                onClick = { onClick(item, !checked) },
            )
        }
    }
}

@Composable
private fun FilterChipItem(text: String, checked: Boolean, onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) colors.accent else Color(0x1F000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = if (checked) colors.onAccent else colors.textPrimary,
            fontSize = 14.sp,
        )
    }
}

private fun <T> Set<T>.modify(item: T, checked: Boolean): Set<T> =
    if (checked) plus(item) else minus(item)
