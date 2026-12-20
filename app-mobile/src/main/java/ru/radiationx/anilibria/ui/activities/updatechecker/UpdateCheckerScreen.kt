package ru.radiationx.anilibria.ui.activities.updatechecker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.data.entity.domain.updater.UpdateData

/**
 * Экран проверки обновлений (замена activity_updater + UpdateContentAdapter).
 */
@Composable
fun UpdateCheckerScreen(
    state: CheckerScreenState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onLinkClick: (UpdateData.UpdateLink) -> Unit,
    onCancelDownloadClick: (UpdateData.UpdateLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val data = state.data
    val hasUpdate = data?.hasUpdate == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .windowInsetsPadding(insets)
    ) {
        AlibriaToolbar(onBackClick = onBackClick)
        if (hasUpdate && data != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
            ) {
                Text(
                    text = "Обновление",
                    color = colors.textPrimary,
                    fontSize = 36.sp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = remember(data.name, data.date) {
                        buildUpdateInfo(data.name.orEmpty(), data.date.orEmpty())
                    },
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (hasUpdate && data != null) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    data.links.forEach { link ->
                        item(key = "link_${link.link.hashCode()}") {
                            UpdateLinkRow(
                                state = link,
                                onLinkClick = onLinkClick,
                                onCancelClick = onCancelDownloadClick,
                            )
                        }
                    }
                    data.info
                        .filter { it.items.isNotEmpty() }
                        .forEach { info ->
                            item(key = "info_${info.title}") {
                                UpdateInfoSection(info)
                            }
                        }
                }
            } else if (!state.loading) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Обновлений нет",
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp),
                    )
                    OutlinedButton(
                        onClick = onRetryClick,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    ) {
                        Text(text = "Проверить обновления".uppercase(), fontSize = 14.sp)
                    }
                }
            }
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
private fun UpdateLinkRow(
    state: UpdateLinkState,
    onLinkClick: (UpdateData.UpdateLink) -> Unit,
    onCancelClick: (UpdateData.UpdateLink) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val actionIcon = when (state.link.type) {
        UpdateData.LinkType.FILE -> R.drawable.ic_file_download
        UpdateData.LinkType.SITE -> R.drawable.ic_link
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onLinkClick(state.link) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = state.link.name,
            color = colors.textPrimary,
            fontSize = 16.sp,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 16.dp),
        )
        Box(modifier = Modifier.padding(end = 8.dp)) {
            val progressFlow = state.progress
            if (progressFlow == null) {
                IconButton(
                    onClick = { onLinkClick(state.link) },
                    modifier = Modifier.size(48.dp),
                ) {
                    val icon = rememberDrawableBitmap(actionIcon, sizeDp = 24)
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colors.accent),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            } else {
                val progress by progressFlow.collectAsStateWithLifecycle()
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (progress <= 0) {
                        CircularProgressIndicator(
                            modifier = Modifier.fillMaxSize(),
                            color = colors.accent,
                            trackColor = Color.Transparent,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { (progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxSize(),
                            color = colors.accent,
                            trackColor = Color.Transparent,
                            strokeWidth = 2.dp,
                        )
                    }
                    IconButton(
                        onClick = { onCancelClick(state.link) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = "Отменить загрузку",
                            tint = colors.accent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateInfoSection(info: UpdateInfoState) {
    val colors = LocalAppComposeColors.current
    val desc = remember(info) {
        buildString {
            val lastIndex = info.items.lastIndex
            info.items.forEachIndexed { index, item ->
                append("— ")
                if (lastIndex == index) {
                    append(item)
                } else {
                    appendLine(item)
                }
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = info.title,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = desc,
            color = colors.textPrimary,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

private fun buildUpdateInfo(name: String, date: String): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Версия: ") }
        append(name)
        append('\n')
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Сборка от: ") }
        append(date)
    }
