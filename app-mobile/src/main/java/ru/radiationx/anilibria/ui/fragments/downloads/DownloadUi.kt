package ru.radiationx.anilibria.ui.fragments.downloads

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus

/** UI-состояние офлайн-загрузки серии (для строки серии на экранах релиза и Kodik). */
data class EpisodeDownloadUi(
    val status: OfflineDownloadStatus,
    val progress: Int,
    val quality: PlayerQuality,
    val error: String? = null,
    val qualityLabel: String? = null,
)

fun OfflineDownload.toUi(): EpisodeDownloadUi = EpisodeDownloadUi(
    status = status,
    progress = progress,
    quality = quality,
    error = error,
    qualityLabel = qualityLabel,
)

fun EpisodeDownloadUi.qualityText(): String = qualityLabel ?: quality.downloadQualityLabel()

fun PlayerQuality.downloadQualityLabel(): String = when (this) {
    PlayerQuality.SD -> "480p"
    PlayerQuality.HD -> "720p"
    PlayerQuality.FULLHD -> "1080p"
}

fun PlayerQuality.downloadQualityIconRes(): Int = when (this) {
    PlayerQuality.SD -> R.drawable.ic_quality_sd_base
    PlayerQuality.HD -> R.drawable.ic_quality_hd_base
    PlayerQuality.FULLHD -> R.drawable.ic_quality_full_hd_base
}

/**
 * Кнопка управления офлайн-загрузкой серии:
 * - скачать -> кольцо с процентом (тап отменяет)
 * - пауза -> кольцо с процентом и иконкой Play (тап продолжает)
 * - готово -> зелёная галочка (тап открывает удаление)
 * - ошибка -> красная иконка (тап запускает повтор)
 */
@Composable
fun DownloadControl(
    state: EpisodeDownloadUi?,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    when (state?.status) {
        null -> {
            val icon = rememberDrawableBitmap(R.drawable.ic_file_download, sizeDp = 24)
            IconButton(
                onClick = onStart,
                modifier = modifier.size(48.dp),
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = "Скачать серию",
                        colorFilter = ColorFilter.tint(colors.accent),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        OfflineDownloadStatus.QUEUED,
        OfflineDownloadStatus.DOWNLOADING -> {
            val progress = state.progress.coerceIn(0, 100)
            Box(
                modifier = modifier
                    .size(48.dp)
                    .clickable(onClick = onCancel)
                    .semantics { contentDescription = "Отменить загрузку" },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.size(42.dp),
                    color = colors.accent,
                    strokeWidth = 2.5.dp,
                )
                Text(
                    text = "$progress%",
                    color = colors.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        OfflineDownloadStatus.PAUSED -> {
            val progress = state.progress.coerceIn(0, 100)
            Box(
                modifier = modifier
                    .size(48.dp)
                    .clickable(onClick = onStart)
                    .semantics { contentDescription = "Продолжить загрузку" },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.size(42.dp),
                    color = colors.textSecondary,
                    strokeWidth = 2.5.dp,
                )
                Icon(
                    imageVector = AppIcons.PlayArrow,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        OfflineDownloadStatus.COMPLETED -> {
            val icon = rememberDrawableBitmap(R.drawable.ic_checkbox_marked_circle, sizeDp = 24)
            IconButton(
                onClick = onStart,
                modifier = modifier.size(48.dp),
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = "Серия скачана",
                        colorFilter = ColorFilter.tint(colorResource(R.color.md_green)),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        OfflineDownloadStatus.FAILED -> {
            val icon = rememberDrawableBitmap(R.drawable.ic_file_download, sizeDp = 24)
            IconButton(
                onClick = onStart,
                modifier = modifier.size(48.dp),
            ) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = "Загрузка не удалась, повторить",
                        colorFilter = ColorFilter.tint(Color(0xFFCF6679)),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

/**
 * Сводный индикатор активных загрузок для шапки экрана:
 * «Скачивается: 2 • 45%» + скорость/ETA и тонкая полоса прогресса.
 */
@Composable
fun DownloadsSummaryBar(
    summary: DownloadsSummary,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val percent = summary.percent.coerceIn(0, 100)
    val rightText = buildList {
        if (summary.speedBytesPerSec > 0L) add(formatSpeed(summary.speedBytesPerSec))
        summary.etaSeconds?.let { add("~${formatEta(it)}") }
    }.filter { it.isNotBlank() }.joinToString(" • ")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Скачивается: ${summary.activeCount} • $percent%",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (rightText.isNotBlank()) {
                Text(
                    text = rightText,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = colors.accent,
            trackColor = colors.divider,
        )
    }
}
