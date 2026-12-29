package ru.radiationx.anilibria.ui.fragments.kodik

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.common.EpisodeWatchState
import ru.radiationx.anilibria.ui.common.toWatchState
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.AppLoadingIndicator
import ru.radiationx.anilibria.ui.compose.AppPlaceholder
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.compose.rememberUrlImage
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadControl
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheet
import ru.radiationx.anilibria.ui.fragments.downloads.BatchSelectionBar
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsSummaryBar
import ru.radiationx.anilibria.ui.fragments.downloads.EpisodeDownloadUi
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheet
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds

@Composable
fun KodikDetailScreen(
    state: KodikDetailScreenState,
    listState: LazyListState,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    onTranslationSelect: (String) -> Unit,
    onPlay: (link: String, episodeTitle: String) -> Unit,
    onDownloadClick: (link: String, episodeTitle: String) -> Unit,
    onDownloadCancel: (link: String) -> Unit,
    onDownloadSelect: (KodikDownloadOption) -> Unit,
    onDownloadRemove: () -> Unit,
    onDownloadDismiss: () -> Unit,
    onBatchDownloadClick: (List<KodikEpisodeUi>) -> Unit,
    onBatchDownloadDismiss: () -> Unit,
    onBatchDownloadSelect: (PlayerQuality) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val topInsets = WindowInsets.safeDrawing.only(
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    )
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    val selectedForDownload = remember { mutableStateMapOf<String, Boolean>() }
    val activeTranslation = state.translations.firstOrNull { it.key == state.selectedTranslationKey }
        ?: state.translations.firstOrNull()
    val batchDownloadable = activeTranslation?.episodes.orEmpty()
    val batchSelected = batchDownloadable.filter { selectedForDownload[it.key] == true }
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
                title = state.title.ifBlank { "Kodik" },
                onBackClick = onBackClick,
            )
        }
        state.downloadSummary?.let { summary ->
            DownloadsSummaryBar(summary = summary)
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppLoadingIndicator()
            }

            state.error != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AppPlaceholder(
                    iconRes = R.drawable.ic_movie_24,
                    title = "Не удалось открыть тайтл",
                    description = state.error,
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

            state.translations.isEmpty() -> AppPlaceholder(
                iconRes = R.drawable.ic_movie_24,
                title = "Тайтл не найден",
                description = "Kodik не вернул озвучки для этого тайтла",
                modifier = Modifier.padding(top = 48.dp),
            )

            else -> {
                val selected = state.translations.firstOrNull {
                    it.key == state.selectedTranslationKey
                } ?: state.translations.first()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "header") {
                        KodikTitleHeader(state = state)
                    }
                    if (state.translations.size > 1) {
                        item(key = "translations") {
                            KodikTranslationsRow(
                                translations = state.translations,
                                selectedKey = selected.key,
                                onSelect = { key ->
                                    if (selectionMode) {
                                        selectionMode = false
                                        selectedForDownload.clear()
                                    }
                                    onTranslationSelect(key)
                                },
                            )
                        }
                    } else {
                        item(key = "translation_single") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Озвучка: ${selected.title}",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!selected.quality.isNullOrBlank()) {
                                    Text(
                                        text = selected.quality,
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                    if (selected.episodes.isNotEmpty() && !selectionMode) {
                        item(key = "batch_actions") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface)
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = {
                                        selectedForDownload.clear()
                                        selectionMode = true
                                    }
                                ) {
                                    Text(
                                        text = "Выбрать",
                                        color = colors.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                TextButton(onClick = { onBatchDownloadClick(selected.episodes) }) {
                                    Text(
                                        text = "Скачать все",
                                        color = colors.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    val singleLink = selected.singleLink
                    if (selected.episodes.isEmpty() && singleLink != null) {
                        item(key = "single_play") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface)
                                    .padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { onPlay(singleLink, state.title) },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                ) {
                                    Text("Смотреть".uppercase(), fontSize = 14.sp)
                                }
                                DownloadControl(
                                    state = state.downloads[KodikPlayIds.episodeId(singleLink, state.releaseId)],
                                    onStart = { onDownloadClick(singleLink, state.title) },
                                    onCancel = { onDownloadCancel(singleLink) },
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = selected.episodes,
                            key = { _, episode -> episode.key },
                        ) { index, episode ->
                            val episodeId = KodikPlayIds.episodeId(episode.link, state.releaseId)
                            KodikEpisodeRow(
                                title = episode.title,
                                isEven = index % 2 == 0,
                                download = state.downloads[episodeId],
                                watch = state.playback[episodeId.id].toWatchState(),
                                selectionMode = selectionMode,
                                selected = selectedForDownload[episode.key] == true,
                                onClick = {
                                    if (selectionMode) {
                                        if (selectedForDownload[episode.key] == true) {
                                            selectedForDownload.remove(episode.key)
                                        } else {
                                            selectedForDownload[episode.key] = true
                                        }
                                    } else {
                                        onPlay(episode.link, episode.title)
                                    }
                                },
                                onDownloadClick = { onDownloadClick(episode.link, episode.title) },
                                onDownloadCancel = { onDownloadCancel(episode.link) },
                            )
                        }
                    }
                    if (selectionMode) {
                        item(key = "selection_space") { Spacer(Modifier.height(64.dp)) }
                    }
                    item(key = "bottom_space") { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
        if (selectionMode && batchDownloadable.isNotEmpty()) {
            BatchSelectionBar(
                selectedCount = batchSelected.size,
                totalCount = batchDownloadable.size,
                allSelected = batchDownloadable.isNotEmpty() && batchSelected.size == batchDownloadable.size,
                onCancel = {
                    selectionMode = false
                    selectedForDownload.clear()
                },
                onToggleAll = {
                    if (batchDownloadable.isNotEmpty() && batchSelected.size == batchDownloadable.size) {
                        selectedForDownload.clear()
                    } else {
                        batchDownloadable.forEach { selectedForDownload[it.key] = true }
                    }
                },
                onDownload = {
                    val selectedEpisodes = batchSelected
                    selectionMode = false
                    selectedForDownload.clear()
                    if (selectedEpisodes.isNotEmpty()) onBatchDownloadClick(selectedEpisodes)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        }
    }
    state.downloadSheet?.let { sheet ->
        KodikDownloadSheet(
            state = sheet,
            onDismiss = onDownloadDismiss,
            onSelect = onDownloadSelect,
            onRemove = onDownloadRemove,
        )
    }
    state.batchDownloadSheet?.let { sheet ->
        BatchDownloadSheet(
            state = sheet,
            onDismiss = onBatchDownloadDismiss,
            onSelect = onBatchDownloadSelect,
        )
    }
}

@Composable
private fun KodikTitleHeader(state: KodikDetailScreenState) {
    val colors = LocalAppComposeColors.current
    var expanded by rememberSaveable(state.title) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(204.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.imageBackground),
            contentAlignment = Alignment.Center,
        ) {
            val image = rememberUrlImage(state.poster.orEmpty())
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val placeholder = rememberDrawableBitmap(R.drawable.ic_movie_24, sizeDp = 48)
                if (placeholder != null) {
                    Image(
                        bitmap = placeholder,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = state.title,
            color = colors.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!state.titleOrig.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.titleOrig,
                color = colors.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val meta = buildList {
            state.kind?.let { add(kodikKindLabel(it)) }
            state.status?.let { add(kodikStatusLabel(it)) }
            state.year?.let { add(it.toString()) }
            state.rating?.let { add("★ " + formatKodikRating(it)) }
            state.episodesCount?.let { add("$it эп.") }
        }.filter { it.isNotBlank() }.joinToString(" • ")
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = meta,
                color = colors.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.genres.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.genres.joinToString(", "),
                color = colors.accent,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (state.studios.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Студия: " + state.studios.joinToString(", "),
                color = colors.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!state.description.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            val description = remember(state.description) {
                AnnotatedString.fromHtml(state.description.orEmpty())
            }
            Text(
                text = description,
                color = colors.textPrimary,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 7,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
            )
            Text(
                text = if (expanded) "Свернуть" else "Раскрыть",
                color = colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clickable { expanded = !expanded },
            )
        }
    }
}

@Composable
private fun KodikTranslationsRow(
    translations: List<KodikTranslationTab>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        translations.forEach { translation ->
            val selected = translation.key == selectedKey
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) colors.accent else colors.surface,
                border = BorderStroke(1.dp, if (selected) colors.accent else colors.outline),
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .clickable { onSelect(translation.key) },
            ) {
                Text(
                    text = translation.title,
                    color = if (selected) colors.onAccent else colors.textPrimary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun KodikEpisodeRow(
    title: String,
    isEven: Boolean,
    download: EpisodeDownloadUi?,
    watch: EpisodeWatchState = EpisodeWatchState(),
    onClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onDownloadCancel: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isEven) colors.surface else colors.episodeEven)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Checkbox(
                checked = selected,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.accent,
                    uncheckedColor = colors.textSecondary,
                ),
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp)
        ) {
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
                    text = title,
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
        }
        if (!selectionMode) {
            DownloadControl(
                state = download,
                onStart = onDownloadClick,
                onCancel = onDownloadCancel,
            )
            Text(
                text = "Смотреть",
                color = colors.accent,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier.padding(start = 4.dp, end = 8.dp),
            )
        }
    }
}

private fun kodikKindLabel(kind: String): String = when (kind.lowercase()) {
    "tv" -> "ТВ-сериал"
    "movie" -> "Фильм"
    "ova" -> "OVA"
    "ona" -> "ONA"
    "special", "tv_special" -> "Спешл"
    "music" -> "Клип"
    else -> kind
}

private fun kodikStatusLabel(status: String): String = when (status.lowercase()) {
    "ongoing" -> "Онгоинг"
    "released" -> "Вышло"
    "anons" -> "Анонс"
    else -> status
}
