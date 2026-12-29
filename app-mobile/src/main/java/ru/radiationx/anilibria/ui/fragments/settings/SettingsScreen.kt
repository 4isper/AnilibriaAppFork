package ru.radiationx.anilibria.ui.fragments.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.apptheme.AppThemeMode
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsUsage
import ru.radiationx.anilibria.ui.fragments.downloads.formatDownloadsStorageSummary
import ru.radiationx.anilibria.utils.Utils
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.common.PlayerTransport

data class SettingsScreenState(
    val notificationsAll: Boolean = false,
    val episodesReverse: Boolean = false,
    val playerSkips: Boolean = true,
    val playerSkipsTimer: Boolean = true,
    val playerInactiveTimer: Boolean = false,
    val playerAutoplay: Boolean = true,
    val playerQuality: PlayerQuality = PlayerQuality.SD,
    val downloadQualityMode: DownloadQualityMode = DownloadQualityMode.ASK,
    val downloadParallelLimit: Int = 1,
    val playerTransport: PlayerTransport = PlayerTransport.OKHTTP,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val kodikToken: String = "",
    val downloadsUsage: DownloadsUsage = DownloadsUsage(),
    val cacheSizeBytes: Long = 0L,
    val cacheStatsText: String? = null,
    val versionName: String = "",
    val buildDate: String = "",
    val debug: Boolean = false,
)

private enum class SettingsSheet {
    Theme, Quality, DownloadQuality, DownloadParallel, Transport
}

@Composable
fun SettingsScreen(
    state: SettingsScreenState,
    onBackClick: () -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onTestNotificationClick: () -> Unit,
    onThemeSelect: (AppThemeMode) -> Unit,
    onEpisodesReverseChange: (Boolean) -> Unit,
    onQualitySelect: (PlayerQuality) -> Unit,
    onDownloadQualitySelect: (DownloadQualityMode) -> Unit,
    onDownloadParallelSelect: (Int) -> Unit,
    onPlayerSkipsChange: (Boolean) -> Unit,
    onPlayerSkipsTimerChange: (Boolean) -> Unit,
    onPlayerInactiveTimerChange: (Boolean) -> Unit,
    onPlayerAutoplayChange: (Boolean) -> Unit,
    onTransportSelect: (PlayerTransport) -> Unit,
    onKodikTokenChange: (String) -> Unit,
    onDownloadsClick: () -> Unit,
    onCacheClearClick: () -> Unit,
    onCheckUpdateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    var openedSheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    var showKodikTokenDialog by rememberSaveable { mutableStateOf(false) }
    var kodikTokenDraft by rememberSaveable { mutableStateOf("") }
    var showCacheDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        AlibriaToolbar(
            title = "Настройки",
            onBackClick = onBackClick,
            modifier = Modifier.background(colors.surface),
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            item { PreferenceShadow(top = false, bottom = true) }
            item { CategoryHeader("Уведомления") }
            item {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_baseline_notifications_24,
                    title = "Новые серии",
                    summary = "Проверять избранное раз в 6 часов и сообщать о новых сериях",
                    checked = state.notificationsAll,
                    onCheckedChange = onNotificationsChange,
                )
            }
            if (state.debug) {
                item {
                    SettingsClickRow(
                        title = "Проверить уведомление",
                        summary = "Показать тестовое уведомление (debug)",
                        onClick = onTestNotificationClick,
                    )
                }
            }

            item { PreferenceShadow(top = true, bottom = true) }
            item { CategoryHeader("Общие") }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_baseline_style_24,
                    title = stringResource(R.string.pref_title_theme_mode),
                    summary = stringResource(state.themeMode.titleRes()),
                    onClick = { openedSheet = SettingsSheet.Theme },
                )
            }
            item {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_baseline_sort_24,
                    title = "Обратный порядок серий",
                    summary = "Порядок серий при просмотре страницы релиза",
                    checked = state.episodesReverse,
                    onCheckedChange = onEpisodesReverseChange,
                )
            }

            item { PreferenceShadow(top = true, bottom = true) }
            item { CategoryHeader("Плеер") }
            item {
                SettingsClickRow(
                    iconRes = state.playerQuality.iconRes(),
                    title = stringResource(R.string.pref_quality),
                    summary = state.playerQuality.title(),
                    onClick = { openedSheet = SettingsSheet.Quality },
                )
            }
            item {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_skip_forward,
                    title = "Кнопки пропуска",
                    summary = "Показывать кнопки пропуска опенинга и эндинга",
                    checked = state.playerSkips,
                    onCheckedChange = onPlayerSkipsChange,
                )
            }
            item {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_av_timer,
                    title = "Пропуск опенинга по таймеру",
                    summary = "Автоматически пропускать опенинг и эндинг по таймеру",
                    checked = state.playerSkipsTimer,
                    onCheckedChange = onPlayerSkipsTimerChange,
                )
            }
            item {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_timer_outline,
                    title = "Таймер на бездействие",
                    summary = "Экран заблокируется, если бездействовать более 1ч",
                    checked = state.playerInactiveTimer,
                    onCheckedChange = onPlayerInactiveTimerChange,
                )
            }
            item {
                SettingsSwitchRow(
                    iconRes = R.drawable.ic_play_circle_outline,
                    title = "Автовоспроизведение",
                    summary = "Автоматически воспроизводить следующий эпизод",
                    checked = state.playerAutoplay,
                    onCheckedChange = onPlayerAutoplayChange,
                )
            }
            if (state.debug) {
                item {
                    SettingsClickRow(
                        iconRes = R.drawable.ic_baseline_cable_24,
                        title = stringResource(R.string.pref_transport),
                        summary = state.playerTransport.title(),
                        onClick = { openedSheet = SettingsSheet.Transport },
                    )
                }
            }

            item { PreferenceShadow(top = true, bottom = true) }
            item { CategoryHeader("Загрузки") }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_file_download,
                    title = "Качество загрузок",
                    summary = state.downloadQualityMode.summaryForRow(),
                    onClick = { openedSheet = SettingsSheet.DownloadQuality },
                )
            }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_file_download,
                    title = "Одновременно загрузок",
                    summary = state.downloadParallelLimit.parallelSummary(),
                    onClick = { openedSheet = SettingsSheet.DownloadParallel },
                )
            }

            item { PreferenceShadow(top = true, bottom = true) }
            item { CategoryHeader("Источник Kodik") }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_movie_24,
                    title = "API-токен Kodik",
                    summary = if (state.kodikToken.isBlank()) {
                        "Не задан — каталог и дополнительные озвучки Kodik недоступны. Нажмите, чтобы указать токен."
                    } else {
                        "Токен задан — каталог и дополнительные озвучки Kodik доступны"
                    },
                    onClick = {
                        kodikTokenDraft = state.kodikToken
                        showKodikTokenDialog = true
                    },
                )
            }

            item { PreferenceShadow(top = true, bottom = true) }
            item { CategoryHeader("Хранилище") }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_file_download,
                    title = "Скачанные тайтлы",
                    summary = formatDownloadsStorageSummary(state.downloadsUsage),
                    onClick = onDownloadsClick,
                )
            }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_cache_24,
                    title = "Кэш",
                    summary = buildString {
                        append(
                            if (state.cacheSizeBytes > 0L) {
                                "Занято: ${Utils.readableFileSize(state.cacheSizeBytes)}"
                            } else {
                                "Пусто"
                            }
                        )
                        if (state.debug && !state.cacheStatsText.isNullOrBlank()) {
                            append("\n")
                            append(state.cacheStatsText)
                        }
                    },
                    onClick = { showCacheDialog = true },
                )
            }

            item { PreferenceShadow(top = true, bottom = true) }
            item { CategoryHeader("О программе") }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_info_outline,
                    title = stringResource(R.string.app_name),
                    summary = "Версия ${state.versionName} (${state.buildDate})",
                    onClick = null,
                )
            }
            item {
                SettingsClickRow(
                    iconRes = R.drawable.ic_baseline_get_app_24,
                    title = "Проверить обновления",
                    onClick = onCheckUpdateClick,
                )
            }
            item { PreferenceShadow(top = true, bottom = false) }
        }
    }

    when (openedSheet) {
        SettingsSheet.Theme -> SettingsRadioSheet(
            title = stringResource(R.string.pref_title_theme_mode),
            onDismiss = { openedSheet = null },
        ) {
            AppThemeMode.entries.forEach { mode ->
                SettingsRadioOption(
                    title = stringResource(mode.titleRes()),
                    selected = mode == state.themeMode,
                    onClick = {
                        onThemeSelect(mode)
                        openedSheet = null
                    },
                )
            }
        }

        SettingsSheet.Quality -> SettingsRadioSheet(
            title = stringResource(R.string.pref_quality),
            onDismiss = { openedSheet = null },
        ) {
            PlayerQuality.entries.forEach { quality ->
                SettingsRadioOption(
                    iconRes = quality.iconRes(),
                    title = quality.title(),
                    selected = quality == state.playerQuality,
                    onClick = {
                        onQualitySelect(quality)
                        openedSheet = null
                    },
                )
            }
        }

        SettingsSheet.DownloadQuality -> SettingsRadioSheet(
            title = "Качество загрузок",
            onDismiss = { openedSheet = null },
        ) {
            DownloadQualityMode.entries.forEach { mode ->
                SettingsRadioOption(
                    iconRes = mode.optionIconRes(),
                    title = mode.title(),
                    summary = mode.summary(),
                    selected = mode == state.downloadQualityMode,
                    onClick = {
                        onDownloadQualitySelect(mode)
                        openedSheet = null
                    },
                )
            }
        }

        SettingsSheet.DownloadParallel -> SettingsRadioSheet(
            title = "Одновременно загрузок",
            onDismiss = { openedSheet = null },
        ) {
            (1..3).forEach { limit ->
                SettingsRadioOption(
                    title = limit.toString(),
                    summary = limit.parallelOptionSummary(),
                    selected = limit == state.downloadParallelLimit,
                    onClick = {
                        onDownloadParallelSelect(limit)
                        openedSheet = null
                    },
                )
            }
        }

        SettingsSheet.Transport -> SettingsRadioSheet(
            title = stringResource(R.string.pref_transport),
            onDismiss = { openedSheet = null },
        ) {
            PlayerTransport.entries.forEach { transport ->
                SettingsRadioOption(
                    title = transport.title(),
                    selected = transport == state.playerTransport,
                    onClick = {
                        onTransportSelect(transport)
                        openedSheet = null
                    },
                )
            }
        }

        null -> Unit
    }

    if (showKodikTokenDialog) {
        KodikTokenDialog(
            value = kodikTokenDraft,
            onValueChange = { kodikTokenDraft = it },
            onDismiss = { showKodikTokenDialog = false },
            onSave = {
                onKodikTokenChange(kodikTokenDraft.trim())
                showKodikTokenDialog = false
            },
        )
    }
    if (showCacheDialog) {
        CacheClearDialog(
            onDismiss = { showCacheDialog = false },
            onConfirm = {
                showCacheDialog = false
                onCacheClearClick()
            },
        )
    }
}

@Composable
private fun KodikTokenDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.divider),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "API-токен Kodik",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Токен нужен для каталога, поиска и подбора дополнительных озвучек Kodik. По умолчанию используется встроенный публичный токен — здесь можно указать свой.",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    placeholder = { Text("Вставьте токен", color = colors.textSecondary, fontSize = 14.sp) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отмена", color = colors.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onSave) {
                        Text("Сохранить", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CacheClearDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.divider),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Очистить кэш?",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Будут удалены кэш плеера, изображений и временные файлы. Скачанные серии и настройки не затрагиваются.",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отмена", color = colors.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onConfirm) {
                        Text("Очистить", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryHeader(title: String) {
    val colors = LocalAppComposeColors.current
    Text(
        text = title,
        color = colors.accent,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
    )
}

@Composable
private fun PreferenceShadow(top: Boolean, bottom: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val lineColor = Color(0x11000000)
        if (top) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(lineColor)
            )
        }
        if (bottom) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.BottomCenter)
                    .background(lineColor)
            )
        }
    }
}

@Composable
private fun SettingsClickRow(
    title: String,
    iconRes: Int? = null,
    summary: String? = null,
    onClick: (() -> Unit)?,
) {
    PreferenceRow(
        iconRes = iconRes,
        title = title,
        summary = summary,
        onClick = onClick,
    )
}

@Composable
private fun SettingsSwitchRow(
    iconRes: Int? = null,
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    PreferenceRow(
        iconRes = iconRes,
        title = title,
        summary = summary,
        onClick = { onCheckedChange(!checked) },
    ) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                checkedBorderColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.background,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}

@Composable
private fun PreferenceRow(
    iconRes: Int?,
    title: String,
    summary: String?,
    onClick: (() -> Unit)?,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LocalAppComposeColors.current
    val baseModifier = Modifier
        .fillMaxWidth()
        .background(colors.surface)
    val clickableModifier = if (onClick != null) {
        baseModifier.clickable(onClick = onClick)
    } else {
        baseModifier
    }
    Row(
        modifier = clickableModifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 48.dp)
                .padding(end = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (iconRes != null) {
                val bitmap = rememberDrawableBitmap(iconRes, sizeDp = 24)
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 16.dp)
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!summary.isNullOrEmpty()) {
                Text(
                    text = summary,
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    maxLines = 10,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 16.dp)) {
                trailing()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsRadioSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 18.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        )
        content()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsRadioOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    iconRes: Int? = null,
    summary: String? = null,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            val bitmap = rememberDrawableBitmap(iconRes, sizeDp = 24)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.size(12.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.sp,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.accent,
                unselectedColor = colors.textSecondary,
            ),
        )
    }
}

private fun AppThemeMode.titleRes(): Int = when (this) {
    AppThemeMode.LIGHT -> R.string.pref_value_theme_mode_light
    AppThemeMode.DARK -> R.string.pref_value_theme_mode_dark
    AppThemeMode.SYSTEM -> R.string.pref_value_theme_mode_system
}

private fun PlayerQuality.title(): String = when (this) {
    PlayerQuality.SD -> "480p"
    PlayerQuality.HD -> "720p"
    PlayerQuality.FULLHD -> "1080p"
}

private fun PlayerQuality.iconRes(): Int = when (this) {
    PlayerQuality.SD -> R.drawable.ic_quality_sd_base
    PlayerQuality.HD -> R.drawable.ic_quality_hd_base
    PlayerQuality.FULLHD -> R.drawable.ic_quality_full_hd_base
}

private fun Int.parallelSummary(): String = when (this) {
    1 -> "1 (по очереди)"
    else -> "$this одновременно"
}

private fun Int.parallelOptionSummary(): String = when (this) {
    1 -> "По очереди — экономит трафик и память"
    2 -> "Две серии одновременно"
    else -> "Три серии одновременно"
}

private fun DownloadQualityMode.title(): String = when (this) {
    DownloadQualityMode.ASK -> "Спрашивать каждый раз"
    DownloadQualityMode.SD -> "480p"
    DownloadQualityMode.HD -> "720p"
    DownloadQualityMode.FULLHD -> "1080p"
}

private fun DownloadQualityMode.summary(): String = when (this) {
    DownloadQualityMode.ASK -> "Показывать выбор качества при каждом скачивании"
    DownloadQualityMode.SD -> "Скачивать сразу в 480p (минимальный размер)"
    DownloadQualityMode.HD -> "Скачивать сразу в 720p"
    DownloadQualityMode.FULLHD -> "Скачивать сразу в 1080p (если доступно)"
}

private fun DownloadQualityMode.summaryForRow(): String = when (this) {
    DownloadQualityMode.ASK -> "Спрашивать каждый раз"
    DownloadQualityMode.SD, DownloadQualityMode.HD, DownloadQualityMode.FULLHD ->
        "Скачивать в ${title()} без вопросов"
}

private fun DownloadQualityMode.optionIconRes(): Int? = when (this) {
    DownloadQualityMode.ASK -> null
    DownloadQualityMode.SD -> R.drawable.ic_quality_sd_base
    DownloadQualityMode.HD -> R.drawable.ic_quality_hd_base
    DownloadQualityMode.FULLHD -> R.drawable.ic_quality_full_hd_base
}

private fun PlayerTransport.title(): String = when (this) {
    PlayerTransport.SYSTEM -> "Системный"
    PlayerTransport.OKHTTP -> "OkHttp"
    PlayerTransport.CRONET -> "Cronet"
}

@Preview(showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun SettingsScreenPreview() {
    AppComposeTheme {
        SettingsScreen(
            state = SettingsScreenState(
                notificationsAll = true,
                playerQuality = PlayerQuality.HD,
                themeMode = AppThemeMode.DARK,
                versionName = "2.14.2-fork.2",
                buildDate = "19 декабря 2026 г.",
                downloadsUsage = DownloadsUsage(
                    releasesCount = 2,
                    episodesCount = 7,
                    totalBytes = 3L * 1024L * 1024L * 1024L,
                ),
                debug = true,
            ),
            onBackClick = {},
            onNotificationsChange = {},
            onTestNotificationClick = {},
            onThemeSelect = {},
            onEpisodesReverseChange = {},
            onQualitySelect = {},
            onPlayerSkipsChange = {},
            onPlayerSkipsTimerChange = {},
            onPlayerInactiveTimerChange = {},
            onPlayerAutoplayChange = {},
            onTransportSelect = {},
            onDownloadQualitySelect = {},
            onDownloadParallelSelect = {},
            onKodikTokenChange = {},
            onDownloadsClick = {},
            onCacheClearClick = {},
            onCheckUpdateClick = {},
        )
    }
}
