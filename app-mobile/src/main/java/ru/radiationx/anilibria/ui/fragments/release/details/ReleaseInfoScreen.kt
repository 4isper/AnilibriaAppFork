package ru.radiationx.anilibria.ui.fragments.release.details

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.DonationCardItemState
import ru.radiationx.anilibria.ui.adapters.release.detail.EpisodeControlPlace
import ru.radiationx.anilibria.ui.compose.AppIcons
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.ReleaseHead
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheet
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.BatchSelectionBar
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadControl
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsSummaryBar
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheet
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.downloadQualityIconRes
import ru.radiationx.anilibria.ui.fragments.downloads.downloadQualityLabel
import ru.radiationx.anilibria.ui.fragments.downloads.qualityText
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.data.offline.OfflineDownloadStatus
import kotlinx.coroutines.flow.Flow

@Composable
fun ReleaseInfoScreen(
    screenState: ReleaseDetailScreenState,
    listState: LazyListState,
    header: (@Composable () -> Unit)? = null,
    onLinkClick: (String) -> Unit,
    onGenreClick: (String, String) -> Unit,
    onFavClick: () -> Unit,
    onScheduleClick: (Int) -> Unit,
    onDescriptionExpandClick: () -> Unit,
    onEpisodeClick: (ReleaseEpisodeItemState, PlayerQuality?) -> Unit,
    onEpisodeLongClick: (ReleaseEpisodeItemState) -> Unit,
    onEpisodeDownloadClick: (ReleaseEpisodeItemState, PlayerQuality) -> Unit,
    onEpisodeDownloadCancel: (ReleaseEpisodeItemState) -> Unit,
    onEpisodeDownloadRemove: (ReleaseEpisodeItemState) -> Unit,
    onEpisodeDownloadResume: (ReleaseEpisodeItemState) -> Unit,
    onEpisodeDownloadQuickClick: (ReleaseEpisodeItemState) -> Unit,
    downloadQualityMode: DownloadQualityMode,
    kodikDownloadSheet: KodikDownloadSheetState?,
    onKodikDownloadClick: (ReleaseEpisodeItemState) -> Unit,
    onKodikDownloadDismiss: () -> Unit,
    onKodikDownloadSelect: (KodikDownloadOption) -> Unit,
    batchDownloadSheet: BatchDownloadSheetState?,
    onBatchDownloadClick: (List<ReleaseEpisodeItemState>) -> Unit,
    onBatchDownloadDismiss: () -> Unit,
    onBatchDownloadSelect: (PlayerQuality) -> Unit,
    onEpisodeTabClick: (String) -> Unit,
    onTorrentCancelClick: (TorrentId) -> Unit,
    onWatchWebClick: () -> Unit,
    onWatchAllClick: (EpisodeControlPlace) -> Unit,
    onContinueClick: (EpisodeControlPlace) -> Unit,
    onEpisodesMenuClick: () -> Unit,
    onDonateClick: () -> Unit,
    onRemindCloseClick: () -> Unit,
    onCommentsClick: () -> Unit,
    onTorrentInfoClick: () -> Unit,
    onOpenAuthClick: () -> Unit,
    onCheckAllEpisodesClick: () -> Unit,
    onResetEpisodesHistoryClick: () -> Unit,
    onMarkEpisodeUnviewedClick: (Episode) -> Unit,
    onMarkKodikEpisodeUnviewedClick: (EpisodeId) -> Unit,
    onTorrentActionClick: (TorrentId, TorrentAction) -> Unit,
    onFileDonatePatreonClick: () -> Unit,
    onFileDonateClick: () -> Unit,
    onFileDownloadClick: (String) -> Unit,
    unauthEvent: Flow<Unit>,
    fileDonateEvent: Flow<String>,
    episodesMenuEvent: Flow<Unit>,
    episodeContextEvent: Flow<Episode>,
    kodikEpisodeContextEvent: Flow<EpisodeId>,
    modifier: Modifier = Modifier,
) {
    val releaseState = screenState.data ?: return
    val colors = LocalAppComposeColors.current
    val modifiers = screenState.modifiers
    var showEpisodesMenu by rememberSaveable { mutableStateOf(false) }
    var contextEpisode by remember { mutableStateOf<Episode?>(null) }
    var contextKodikEpisodeId by remember { mutableStateOf<EpisodeId?>(null) }
    var torrentActionId by remember { mutableStateOf<TorrentId?>(null) }
    var showUnauthDialog by rememberSaveable { mutableStateOf(false) }
    var fileDonateUrl by remember { mutableStateOf<String?>(null) }
    var downloadSheetEpisode by remember { mutableStateOf<ReleaseEpisodeItemState?>(null) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    val selectedForDownload = remember { mutableStateMapOf<EpisodeId, Boolean>() }

    val selectionTabs = releaseState.episodesTabs
    val selectionTabTag = modifiers.selectedEpisodesTabTag ?: selectionTabs.firstOrNull()?.tag
    val selectionTabEpisodes = selectionTabs.firstOrNull { it.tag == selectionTabTag }?.episodes.orEmpty()
    val batchDownloadable = selectionTabEpisodes.filter { it.isBatchDownloadable() }
    val batchSelected = batchDownloadable.filter { selectedForDownload[it.id] == true }

    LaunchedEffect(unauthEvent) {
        unauthEvent.collect { showUnauthDialog = true }
    }
    LaunchedEffect(fileDonateEvent) {
        fileDonateEvent.collect { fileDonateUrl = it }
    }
    LaunchedEffect(episodesMenuEvent) {
        episodesMenuEvent.collect { showEpisodesMenu = true }
    }
    LaunchedEffect(episodeContextEvent) {
        episodeContextEvent.collect { contextEpisode = it }
    }
    LaunchedEffect(kodikEpisodeContextEvent) {
        kodikEpisodeContextEvent.collect { contextKodikEpisodeId = it }
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (header != null) {
            item(key = "release_header") { header() }
        }
        val control = releaseState.episodesControl
        if (control != null && control.hasEpisodes) {
            item(key = "control_top") {
                EpisodeControlRow(
                    state = control.copy(hasWeb = false),
                    place = EpisodeControlPlace.TOP,
                    onWatchWeb = onWatchWebClick,
                    onWatchAll = onWatchAllClick,
                    onContinue = onContinueClick,
                    onEpisodesMenu = onEpisodesMenuClick,
                )
            }
        } else if (modifiers.detailLoading) {
            item(key = "control_top_loading") {
                EpisodeControlRow(
                    state = ReleaseEpisodesControlState(
                        hasWeb = false,
                        hasEpisodes = true,
                        hasViewed = false,
                        continueTitle = "Загрузка...",
                    ),
                    place = EpisodeControlPlace.TOP,
                    onWatchWeb = onWatchWebClick,
                    onWatchAll = onWatchAllClick,
                    onContinue = onContinueClick,
                    onEpisodesMenu = onEpisodesMenuClick,
                )
            }
        }

        item(key = "head") {
            ReleaseHead(
                info = releaseState.info,
                modifiers = modifiers,
                onClickLink = onLinkClick,
                onClickGenre = onGenreClick,
                onClickFav = onFavClick,
                onScheduleClick = onScheduleClick,
                onExpandClick = onDescriptionExpandClick,
            )
        }
        item(key = "shadow_head") { InfoShadow(double = true) }

        val blocked = releaseState.blockedInfo
        val donation = screenState.donationCardState
        if (blocked != null) {
            item(key = "blocked") { BlockedCard(blocked.title, onLinkClick) }
            item(key = "shadow_blocked") { InfoShadow(double = true) }
        } else if (donation != null) {
            item(key = "donate") {
                ReleaseDonateCard(
                    state = donation,
                    onClick = onDonateClick,
                    onClose = {},
                )
            }
            item(key = "shadow_donate") { InfoShadow(double = true) }
        }

        if (releaseState.torrents.isNotEmpty()) {
            item(key = "torrents_header") { TorrentsHeader(onClick = onTorrentInfoClick) }
            itemsIndexed(
                items = releaseState.torrents,
                key = { index, torrent -> "torrent_${torrent.id}:$index" },
            ) { _, torrent ->
                TorrentRow(
                    state = torrent,
                    onClick = { torrentActionId = torrent.id },
                    onCancel = { onTorrentCancelClick(torrent.id) },
                )
            }
            item(key = "shadow_torrents") { InfoShadow(double = true) }
        }

        if (blocked == null && screenState.remindText != null) {
            item(key = "remind") {
                RemindBlock(
                    text = screenState.remindText,
                    onClose = onRemindCloseClick,
                )
            }
            item(key = "shadow_remind") { InfoShadow(double = true) }
        }

        if (control != null) {
            item(key = "control_bottom") {
                EpisodeControlRow(
                    state = control,
                    place = EpisodeControlPlace.BOTTOM,
                    onWatchWeb = onWatchWebClick,
                    onWatchAll = onWatchAllClick,
                    onContinue = onContinueClick,
                    onEpisodesMenu = onEpisodesMenuClick,
                )
            }
        }

        screenState.downloadSummary?.let { summary ->
            item(key = "downloads_summary") {
                DownloadsSummaryBar(summary = summary)
            }
        }

        val tabs = releaseState.episodesTabs
        if (tabs.isNotEmpty()) {
            val selectedTag = modifiers.selectedEpisodesTabTag ?: tabs.firstOrNull()?.tag
            if (tabs.size > 1) {
                item(key = "episodes_tabs") {
                    EpisodesTabsRow(
                        tabs = tabs,
                        selectedTag = selectedTag,
                        onTabClick = { tag ->
                            if (selectionMode) {
                                selectionMode = false
                                selectedForDownload.clear()
                            }
                            onEpisodeTabClick(tag)
                        },
                    )
                }
            }
            val episodes = tabs.firstOrNull { it.tag == selectedTag }?.episodes.orEmpty()
            val ordered = episodes.mapIndexed { index, episode -> index to episode }
                .let { if (modifiers.episodesReversed) it.asReversed() else it }
            itemsIndexed(
                items = ordered,
                key = { position, pair -> "episode_${pair.second.id}:${pair.first}:$position" },
            ) { _, (index, episode) ->
                EpisodeRow(
                    state = episode,
                    isEven = index % 2 == 0,
                    selectionMode = selectionMode,
                    selectable = episode.isBatchDownloadable(),
                    selected = selectedForDownload[episode.id] == true,
                    onToggleSelect = {
                        if (selectedForDownload[episode.id] == true) {
                            selectedForDownload.remove(episode.id)
                        } else {
                            selectedForDownload[episode.id] = true
                        }
                    },
                    onClickEpisode = onEpisodeClick,
                    onLongClickEpisode = onEpisodeLongClick,
                    onDownloadClick = { episodeState ->
                        val isKodikRow = episodeState.type == ReleaseEpisodeItemType.KODIK
                        val completed = episodeState.download?.status == OfflineDownloadStatus.COMPLETED
                        val paused = episodeState.download?.status == OfflineDownloadStatus.PAUSED
                        when {
                            paused -> onEpisodeDownloadResume(episodeState)
                            completed -> downloadSheetEpisode = episodeState
                            isKodikRow -> onKodikDownloadClick(episodeState)
                            downloadQualityMode == DownloadQualityMode.ASK -> {
                                downloadSheetEpisode = episodeState
                            }

                            else -> onEpisodeDownloadQuickClick(episodeState)
                        }
                    },
                    onDownloadCancel = onEpisodeDownloadCancel,
                )
            }
            item(key = "shadow_episodes") { InfoShadow(double = true) }
        }

        item(key = "comments") { CommentRouteCard(onClick = onCommentsClick) }
        item(key = "shadow_comments") { InfoShadow(double = false) }
        if (selectionMode) {
            item(key = "selection_space") { Spacer(Modifier.height(64.dp)) }
        }
    }
        if (selectionMode) {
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
                        batchDownloadable.forEach { selectedForDownload[it.id] = true }
                    }
                },
                onDownload = {
                    val selected = batchSelected
                    selectionMode = false
                    selectedForDownload.clear()
                    if (selected.isNotEmpty()) onBatchDownloadClick(selected)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showEpisodesMenu) {
        EpisodesMenuSheet(
            onDismiss = { showEpisodesMenu = false },
            onCheckAll = {
                showEpisodesMenu = false
                onCheckAllEpisodesClick()
            },
            onReset = {
                showEpisodesMenu = false
                onResetEpisodesHistoryClick()
            },
            onDownloadAll = if (batchDownloadable.isNotEmpty()) {
                {
                    showEpisodesMenu = false
                    onBatchDownloadClick(batchDownloadable)
                }
            } else null,
            onSelectEpisodes = if (batchDownloadable.isNotEmpty()) {
                {
                    showEpisodesMenu = false
                    selectedForDownload.clear()
                    selectionMode = true
                }
            } else null,
        )
    }
    contextEpisode?.let { episode ->
        ContextEpisodeSheet(
            onDismiss = { contextEpisode = null },
            onMarkUnviewed = {
                contextEpisode = null
                onMarkEpisodeUnviewedClick(episode)
            },
        )
    }
    contextKodikEpisodeId?.let { episodeId ->
        ContextEpisodeSheet(
            onDismiss = { contextKodikEpisodeId = null },
            onMarkUnviewed = {
                contextKodikEpisodeId = null
                onMarkKodikEpisodeUnviewedClick(episodeId)
            },
        )
    }
    torrentActionId?.let { torrentId ->
        TorrentActionsSheet(
            onDismiss = { torrentActionId = null },
            onAction = { action ->
                torrentActionId = null
                onTorrentActionClick(torrentId, action)
            },
        )
    }
    if (showUnauthDialog) {
        UnauthSheet(
            onDismiss = { showUnauthDialog = false },
            onOpenAuth = {
                showUnauthDialog = false
                onOpenAuthClick()
            },
        )
    }
    fileDonateUrl?.let { url ->
        FileDonateDialog(
            onDismiss = { fileDonateUrl = null },
            onPatreon = {
                fileDonateUrl = null
                onFileDonatePatreonClick()
            },
            onDonate = {
                fileDonateUrl = null
                onFileDonateClick()
            },
            onDownload = {
                fileDonateUrl = null
                onFileDownloadClick(url)
            },
        )
    }
    downloadSheetEpisode?.let { episodeState ->
        EpisodeDownloadSheet(
            state = episodeState,
            onDismiss = { downloadSheetEpisode = null },
            onDownload = { quality ->
                downloadSheetEpisode = null
                onEpisodeDownloadClick(episodeState, quality)
            },
            onRemove = {
                downloadSheetEpisode = null
                onEpisodeDownloadRemove(episodeState)
            },
        )
    }
    kodikDownloadSheet?.let { sheet ->
        KodikDownloadSheet(
            state = sheet,
            onDismiss = onKodikDownloadDismiss,
            onSelect = onKodikDownloadSelect,
            onRemove = onKodikDownloadDismiss,
        )
    }
    batchDownloadSheet?.let { sheet ->
        BatchDownloadSheet(
            state = sheet,
            onDismiss = onBatchDownloadDismiss,
            onSelect = onBatchDownloadSelect,
        )
    }
}

/** Серия текущей вкладки, которую можно поставить в пакетную загрузку. */
private fun ReleaseEpisodeItemState.isBatchDownloadable(): Boolean = when (type) {
    ReleaseEpisodeItemType.KODIK -> true
    ReleaseEpisodeItemType.ONLINE -> hasSd || hasHd || hasFullHd
    else -> false
}

@Composable
private fun EpisodeControlRow(
    state: ReleaseEpisodesControlState,
    place: EpisodeControlPlace,
    onWatchWeb: () -> Unit,
    onWatchAll: (EpisodeControlPlace) -> Unit,
    onContinue: (EpisodeControlPlace) -> Unit,
    onEpisodesMenu: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (state.hasWeb) {
                    OutlinedButton(
                        onClick = onWatchWeb,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp)
                            .height(44.dp),
                    ) {
                        Text(text = "Веб плеер".uppercase(), fontSize = 14.sp)
                    }
                    if (state.hasEpisodes) {
                        Spacer(Modifier.height(8.dp))
                    }
                }
                if (state.hasEpisodes) {
                    OutlinedButton(
                        onClick = {
                            if (state.hasViewed) {
                                onContinue(place)
                            } else {
                                onWatchAll(place)
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp)
                            .height(44.dp),
                    ) {
                        Text(
                            text = state.continueTitle.uppercase(),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (state.hasEpisodes) {
                val menuIcon = rememberDrawableBitmap(R.drawable.ic_dots_vertical, sizeDp = 24)
                IconButton(
                    onClick = onEpisodesMenu,
                    modifier = Modifier.size(48.dp),
                ) {
                    if (menuIcon != null) {
                        Image(
                            bitmap = menuIcon,
                            contentDescription = "Меню эпизодов",
                            colorFilter = ColorFilter.tint(colors.accent),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, end = 16.dp)
                .height(1.dp)
                .background(colors.divider)
        )
    }
}

@Composable
private fun EpisodesTabsRow(
    tabs: List<EpisodesTabState>,
    selectedTag: String?,
    onTabClick: (String) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .horizontalScroll(rememberScrollState()),
    ) {
        tabs.forEach { tab ->
            val selected = tab.tag == selectedTag
            val selectedColor = tab.textColor?.let { colorResource(it) } ?: colors.accent
            val textColor = if (selected) selectedColor else colors.textSecondary
            Column(
                modifier = Modifier.clickable { onTabClick(tab.tag) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = tab.title,
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (selected) selectedColor else Color.Transparent)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(
    state: ReleaseEpisodeItemState,
    isEven: Boolean,
    onClickEpisode: (ReleaseEpisodeItemState, PlayerQuality?) -> Unit,
    onLongClickEpisode: (ReleaseEpisodeItemState) -> Unit,
    onDownloadClick: (ReleaseEpisodeItemState) -> Unit,
    onDownloadCancel: (ReleaseEpisodeItemState) -> Unit,
    selectionMode: Boolean = false,
    selectable: Boolean = true,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    val background = if (isEven) colors.surface else colors.episodeEven
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .combinedClickable(
                onClick = {
                    if (selectionMode) {
                        if (selectable) onToggleSelect()
                    } else {
                        onClickEpisode(state, null)
                    }
                },
                onLongClick = {
                    if (!selectionMode && state.isViewed) {
                        onLongClickEpisode(state)
                    }
                },
            )
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Checkbox(
                checked = selected,
                onCheckedChange = null,
                enabled = selectable,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.accent,
                    uncheckedColor = colors.textSecondary,
                ),
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.isViewed) {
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
                    text = state.title,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!state.subtitle.isNullOrEmpty()) {
                Text(
                    text = state.subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.updatedAt != null) {
                val relative = DateUtils.getRelativeDateTimeString(
                    context,
                    state.updatedAt.time,
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.DAY_IN_MILLIS * 2,
                    0,
                ).toString()
                Text(
                    text = "Обновлена $relative",
                    color = if (state.hasUpdate) colorResource(R.color.md_green) else colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }
        if (!selectionMode) {
            if (state.hasActionUrl) {
                val actionColor = state.actionColorRes?.let { colorResource(it) } ?: colors.accent
                val actionIcon = state.actionIconRes?.let { rememberDrawableBitmap(it, sizeDp = 18) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 8.dp),
                ) {
                    Text(
                        text = state.actionTitle.orEmpty(),
                        color = actionColor,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (actionIcon != null) {
                        Spacer(Modifier.width(4.dp))
                        Image(
                            bitmap = actionIcon,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(actionColor),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                if (state.hasSd) {
                    QualityIconButton(R.drawable.ic_quality_sd_base, "480p") {
                        onClickEpisode(state, PlayerQuality.SD)
                    }
                }
                if (state.hasHd) {
                    QualityIconButton(R.drawable.ic_quality_hd_base, "720p") {
                        onClickEpisode(state, PlayerQuality.HD)
                    }
                }
                if (state.hasFullHd) {
                    QualityIconButton(R.drawable.ic_quality_full_hd_base, "1080p") {
                        onClickEpisode(state, PlayerQuality.FULLHD)
                    }
                }
            }
            if (state.type == ReleaseEpisodeItemType.ONLINE || state.type == ReleaseEpisodeItemType.KODIK) {
                DownloadControl(
                    state = state.download,
                    onStart = { onDownloadClick(state) },
                    onCancel = { onDownloadCancel(state) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodeDownloadSheet(
    state: ReleaseEpisodeItemState,
    onDismiss: () -> Unit,
    onDownload: (PlayerQuality) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val download = state.download
    val isCompleted = download?.status == OfflineDownloadStatus.COMPLETED
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Text(
            text = state.title,
            color = colors.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        val subtitle = when {
            isCompleted -> "Скачано в качестве ${download?.qualityText() ?: download?.quality?.downloadQualityLabel()} — доступно офлайн"
            download?.status == OfflineDownloadStatus.FAILED ->
                "Прошлая загрузка не удалась" + (download.error?.let { ": $it" } ?: "")

            else -> "Выберите качество для скачивания"
        }
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        val qualities = buildList {
            if (state.hasSd) add(PlayerQuality.SD)
            if (state.hasHd) add(PlayerQuality.HD)
            if (state.hasFullHd) add(PlayerQuality.FULLHD)
        }
        if (isCompleted) {
            InfoSheetRow(
                iconRes = R.drawable.ic_baseline_delete_outline_24,
                title = "Удалить загрузку",
                tint = Color(0xFFCF6679),
                onClick = onRemove,
            )
        }
        if (qualities.isNotEmpty()) {
            if (isCompleted) {
                Text(
                    text = "Скачать заново в качестве:",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp),
                )
            }
            qualities.forEach { quality ->
                InfoSheetRow(
                    iconRes = quality.downloadQualityIconRes(),
                    title = quality.downloadQualityLabel(),
                    onClick = { onDownload(quality) },
                )
            }
        } else if (state.download?.status != OfflineDownloadStatus.COMPLETED) {
            Text(
                text = "Для этой серии нет доступных ссылок для скачивания",
                color = colors.textSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun QualityIconButton(iconRes: Int, description: String, onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    val bitmap = rememberDrawableBitmap(iconRes, sizeDp = 24)
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = description,
                colorFilter = ColorFilter.tint(colors.accent),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TorrentRow(
    state: ReleaseTorrentItemState,
    onClick: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.title,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                )
                if (state.isPrefer) {
                    Spacer(Modifier.width(4.dp))
                    val prefer = rememberDrawableBitmap(R.drawable.ic_check_outline, sizeDp = 16)
                    if (prefer != null) {
                        Image(
                            bitmap = prefer,
                            contentDescription = "Предпочтительно",
                            colorFilter = ColorFilter.tint(colorResource(R.color.md_green)),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = state.subtitle,
                color = colors.textSecondary,
                fontSize = 14.sp,
            )
            FlowRow(
                modifier = Modifier.padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = state.size,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
                TorrentMeta(
                    iconRes = R.drawable.ic_file_upload,
                    tint = colorResource(R.color.md_green),
                    text = state.seeders,
                )
                TorrentMeta(
                    iconRes = R.drawable.ic_file_download,
                    tint = colorResource(R.color.md_red),
                    text = state.leechers,
                )
                if (state.date != null) {
                    val relative = DateUtils.getRelativeDateTimeString(
                        context,
                        state.date.time,
                        DateUtils.MINUTE_IN_MILLIS,
                        DateUtils.DAY_IN_MILLIS * 2,
                        0,
                    ).toString()
                    TorrentMeta(
                        iconRes = R.drawable.ic_calendar_month,
                        tint = colors.textSecondary,
                        text = relative,
                    )
                }
            }
        }
        TorrentProgressButton(
            progress = state.progress,
            onClick = onClick,
            onCancel = onCancel,
        )
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun TorrentMeta(iconRes: Int, tint: Color, text: String) {
    val colors = LocalAppComposeColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        val icon = rememberDrawableBitmap(iconRes, sizeDp = 16)
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(tint),
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            color = colors.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

@Composable
private fun TorrentProgressButton(
    progress: kotlinx.coroutines.flow.StateFlow<Int>?,
    onClick: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    if (progress != null) {
        val value by progress.collectAsStateWithLifecycle()
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = { if (value > 0) value / 100f else 0f },
                modifier = Modifier.size(40.dp),
                color = colors.accent,
                strokeWidth = 2.5.dp,
            )
            Icon(
                imageVector = AppIcons.Close,
                contentDescription = "Отменить загрузку",
                tint = colors.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    } else {
        val icon = rememberDrawableBitmap(R.drawable.ic_file_download, sizeDp = 24)
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = "Скачать",
                    colorFilter = ColorFilter.tint(colors.accent),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun TorrentsHeader(onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Torrent раздачи",
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        )
        val icon = rememberDrawableBitmap(R.drawable.ic_help_circle_outline, sizeDp = 24)
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = "О торрентах",
                colorFilter = ColorFilter.tint(colors.textSecondary),
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(24.dp),
            )
        }
    }
}

@Composable
private fun BlockedCard(title: String, onLinkClick: (String) -> Unit) {
    val uriHandler = remember(onLinkClick) {
        object : UriHandler {
            override fun openUri(uri: String) = onLinkClick(uri)
        }
    }
    val textColor = Color(0xFFF04646)
    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(R.color.alib_gray))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = remember(title) { AnnotatedString.fromHtml(title) },
                color = textColor,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ReleaseDonateCard(
    state: DonationCardItemState,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, end = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = state.title,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                )
                if (!state.subtitle.isNullOrEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.subtitle,
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                    )
                }
            }
            Row {
                listOf(
                    R.drawable.ic_logo_boosty to Color(0xFFF15F2C),
                    R.drawable.ic_logo_patreon to Color(0xFFF96854),
                    R.drawable.ic_logo_yoomoney to Color(0xFF8B3FFD),
                    R.drawable.ic_logo_donationalerts to Color(0xFFF57D07),
                ).forEach { (resId, color) ->
                    val icon = rememberDrawableBitmap(resId, sizeDp = 16)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        if (state.canClose) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(32.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = "Закрыть",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun RemindBlock(text: String, onClose: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(4.dp),
        color = colors.surface,
        border = BorderStroke(2.dp, colors.accent),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = text,
                color = colors.textPrimary,
                fontSize = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 48.dp, bottom = 16.dp),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(40.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = "Закрыть",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CommentRouteCard(onClick: () -> Unit) {
    val colors = LocalAppComposeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = stringResource(R.string.comments_header),
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
        )
        Text(
            text = stringResource(R.string.comments_notify_text),
            color = colors.textPrimary,
            fontSize = 16.sp,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun InfoShadow(double: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val lineColor = Color(0x11000000)
        if (double) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .align(Alignment.TopCenter)
                    .background(lineColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.BottomCenter)
                .background(lineColor)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheetRow(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
    tint: Color? = null,
) {
    val colors = LocalAppComposeColors.current
    val contentColor = tint ?: colors.textPrimary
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
                colorFilter = ColorFilter.tint(contentColor),
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(text = title, color = contentColor, fontSize = 16.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodesMenuSheet(
    onDismiss: () -> Unit,
    onCheckAll: () -> Unit,
    onReset: () -> Unit,
    onDownloadAll: (() -> Unit)? = null,
    onSelectEpisodes: (() -> Unit)? = null,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        if (onDownloadAll != null) {
            InfoSheetRow(
                iconRes = R.drawable.ic_file_download,
                title = "Скачать все серии",
                onClick = onDownloadAll,
            )
        }
        if (onSelectEpisodes != null) {
            InfoSheetRow(
                iconRes = R.drawable.ic_baseline_done_all_24,
                title = "Выбрать серии для скачивания",
                onClick = onSelectEpisodes,
            )
        }
        InfoSheetRow(
            iconRes = R.drawable.ic_baseline_done_all_24,
            title = "Отметить все как просмотренные",
            onClick = onCheckAll,
        )
        InfoSheetRow(
            iconRes = R.drawable.ic_baseline_remove_done_24,
            title = "Сбросить историю просмотров",
            tint = Color(0xFFCF6679),
            onClick = onReset,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextEpisodeSheet(
    onDismiss: () -> Unit,
    onMarkUnviewed: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        InfoSheetRow(
            iconRes = R.drawable.ic_baseline_remove_done_24,
            title = "Отметить как непросмотренная",
            tint = Color(0xFFCF6679),
            onClick = onMarkUnviewed,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TorrentActionsSheet(
    onDismiss: () -> Unit,
    onAction: (TorrentAction) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        InfoSheetRow(
            iconRes = R.drawable.ic_outline_file_open_24,
            title = "Открыть файл",
            onClick = { onAction(TorrentAction.Open) },
        )
        InfoSheetRow(
            iconRes = R.drawable.ic_baseline_share_24,
            title = "Поделиться файлом",
            onClick = { onAction(TorrentAction.Share) },
        )
        InfoSheetRow(
            iconRes = R.drawable.ic_baseline_open_in_new_24,
            title = "Открыть ссылку на файл",
            onClick = { onAction(TorrentAction.OpenUrl) },
        )
        InfoSheetRow(
            iconRes = R.drawable.ic_baseline_share_24,
            title = "Поделиться ссылкой на файл",
            onClick = { onAction(TorrentAction.ShareUrl) },
        )
        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnauthSheet(
    onDismiss: () -> Unit,
    onOpenAuth: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Text(
            text = "Для выполнения действия необходимо авторизоваться. Авторизоваться?",
            color = colors.textPrimary,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onOpenAuth) {
                Text("Да", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onDismiss) {
                Text("Нет", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FileDonateDialog(
    onDismiss: () -> Unit,
    onPatreon: () -> Unit,
    onDonate: () -> Unit,
    onDownload: () -> Unit,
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
                    text = "Прямое скачивание файлов создает дополнительную нагрузку на сервер.\nЕсли вам нравится эта функция — поддержите наш проект:",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onPatreon,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Text("Поддержать на Patreon", fontSize = 16.sp)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onDonate,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Text("Сделать одноразовый донат", fontSize = 16.sp)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onDownload,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    Text("Просто дай мне скачать файл".uppercase(), fontSize = 16.sp)
                }
            }
        }
    }
}
