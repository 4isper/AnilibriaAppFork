package ru.radiationx.anilibria.ui.compose

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseDetailModifiersState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseFavoriteState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseInfoState
import java.util.Calendar

private val TagsRegex = Regex("(\\w+?)_([\\s\\S]+)")

private val WeekDays = listOf(
    Calendar.MONDAY to "пн",
    Calendar.TUESDAY to "вт",
    Calendar.WEDNESDAY to "ср",
    Calendar.THURSDAY to "чт",
    Calendar.FRIDAY to "пт",
    Calendar.SATURDAY to "сб",
    Calendar.SUNDAY to "вс",
)

/**
 * Шапка релиза (аналог ReleaseHeadDelegate / item_release_head_new):
 * заголовки, дата обновления, HTML-инфо с кликабельными тегами, дни расписания,
 * анонс, сворачиваемое описание и кнопка избранного с рейтингом.
 */
@Composable
fun ReleaseHead(
    info: ReleaseInfoState,
    modifiers: ReleaseDetailModifiersState,
    onClickLink: (String) -> Unit,
    onClickGenre: (tag: String, value: String) -> Unit,
    onClickFav: () -> Unit,
    onScheduleClick: (Int) -> Unit,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val updatedLabel = info.updatedAt?.let { date ->
        val relative = DateUtils.getRelativeDateTimeString(
            context,
            date.time,
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.DAY_IN_MILLIS * 2,
            0,
        ).toString()
        "Обновлён $relative"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = info.titleRus,
                color = colors.textPrimary,
                fontSize = 20.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 0.dp, end = 8.dp),
            )
            FavoriteButton(
                favorite = info.favorite,
                refreshing = modifiers.favoriteRefreshing || modifiers.detailLoading,
                onClick = onClickFav,
            )
        }
        if (info.titleEng.isNotEmpty()) {
            Text(
                text = info.titleEng,
                color = colors.textPrimary,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp),
            )
        }
        if (updatedLabel != null) {
            Text(
                text = updatedLabel,
                color = colors.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp),
            )
        }
        if (info.info.isNotEmpty()) {
            HtmlText(
                html = info.info,
                color = colors.textPrimary,
                fontSize = 14.sp,
                onLinkClick = { url ->
                    val match = TagsRegex.find(url)
                    if (match != null) {
                        onClickGenre(match.groupValues[1], match.groupValues[2])
                    } else {
                        onClickLink(url)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        if (info.isOngoing || info.announce != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp)
                    .height(1.dp)
                    .background(colors.divider)
            )
        }
        if (info.isOngoing) {
            DaysRow(
                days = info.days,
                onDayClick = onScheduleClick,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (info.announce != null) {
            HtmlText(
                html = info.announce,
                color = colors.textSecondary,
                fontSize = 14.sp,
                onLinkClick = onClickLink,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp),
            )
        }
        if (info.description.isNotEmpty()) {
            DescriptionBlock(
                description = info.description,
                expanded = modifiers.descriptionExpanded,
                onClickLink = onClickLink,
                onExpandClick = onExpandClick,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun FavoriteButton(
    favorite: ReleaseFavoriteState,
    refreshing: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val selected = favorite.isAdded
    val contentColor = if (selected) colors.onAccent else colors.textPrimary
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.accent else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.outline,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(enabled = !refreshing, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = favorite.rating,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(3.dp)
                    .size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp,
            )
        } else {
            val iconRes = if (selected) R.drawable.ic_fav else R.drawable.ic_fav_border
            val icon = rememberDrawableBitmap(iconRes, sizeDp = 18)
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = if (selected) "Убрать из избранного" else "Добавить в избранное",
                    colorFilter = ColorFilter.tint(contentColor),
                    modifier = Modifier
                        .padding(3.dp)
                        .size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DaysRow(
    days: List<Int>,
    onDayClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeekDays.forEachIndexed { index, (day, label) ->
            if (index > 0) {
                Spacer(Modifier.width(8.dp))
            }
            val selected = days.contains(day)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (selected) colors.accent else Color(0x14000000)
                    )
                    .clickable { onDayClick(day) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label.uppercase(),
                    color = if (selected) colors.onAccent else colors.textSecondary,
                    fontSize = 12.sp,
                    style = androidx.compose.ui.text.TextStyle(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DescriptionBlock(
    description: String,
    expanded: Boolean,
    onClickLink: (String) -> Unit,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    var hasOverflow by remember(description) { mutableStateOf(false) }
    val html = remember(description) { AnnotatedString.fromHtml(description) }
    val uriHandler = remember(onClickLink) {
        object : UriHandler {
            override fun openUri(uri: String) = onClickLink(uri)
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalUriHandler provides uriHandler) {
            Text(
                text = html,
                color = colors.textPrimary,
                fontSize = 16.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 10,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!expanded) {
                        hasOverflow = result.hasVisualOverflow
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (hasOverflow || expanded) {
            TextButton(
                onClick = onExpandClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = (if (expanded) "Скрыть" else "Раскрыть").uppercase(),
                    color = colors.accent,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun HtmlText(
    html: String,
    color: Color,
    fontSize: TextUnit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    val uriHandler = remember(onLinkClick) {
        object : UriHandler {
            override fun openUri(uri: String) = onLinkClick(uri)
        }
    }
    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        Text(
            text = remember(html) { AnnotatedString.fromHtml(html) },
            color = color,
            fontSize = fontSize,
            textAlign = textAlign,
            modifier = modifier,
        )
    }
}
