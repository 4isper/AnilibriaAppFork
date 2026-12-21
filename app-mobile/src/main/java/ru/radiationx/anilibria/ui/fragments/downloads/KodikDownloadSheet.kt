package ru.radiationx.anilibria.ui.fragments.downloads

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.types.EpisodeId

/**
 * Состояние шита выбора качества для Kodik-серии.
 * [completedQuality] != null — серия уже скачана, показываем удаление.
 */
data class KodikDownloadSheetState(
    val episodeId: EpisodeId? = null,
    val embedLink: String = "",
    val episodeTitle: String = "",
    val loading: Boolean = true,
    val options: List<KodikDownloadOption> = emptyList(),
    val error: String? = null,
    val completedQuality: String? = null,
)

fun KodikStream.toDownloadOptions(): List<KodikDownloadOption> {
    return qualities.entries
        .sortedBy { it.key }
        .map { (qualityValue, url) ->
            KodikDownloadOption(
                qualityValue = qualityValue,
                quality = kodikQualityToPlayerQuality(qualityValue),
                label = "${qualityValue}p",
                url = url,
            )
        }
}

fun kodikQualityToPlayerQuality(qualityValue: Int): PlayerQuality = when {
    qualityValue >= 1000 -> PlayerQuality.FULLHD
    qualityValue >= 720 -> PlayerQuality.HD
    else -> PlayerQuality.SD
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KodikDownloadSheet(
    state: KodikDownloadSheetState,
    onDismiss: () -> Unit,
    onSelect: (KodikDownloadOption) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Text(
            text = state.episodeTitle.ifBlank { "Серия" },
            color = colors.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        when {
            state.completedQuality != null -> {
                SheetSubtitle("Скачано в качестве ${state.completedQuality} — доступно офлайн")
                KodikDownloadSheetRow(
                    iconRes = R.drawable.ic_baseline_delete_outline_24,
                    title = "Удалить загрузку",
                    tint = Color(0xFFCF6679),
                    onClick = onRemove,
                )
            }

            state.loading -> {
                SheetSubtitle("Получение потоков Kodik…")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = colors.accent,
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Подключение к плееру Kodik",
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                    )
                }
            }

            state.error != null -> {
                SheetSubtitle(state.error)
                KodikDownloadSheetRow(
                    iconRes = R.drawable.ic_baseline_delete_outline_24,
                    title = "Закрыть",
                    tint = colors.textSecondary,
                    onClick = onDismiss,
                )
            }

            state.options.isEmpty() -> {
                SheetSubtitle("Для этой серии нет доступных потоков Kodik")
            }

            else -> {
                SheetSubtitle("Выберите качество для скачивания")
                state.options.forEach { option ->
                    KodikDownloadSheetRow(
                        iconRes = option.quality.downloadQualityIconRes(),
                        title = option.label,
                        onClick = { onSelect(option) },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SheetSubtitle(text: String) {
    val colors = LocalAppComposeColors.current
    Text(
        text = text,
        color = colors.textSecondary,
        fontSize = 14.sp,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun KodikDownloadSheetRow(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
    tint: Color? = null,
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
                colorFilter = ColorFilter.tint(tint ?: colors.textPrimary),
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.size(16.dp))
        Text(
            text = title,
            color = tint ?: colors.textPrimary,
            fontSize = 16.sp,
        )
    }
}
