package ru.radiationx.anilibria.ui.fragments.teams

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors

@Composable
fun TeamsScreen(
    state: TeamsScreenState,
    query: String,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    onApplyClick: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val hasQuery = state.data?.hasQuery
    LaunchedEffect(hasQuery) {
        // при сбросе поиска возвращаемся к шапке, иначе LazyColumn удерживает
        // прокрутку на секции и шапка остаётся выше экрана
        if (hasQuery == false) {
            listState.scrollToItem(0)
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        TeamsToolbar(onBackClick = onBackClick)
        SearchField(query = query, onQueryChange = onQueryChange)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            TeamsList(
                data = state.data,
                onApplyClick = onApplyClick,
                listState = listState,
            )
            if (state.loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = colors.accent,
                )
            }
        }
    }
}

@Composable
private fun TeamsToolbar(onBackClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = AppIcons.ArrowBack,
                contentDescription = "Назад",
                tint = colors.textPrimary,
            )
        }
        Text(
            text = "Команда проекта",
            color = colors.textPrimary,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 16.dp),
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(8.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.divider),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Поиск",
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
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Очистить",
                        tint = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamsList(
    data: TeamsState?,
    onApplyClick: () -> Unit,
    listState: LazyListState,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        if (data != null) {
            if (!data.hasQuery) {
                item(key = "header") {
                    TeamsHeader(
                        roles = data.headerRoles,
                        onApplyClick = onApplyClick,
                    )
                }
            }
            data.teams.forEachIndexed { teamIndex, team ->
                item(key = "section_$teamIndex") {
                    TeamSection(team.section)
                }
                itemsIndexed(
                    items = team.users,
                    key = { userIndex, user -> "user_${teamIndex}_${userIndex}_${user.nickname}" },
                ) { _, user ->
                    TeamUser(user)
                }
            }
        }
    }
}

@Composable
private fun TeamsHeader(
    roles: List<ru.radiationx.data.entity.domain.team.TeamRole>,
    onApplyClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val telegram = colorResource(R.color.brand_telegram)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = buildAnnotatedString {
                roles.forEachIndexed { index, role ->
                    val color = role.color
                    if (color != null) {
                        withStyle(SpanStyle(color = Color(color))) {
                            append(role.title)
                        }
                    } else {
                        append(role.title)
                    }
                    if (index != roles.lastIndex) {
                        append(", ")
                    }
                }
            },
            color = colors.textPrimary,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onApplyClick,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = telegram),
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Icon(
                imageVector = AppIcons.Telegram,
                contentDescription = null,
                tint = telegram,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = "Подать заявку",
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun TeamSection(section: TeamSectionState) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            text = section.title,
            color = colors.textPrimary,
            fontSize = 18.sp,
        )
        section.description?.let { description ->
            Text(
                text = description,
                color = colors.textSecondary,
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(
            thickness = 1.dp,
            color = colors.divider,
        )
    }
}

@Composable
private fun TeamUser(user: TeamUserState) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = buildAnnotatedString {
                val color = user.color
                if (color != null) {
                    withStyle(SpanStyle(color = Color(color))) {
                        append(user.nickname)
                    }
                } else {
                    append(user.nickname)
                }
                append(" – ")
                append(user.roles.joinToString())
            },
            color = colors.textPrimary,
            fontSize = 14.sp,
        )
        if (user.tags.isNotEmpty()) {
            Text(
                text = user.tags.joinToString(),
                color = colors.textSecondary,
                fontSize = 12.sp,
            )
        }
    }
}
