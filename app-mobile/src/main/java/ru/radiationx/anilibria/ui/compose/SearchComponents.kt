package ru.radiationx.anilibria.ui.compose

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.SuggestionItemState
import ru.radiationx.anilibria.model.SuggestionLocalItemState
import ru.radiationx.anilibria.ui.fragments.search.FastSearchScreenState
import ru.radiationx.shared_app.controllers.loadersingle.needShowError

/**
 * Строка поиска как в searchbar.widget.SearchView: поле 8dp со скруглением,
 * иконка «Поиск»/«Назад», подсказка, крестик очистки и индикатор загрузки.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AlibriaSearchBar(
    hint: String,
    query: String,
    onQueryChange: (String) -> Unit,
    focused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    loading: Boolean,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    menuStyle: Boolean = false,
    onLeadingClick: (() -> Unit)? = null,
) {
    val colors = LocalAppComposeColors.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val leadingSize = if (menuStyle) 56.dp else 48.dp
    Surface(
        modifier = modifier.heightIn(min = leadingSize),
        shape = if (menuStyle) RectangleShape else RoundedCornerShape(8.dp),
        color = colors.surface,
        border = if (menuStyle) null else BorderStroke(1.dp, colors.divider),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val leadingIconRes = if (focused) {
                R.drawable.ic_toolbar_arrow_back
            } else {
                R.drawable.ic_toolbar_search
            }
            val leadingBitmap = rememberDrawableBitmap(leadingIconRes, sizeDp = 24)
            IconButton(
                onClick = {
                    if (!focused) {
                        focusRequester.requestFocus()
                        keyboard?.show()
                    } else {
                        onLeadingClick?.invoke()
                    }
                },
                modifier = Modifier
                    .size(leadingSize)
                    .semantics {
                        contentDescription = if (focused) "Назад" else "Поиск"
                    },
            ) {
                if (leadingBitmap != null) {
                    Image(
                        bitmap = leadingBitmap,
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colors.textPrimary),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = hint,
                        color = colors.textSecondary,
                        fontSize = 16.sp,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused != focused) {
                                onFocusChange(state.isFocused)
                            }
                        },
                )
            }
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp,
                )
            } else if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .size(40.dp)
                        .semantics { contentDescription = "Очистить" },
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

/**
 * Выпадающий список подсказок fast-search: локальные действия, релизы с
 * подсветкой совпадений и строка ошибки с повтором.
 */
@Composable
fun FastSearchDropdown(
    state: FastSearchScreenState,
    show: Boolean,
    onSuggestionClick: (SuggestionItemState) -> Unit,
    onLocalClick: (SuggestionLocalItemState) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val loader = state.loaderState
    val data = loader.data
    val showError = loader.needShowError()
    val hasContent = data != null && (data.localItems.isNotEmpty() || data.items.isNotEmpty())
    if (!show || (!hasContent && !showError && !loader.loading)) {
        return
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(8.dp)),
        shape = RoundedCornerShape(8.dp),
        color = colors.surface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
        ) {
            data?.localItems?.forEachIndexed { index, item ->
                item(key = "local_$index") {
                    LocalSuggestionRow(item, onClick = { onLocalClick(item) })
                }
            }
            data?.items?.forEachIndexed { index, item ->
                item(key = "suggestion_$index") {
                    SuggestionRow(item, onClick = { onSuggestionClick(item) })
                }
            }
            if (showError) {
                item(key = "error") {
                    AppLoadErrorRow(onRetry = onRetry)
                }
            }
        }
    }
}

@Composable
private fun LocalSuggestionRow(
    item: SuggestionLocalItemState,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            val icon = rememberDrawableBitmap(item.icRes, sizeDp = 24)
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colors.textPrimary),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = item.title,
            color = colors.textPrimary,
            fontSize = 16.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SuggestionRow(
    item: SuggestionItemState,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val image = rememberUrlImage(item.poster)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.imageBackground),
        ) {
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
        Text(
            text = remember(item.title, item.matchRanges) {
                buildAnnotatedString {
                    val title = item.title
                    var cursor = 0
                    item.matchRanges.sortedBy { it.first }.forEach { range ->
                        val start = range.first.coerceIn(0, title.length)
                        val end = (range.last + 1).coerceIn(start, title.length)
                        if (start > cursor) {
                            append(title.substring(cursor, start))
                        }
                        if (end > start) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(title.substring(start, end))
                            }
                        }
                        if (end > cursor) cursor = end
                    }
                    if (cursor < title.length) {
                        append(title.substring(cursor))
                    }
                }
            },
            color = colors.textPrimary,
            fontSize = 16.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
