package ru.radiationx.anilibria.ui.fragments.downloads

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.common.EpisodeWatchState
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.AppPlaceholder
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.compose.rememberUrlImage
import ru.radiationx.anilibria.utils.Utils
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus

@Composable
fun DownloadsScreen(
    state: DownloadsScreenState,
    onBackClick: () -> Unit,
    onItemClick: (OfflineDownload) -> Unit,
    onCancelClick: (OfflineDownload) -> Unit,
    onRemoveClick: (OfflineDownload) -> Unit,
    onRetryClick: (OfflineDownload) -> Unit,
    onPauseClick: (OfflineDownload) -> Unit,
    onResumeClick: (OfflineDownload) -> Unit,
    onPauseAllClick: () -> Unit,
    onResumeAllClick: () -> Unit,
    onGroupClick: (DownloadsGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val topInsets = WindowInsets.safeDrawing.only(
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .windowInsetsPadding(topInsets)
        ) {
            AlibriaToolbar(
                title = "Загрузки",
                onBackClick = onBackClick,
            )
            formatDownloadsUsageLine(state.usage)?.let { usageLine ->
                Text(
                    text = usageLine,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                )
            }
            state.summary?.let { summary ->
                DownloadsSummaryBar(summary = summary)
            }
            if (state.summary != null || state.pausedCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.pausedCount > 0) {
                        TextButton(
                            onClick = onResumeAllClick,
                            modifier = Modifier.height(40.dp),
                        ) {
                            Text(
                                text = "Продолжить всех",
                                color = colors.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (state.summary != null) {
                        TextButton(
                            onClick = onPauseAllClick,
                            modifier = Modifier.height(40.dp),
                        ) {
                            Text(
                                text = "Пауза всех",
                                color = colors.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
        if (state.groups.isEmpty()) {
            AppPlaceholder(
                iconRes = R.drawable.ic_file_download,
                title = "Нет загрузок",
                description = "Скачайте серии со страницы релиза — они будут доступны для просмотра без интернета.",
                modifier = Modifier.padding(top = 48.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                state.groups.forEach { group ->
                    item(key = "group_${group.releaseId.id}") {
                        DownloadGroupHeader(
                            group = group,
                            viewedCount = group.items.count { state.watch[it.episodeId]?.isViewed == true },
                            onClick = if (group.toTitleRoute() != null) {
                                { onGroupClick(group) }
                            } else {
                                null
                            },
                        )
                    }
                    items(
                        items = group.items,
                        key = { item -> "download_${item.episodeId.releaseId.id}_${item.episodeId.id}" },
                    ) { item ->
                        DownloadRow(
                            item = item,
                            metrics = state.metrics[item.episodeId],
                            watch = state.watch[item.episodeId] ?: EpisodeWatchState(),
                            onClick = { onItemClick(item) },
                            onCancelClick = { onCancelClick(item) },
                            onRemoveClick = { onRemoveClick(item) },
                            onRetryClick = { onRetryClick(item) },
                            onPauseClick = { onPauseClick(item) },
                            onResumeClick = { onResumeClick(item) },
                        )
                    }
                }
                item(key = "bottom_space") { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun DownloadGroupHeader(
    group: DownloadsGroup,
    viewedCount: Int = 0,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.imageBackground)
        ) {
            val image = rememberUrlImage(group.poster.orEmpty())
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatDownloadsGroupSubtitle(group.items, viewedCount),
                color = colors.textSecondary,
                fontSize = 12.sp,
            )
        }
        if (onClick != null) {
            val chevron = rememberDrawableBitmap(R.drawable.ic_chevron_right, sizeDp = 18)
            if (chevron != null) {
                Image(
                    bitmap = chevron,
                    contentDescription = "Открыть тайтл",
                    colorFilter = ColorFilter.tint(colors.textSecondary),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DownloadRow(
    item: OfflineDownload,
    metrics: DownloadMetrics?,
    watch: EpisodeWatchState = EpisodeWatchState(),
    onClick: () -> Unit,
    onCancelClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onRetryClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val qualityLabel = item.qualityLabel ?: item.quality.downloadQualityLabel()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 10.dp, end = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (watch.isViewed) {
                    val viewed = rememberDrawableBitmap(R.drawable.ic_checkbox_marked_circle, sizeDp = 18)
                    if (viewed != null) {
                        Image(
                            bitmap = viewed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                }
                Text(
                    text = item.episodeTitle.ifBlank { "Серия" },
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!watch.subtitle.isNullOrEmpty()) {
                Text(
                    text = watch.subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val voiceTitle = item.voiceTitle
            if (!voiceTitle.isNullOrBlank()) {
                Text(
                    text = voiceTitle,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val subtitle = when (item.status) {
                OfflineDownloadStatus.COMPLETED ->
                    "$qualityLabel • ${Utils.readableFileSize(item.bytesTotal)} • доступно офлайн"

                OfflineDownloadStatus.QUEUED -> "$qualityLabel • ${item.error ?: "в очереди"}"
                OfflineDownloadStatus.DOWNLOADING ->
                    "$qualityLabel • ${item.progress}% • ${Utils.readableFileSize(item.bytesDownloaded)}" +
                        formatDownloadMetricsSuffix(metrics)

                OfflineDownloadStatus.PAUSED ->
                    "$qualityLabel • ${item.progress}% • ${Utils.readableFileSize(item.bytesDownloaded)} • на паузе"

                OfflineDownloadStatus.FAILED ->
                    "$qualityLabel • ошибка: ${item.error ?: "не удалось скачать"}"
            }
            Text(
                text = subtitle,
                color = if (item.status == OfflineDownloadStatus.FAILED) Color(0xFFCF6679) else colors.textSecondary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.status == OfflineDownloadStatus.DOWNLOADING || item.status == OfflineDownloadStatus.QUEUED || item.status == OfflineDownloadStatus.PAUSED) {
                LinearProgressIndicator(
                    progress = { if (item.progress > 0) item.progress / 100f else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, end = 8.dp)
                        .height(3.dp),
                    color = colors.accent,
                    trackColor = colors.divider,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        when (item.status) {
            OfflineDownloadStatus.COMPLETED -> {
                val icon = rememberDrawableBitmap(R.drawable.ic_baseline_delete_outline_24, sizeDp = 24)
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = "Удалить загрузку",
                            colorFilter = ColorFilter.tint(colors.textSecondary),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            OfflineDownloadStatus.QUEUED,
            OfflineDownloadStatus.DOWNLOADING -> {
                IconButton(
                    onClick = onPauseClick,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Pause,
                        contentDescription = "Приостановить загрузку",
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onCancelClick),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { if (item.progress > 0) item.progress / 100f else 0f },
                        modifier = Modifier.size(36.dp),
                        color = colors.accent,
                        strokeWidth = 2.5.dp,
                    )
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Отменить загрузку",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            OfflineDownloadStatus.PAUSED -> {
                IconButton(
                    onClick = onResumeClick,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.PlayArrow,
                        contentDescription = "Продолжить загрузку",
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                val icon = rememberDrawableBitmap(R.drawable.ic_baseline_delete_outline_24, sizeDp = 24)
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = "Удалить загрузку",
                            colorFilter = ColorFilter.tint(colors.textSecondary),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            OfflineDownloadStatus.FAILED -> {
                TextButton(
                    onClick = onRetryClick,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = "Повторить",
                        color = colors.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                val icon = rememberDrawableBitmap(R.drawable.ic_baseline_delete_outline_24, sizeDp = 24)
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    if (icon != null) {
                        Image(
                            bitmap = icon,
                            contentDescription = "Удалить загрузку",
                            colorFilter = ColorFilter.tint(colors.textSecondary),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
