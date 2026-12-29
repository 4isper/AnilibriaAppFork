package ru.radiationx.anilibria.ui.activities.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.activities.player.models.LoadingState
import ru.radiationx.anilibria.ui.activities.player.models.PlayerData
import ru.radiationx.anilibria.ui.activities.player.models.PlayerDataState
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.media.mobile.PlayerView
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Экран плеера целиком на Compose: сам [PlayerView] (media-mobile) остаётся
 * AndroidView, а оверлеи (тулбар, загрузка/ошибка, настройки, плейлист) — Compose.
 */
@Composable
fun PlayerScreen(
    playerView: PlayerView,
    loadingState: LoadingState<PlayerDataState>,
    settingsState: PlayerSettingsState?,
    playlistData: PlayerData?,
    currentEpisodeId: EpisodeId?,
    showSettings: Boolean,
    showPlaylist: Boolean,
    onDismissSettings: () -> Unit,
    onDismissPlaylist: () -> Unit,
    onBackClick: () -> Unit,
    onPlaylistClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onQualitySelected: (PlayerQuality) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onSkipsSelected: (Boolean) -> Unit,
    onSkipsTimerSelected: (Boolean) -> Unit,
    onInactiveTimerSelected: (Boolean) -> Unit,
    onAutoplaySelected: (Boolean) -> Unit,
    onEpisodeSelected: (EpisodeId) -> Unit,
    onWebPlayerClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val playerVisible by playerView.uiShowState.collectAsStateWithLifecycle()
    val loading = loadingState.loading
    val error = loadingState.error
    val loadingVisible = loading || error != null
    val uiVisible = loadingVisible || playerVisible

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { playerView },
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = uiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            PlayerToolbar(
                title = loadingState.data?.title.orEmpty(),
                subtitle = loadingState.data?.episodeTitle.orEmpty(),
                onBackClick = onBackClick,
                onPlaylistClick = onPlaylistClick,
            )
        }

        if (loadingVisible) {
            PlayerLoadingOverlay(
                loading = loading,
                errorMessage = error?.message,
                onRetry = onRefreshClick,
                onWebPlayerClick = onWebPlayerClick,
            )
        }

        if (showSettings && settingsState != null) {
            PlayerSettingsSheet(
                state = settingsState,
                onDismiss = onDismissSettings,
                onQualitySelected = onQualitySelected,
                onSpeedSelected = onSpeedSelected,
                onSkipsSelected = onSkipsSelected,
                onSkipsTimerSelected = onSkipsTimerSelected,
                onInactiveTimerSelected = onInactiveTimerSelected,
                onAutoplaySelected = onAutoplaySelected,
            )
        }

        if (showPlaylist) {
            PlayerPlaylistSheet(
                data = playlistData,
                currentEpisodeId = currentEpisodeId,
                onEpisodeSelected = onEpisodeSelected,
                onDismiss = onDismissPlaylist,
            )
        }
    }
}

@Composable
private fun PlayerToolbar(
    title: String,
    subtitle: String,
    onBackClick: () -> Unit,
    onPlaylistClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(insets)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(56.dp)
                    .semantics { contentDescription = "Назад" },
            ) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp, end = 4.dp, top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (title.isNotEmpty()) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = colors.textPrimary.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onPlaylistClick,
                modifier = Modifier
                    .size(56.dp)
                    .semantics { contentDescription = "Плейлист" },
            ) {
                val icon = rememberDrawableBitmap(R.drawable.ic_playlist_play_24, sizeDp = 24)
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerLoadingOverlay(
    loading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onWebPlayerClick: (() -> Unit)? = null,
) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x60000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (errorMessage != null) {
                Text(
                    text = "Ошибка загрузки данных",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 360.dp),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                ) {
                    Text(text = "Обновить".uppercase(), fontSize = 14.sp)
                }
                if (onWebPlayerClick != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onWebPlayerClick) {
                        Text(
                            text = "Открыть в веб-плеере",
                            color = colors.accent,
                            fontSize = 13.sp,
                        )
                    }
                }
                if (loading) {
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(72.dp),
                    color = colors.textPrimary,
                    trackColor = Color.Transparent,
                    strokeWidth = 4.dp,
                )
            }
        }
    }
}

private enum class SettingsPage {
    ROOT, QUALITY, SPEED, SKIPS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSettingsSheet(
    state: PlayerSettingsState,
    onDismiss: () -> Unit,
    onQualitySelected: (PlayerQuality) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onSkipsSelected: (Boolean) -> Unit,
    onSkipsTimerSelected: (Boolean) -> Unit,
    onInactiveTimerSelected: (Boolean) -> Unit,
    onAutoplaySelected: (Boolean) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    var page by remember { mutableStateOf(SettingsPage.ROOT) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            SettingsToolbar(
                title = when (page) {
                    SettingsPage.ROOT -> "Настройки плеера"
                    SettingsPage.QUALITY -> "Качество"
                    SettingsPage.SPEED -> "Скорость"
                    SettingsPage.SKIPS -> "Опенинг и эндинг"
                },
                onBackClick = if (page != SettingsPage.ROOT) {
                    { page = SettingsPage.ROOT }
                } else {
                    null
                },
                onCloseClick = onDismiss,
            )
            when (page) {
                SettingsPage.ROOT -> {
                    SettingsNavRow(
                        iconRes = state.currentQuality.toIcRes(),
                        title = "Качество",
                        value = state.currentQuality.toValue(),
                        onClick = { page = SettingsPage.QUALITY },
                    )
                    SettingsNavRow(
                        iconRes = R.drawable.ic_play_speed,
                        title = "Скорость",
                        value = state.currentSpeed.toSpeedValue(),
                        onClick = { page = SettingsPage.SPEED },
                    )
                    SettingsNavRow(
                        iconRes = R.drawable.ic_skip_forward,
                        title = "Опенинг и эндинг",
                        onClick = { page = SettingsPage.SKIPS },
                    )
                    SettingsSwitchRow(
                        iconRes = R.drawable.ic_timer_outline,
                        title = "Таймер на бездействие",
                        subtitle = "Отсчитывает 1 час",
                        checked = state.inactiveTimerEnabled,
                        onToggle = { onInactiveTimerSelected(!state.inactiveTimerEnabled) },
                    )
                    SettingsSwitchRow(
                        iconRes = R.drawable.ic_play_circle_outline,
                        title = "Автовоспроизведение",
                        checked = state.autoplayEnabled,
                        onToggle = { onAutoplaySelected(!state.autoplayEnabled) },
                    )
                }

                SettingsPage.QUALITY -> {
                    state.availableQualities
                        .sortedBy { it.ordinal }
                        .forEach { quality ->
                            val selected = quality == state.currentQuality
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onQualitySelected(quality)
                                        page = SettingsPage.ROOT
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIcon(quality.toIcRes())
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    text = quality.toValue(),
                                    color = colors.textPrimary,
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f),
                                )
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
                }

                SettingsPage.SPEED -> {
                    SpeedSettingsContent(
                        currentSpeed = state.currentSpeed,
                        onSpeedSelected = onSpeedSelected,
                    )
                }

                SettingsPage.SKIPS -> {
                    SettingsSwitchRow(
                        iconRes = R.drawable.ic_skip_forward,
                        title = "Кнопки пропуска",
                        checked = state.skipsEnabled,
                        onToggle = { onSkipsSelected(!state.skipsEnabled) },
                    )
                    SettingsSwitchRow(
                        iconRes = R.drawable.ic_av_timer,
                        title = "Автопропуск через 5 сек.",
                        checked = state.skipsTimerEnabled,
                        onToggle = { onSkipsTimerSelected(!state.skipsTimerEnabled) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsToolbar(
    title: String,
    onBackClick: (() -> Unit)?,
    onCloseClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = if (onBackClick == null) 8.dp else 0.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBackClick != null) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.semantics { contentDescription = "Назад" },
            ) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (onBackClick == null) 8.dp else 4.dp),
        )
        IconButton(
            onClick = onCloseClick,
            modifier = Modifier.semantics { contentDescription = "Закрыть" },
        ) {
            Icon(
                imageVector = AppIcons.Close,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SettingsIcon(iconRes: Int) {
    val icon = rememberDrawableBitmap(iconRes, sizeDp = 24)
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
    } else {
        Spacer(Modifier.size(24.dp))
    }
}

@Composable
private fun SettingsNavRow(
    iconRes: Int,
    title: String,
    value: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIcon(iconRes)
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = colors.textSecondary,
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        val chevron = rememberDrawableBitmap(R.drawable.ic_chevron_right, sizeDp = 24)
        if (chevron != null) {
            Image(
                bitmap = chevron,
                contentDescription = null,
                colorFilter = ColorFilter.tint(colors.textSecondary),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    iconRes: Int,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIcon(iconRes)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 16.sp,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.divider,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}

@Composable
private fun SpeedSettingsContent(
    currentSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    var speed by remember {
        mutableStateOf(currentSpeed.coerceIn(SpeedMin, SpeedMax))
    }
    var lastSent by remember { mutableStateOf(currentSpeed) }
    LaunchedEffect(speed) {
        if (abs(speed - lastSent) > 0.001f) {
            delay(300)
            lastSent = speed
            onSpeedSelected(speed)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = speed.toSpeedValue(),
            color = colors.textPrimary,
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { speed = adjustSpeed(speed, -SpeedStep) },
                modifier = Modifier.size(48.dp),
            ) {
                val icon = rememberDrawableBitmap(R.drawable.ic_baseline_remove_24, sizeDp = 24)
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = "Уменьшить скорость",
                        colorFilter = ColorFilter.tint(colors.textPrimary),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Slider(
                value = speed,
                onValueChange = { raw -> speed = snapSpeed(raw) },
                valueRange = SpeedMin..SpeedMax,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.divider,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            )
            IconButton(
                onClick = { speed = adjustSpeed(speed, SpeedStep) },
                modifier = Modifier.size(48.dp),
            ) {
                val icon = rememberDrawableBitmap(R.drawable.ic_baseline_add_24, sizeDp = 24)
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = "Увеличить скорость",
                        colorFilter = ColorFilter.tint(colors.textPrimary),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SpeedPresets.forEach { preset ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable { speed = preset }
                        .semantics { contentDescription = presetLabel(preset) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = presetLabel(preset),
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerPlaylistSheet(
    data: PlayerData?,
    currentEpisodeId: EpisodeId?,
    onEpisodeSelected: (EpisodeId) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        if (data == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = colors.accent,
                    strokeWidth = 3.dp,
                )
            }
        } else {
            val entries = remember(data, currentEpisodeId) {
                buildPlaylistEntries(data, currentEpisodeId)
            }
            val playingIndex = entries.indexOfFirst {
                it is PlaylistEntry.EpisodeItem && it.episode.id == currentEpisodeId
            }
            val listState = rememberLazyListState()
            LaunchedEffect(entries) {
                if (playingIndex >= 0) {
                    listState.scrollToItem(playingIndex)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
            ) {
                itemsIndexed(
                    items = entries,
                    key = { index, entry ->
                        when (entry) {
                            is PlaylistEntry.SectionItem -> "section_${entry.title}_$index"
                            is PlaylistEntry.EpisodeItem -> "episode_${entry.episode.id}_$index"
                        }
                    },
                ) { _, entry ->
                    when (entry) {
                        is PlaylistEntry.SectionItem -> PlaylistSectionHeader(entry.title)
                        is PlaylistEntry.EpisodeItem -> PlaylistEpisodeRow(
                            episode = entry.episode,
                            isPlaying = entry.isPlaying,
                            onClick = { onEpisodeSelected(entry.episode.id) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private sealed interface PlaylistEntry {
    data class SectionItem(val title: String) : PlaylistEntry
    data class EpisodeItem(val episode: Episode, val isPlaying: Boolean) : PlaylistEntry
}

private fun buildPlaylistEntries(
    data: PlayerData,
    currentEpisodeId: EpisodeId?,
): List<PlaylistEntry> {
    val entries = mutableListOf<PlaylistEntry>()
    val isSingle = data.releases.size <= 1
    data.releases.forEach { release ->
        if (!isSingle) {
            entries.add(PlaylistEntry.SectionItem(release.name))
        }
        release.episodes.forEach { episode ->
            entries.add(
                PlaylistEntry.EpisodeItem(
                    episode = episode,
                    isPlaying = episode.id == currentEpisodeId,
                )
            )
        }
    }
    return entries
}

@Composable
private fun PlaylistSectionHeader(title: String) {
    val colors = LocalAppComposeColors.current
    Text(
        text = title,
        color = colors.textPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun PlaylistEpisodeRow(
    episode: Episode,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPlaying) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
            Spacer(Modifier.width(16.dp))
        }
        Text(
            text = episode.title.orEmpty(),
            color = colors.textPrimary,
            fontSize = 16.sp,
        )
    }
}

private const val SpeedMin = 0.25f
private const val SpeedMax = 2.0f
private const val SpeedStep = 0.05f
private val SpeedPresets = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

private fun snapSpeed(raw: Float): Float {
    val steps = ((raw - SpeedMin) / SpeedStep).roundToInt()
    val value = SpeedMin + steps * SpeedStep
    return value.coerceIn(SpeedMin, SpeedMax)
}

private fun adjustSpeed(current: Float, delta: Float): Float {
    return (current + delta).coerceIn(SpeedMin, SpeedMax)
        .let { (it / SpeedStep).roundToInt() * SpeedStep }
        .coerceIn(SpeedMin, SpeedMax)
}

private fun presetLabel(preset: Float): String = when (preset) {
    1.0f -> "1.0"
    1.25f -> "1.25"
    1.5f -> "1.5"
    1.75f -> "1.75"
    else -> "2.0"
}

private fun Float.toSpeedValue(): String {
    if (abs(this - 1.0f) < 0.001f) {
        return "Нормальная"
    }
    return String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.') + "x"
}

private fun PlayerQuality.toValue(): String = when (this) {
    PlayerQuality.SD -> "480p"
    PlayerQuality.HD -> "720p"
    PlayerQuality.FULLHD -> "1080p"
}

private fun PlayerQuality.toIcRes(): Int = when (this) {
    PlayerQuality.SD -> R.drawable.ic_quality_sd_base
    PlayerQuality.HD -> R.drawable.ic_quality_hd_base
    PlayerQuality.FULLHD -> R.drawable.ic_quality_full_hd_base
}
