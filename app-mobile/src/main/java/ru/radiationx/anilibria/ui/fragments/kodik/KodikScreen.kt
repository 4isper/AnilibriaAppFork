package ru.radiationx.anilibria.ui.fragments.kodik

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.AlibriaSearchField
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.AppLoadErrorRow
import ru.radiationx.anilibria.ui.compose.AppLoadMoreRow
import ru.radiationx.anilibria.ui.compose.AppLoadingIndicator
import ru.radiationx.anilibria.ui.compose.AppPlaceholder
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.compose.rememberUrlImage
import ru.radiationx.data.entity.domain.kodik.KodikCatalogItem
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KodikScreen(
    state: KodikScreenState,
    listState: LazyListState,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onItemClick: (KodikCatalogItem) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val refreshState = rememberPullToRefreshState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
        ) {
            AlibriaToolbar(title = "Kodik")
            if (state.hasToken) {
                AlibriaSearchField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = "Поиск по каталогу Kodik",
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
        }
        when {
            !state.hasToken -> NoTokenContent(
                onOpenSettings = onOpenSettings,
                modifier = Modifier.fillMaxSize(),
            )

            state.loading && state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppLoadingIndicator()
            }

            state.error != null && state.items.isEmpty() -> ErrorContent(
                message = state.error,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize(),
            )

            state.items.isEmpty() -> AppPlaceholder(
                iconRes = R.drawable.ic_movie_24,
                title = "Ничего не найдено",
                description = if (state.query.isBlank()) {
                    "Каталог Kodik пуст"
                } else {
                    "Попробуйте изменить поисковый запрос"
                },
                modifier = Modifier.padding(top = 48.dp),
            )

            else -> PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                state = refreshState,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        items = state.items,
                        key = { _, item -> item.key },
                    ) { _, item ->
                        KodikCatalogCard(
                            item = item,
                            onClick = { onItemClick(item) },
                        )
                    }
                    if (state.nextPage != null) {
                        item(key = "footer") {
                            if (state.loadMoreError != null) {
                                AppLoadErrorRow(onRetry = onLoadMore)
                            } else {
                                AppLoadMoreRow()
                                LaunchedEffect(state.items.size, state.nextPage) {
                                    onLoadMore()
                                }
                            }
                        }
                    } else if (state.loadingMore) {
                        item(key = "loading_more") { AppLoadMoreRow() }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoTokenContent(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val icon = rememberDrawableBitmap(R.drawable.ic_movie_24, sizeDp = 96)
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier.size(96.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Источник Kodik не настроен",
            color = colors.textPrimary,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            fontFamily = FontFamily(Font(R.font.medium)),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Для каталога Kodik и дополнительных озвучек нужен API-токен. Укажите его в настройках приложения.",
            color = colors.textSecondary,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
        ) {
            Text("Открыть настройки".uppercase(), fontSize = 14.sp)
        }
    }
}

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppPlaceholder(
            iconRes = R.drawable.ic_movie_24,
            title = "Ошибка загрузки",
            description = message,
        )
        OutlinedButton(
            onClick = onRetry,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
        ) {
            Text("Повторить".uppercase(), fontSize = 14.sp)
        }
    }
}

@Composable
private fun KodikCatalogCard(
    item: KodikCatalogItem,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(140.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.imageBackground)
        ) {
            val image = rememberUrlImage(item.poster.orEmpty())
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.titleOrig.isNullOrBlank()) {
                Text(
                    text = item.titleOrig.orEmpty(),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            val meta = buildList {
                item.year?.let { add(it.toString()) }
                item.rating?.let { add("★ " + formatKodikRating(it)) }
                item.episodesCount?.let { add("$it эп.") }
            }.joinToString(" • ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.genres.isNotEmpty()) {
                Text(
                    text = item.genres.take(3).joinToString(", "),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.translations.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Озвучки: " + item.translations.joinToString(", ") { it.title },
                    color = colors.accent,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal fun formatKodikRating(rating: Double): String {
    return String.format(Locale.US, "%.1f", rating)
}
