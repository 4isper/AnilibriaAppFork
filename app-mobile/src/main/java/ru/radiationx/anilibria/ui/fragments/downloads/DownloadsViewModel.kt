package ru.radiationx.anilibria.ui.fragments.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import ru.radiationx.anilibria.ui.common.EpisodeWatchState
import ru.radiationx.anilibria.ui.common.toWatchState
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.shared.ktx.EventFlow

data class DownloadsGroup(
    val releaseId: ReleaseId,
    val title: String,
    val poster: String?,
    val items: List<OfflineDownload>,
)

/** Событие запуска скачанной серии: для Kodik несёт полноценный запрос плеера. */
data class DownloadsPlayEvent(
    val episodeId: EpisodeId,
    val kodikRequest: KodikPlayRequest? = null,
)

data class DownloadsScreenState(
    val groups: List<DownloadsGroup> = emptyList(),
    val metrics: Map<EpisodeId, DownloadMetrics> = emptyMap(),
    val summary: DownloadsSummary? = null,
    val pausedCount: Int = 0,
    val usage: DownloadsUsage = DownloadsUsage(),
    /** Отметки о просмотре скачанных серий (AniLiberty и Kodik). */
    val watch: Map<EpisodeId, EpisodeWatchState> = emptyMap(),
)

class DownloadsViewModel constructor(
    private val offlineDownloadManager: OfflineDownloadManager,
    private val episodesCheckerHolder: EpisodesCheckerHolder,
    private val kodikPlaybackStorage: KodikPlaybackStorage,
) : ViewModel() {

    private val _state = MutableStateFlow(DownloadsScreenState())
    val state = _state.asStateFlow()

    private val _playEvent = EventFlow<DownloadsPlayEvent>()
    val playEvent = _playEvent.observe()

    init {
        combine(
            offlineDownloadManager.downloads,
            offlineDownloadManager.metrics,
            episodesCheckerHolder.observeEpisodes(),
            kodikPlaybackStorage.observe(),
        ) { downloads, metrics, accesses, kodikPositions ->
            buildState(downloads, metrics, accesses, kodikPositions)
        }.onEach { state -> _state.value = state }
            .launchIn(viewModelScope)
    }

    fun onItemClick(item: OfflineDownload) {
        when {
            item.isPlayable -> _playEvent.set(buildPlayEvent(item))
            item.status == OfflineDownloadStatus.FAILED -> {
                offlineDownloadManager.retry(item.episodeId)
            }

            item.status == OfflineDownloadStatus.PAUSED -> {
                offlineDownloadManager.resume(item.episodeId)
            }
        }
    }

    fun onPauseClick(item: OfflineDownload) {
        offlineDownloadManager.pause(item.episodeId)
    }

    fun onResumeClick(item: OfflineDownload) {
        offlineDownloadManager.resume(item.episodeId)
    }

    /**
     * Для Kodik-записей собираем KodikPlayRequest с плейлистом из скачанных серий
     * этого релиза, чтобы плеер играл локальные файлы, а не пытался грузить релиз AniLibria.
     */
    private fun buildPlayEvent(item: OfflineDownload): DownloadsPlayEvent {
        val request = buildKodikDownloadPlayRequest(
            item = item,
            downloads = offlineDownloadManager.downloads.value,
        )
        return DownloadsPlayEvent(item.episodeId, request)
    }

    fun onPauseAllClick() {
        offlineDownloadManager.pauseAllActive()
    }

    fun onResumeAllClick() {
        offlineDownloadManager.resumeAllPaused()
    }

    fun onCancelClick(item: OfflineDownload) {
        offlineDownloadManager.cancel(item.episodeId)
    }

    fun onRemoveClick(item: OfflineDownload) {
        offlineDownloadManager.remove(item.episodeId)
    }

    fun onRetryClick(item: OfflineDownload) {
        offlineDownloadManager.retry(item.episodeId)
    }

    private fun buildState(
        downloads: List<OfflineDownload>,
        metrics: Map<EpisodeId, DownloadMetrics>,
        accesses: List<EpisodeAccess>,
        kodikPositions: Map<String, KodikPlaybackPosition>,
    ): DownloadsScreenState {
        val groups = linkedMapOf<ReleaseId, MutableList<OfflineDownload>>()
        downloads.forEach { download ->
            groups.getOrPut(download.releaseId) { mutableListOf() }.add(download)
        }
        val accessesById = accesses.associateBy { it.id }
        return DownloadsScreenState(
            groups = groups.map { (releaseId, items) ->
                val first = items.first()
                DownloadsGroup(
                    releaseId = releaseId,
                    title = first.releaseTitle.ifBlank { "Релиз" },
                    poster = first.releasePoster,
                    items = items,
                )
            },
            metrics = metrics,
            summary = buildDownloadsSummary(downloads, metrics),
            pausedCount = downloads.count { it.status == OfflineDownloadStatus.PAUSED },
            usage = buildDownloadsUsage(downloads),
            watch = downloads.associate { download ->
                download.episodeId to resolveWatchState(download, accessesById, kodikPositions)
            },
        )
    }

    /**
     * Отметка о просмотре скачанной серии. Источник истории выбирается так же, как
     * в плеере: записи с embed-ссылкой играются через Kodik-хранилище позиций,
     * остальные — через историю просмотров AniLiberty.
     */
    private fun resolveWatchState(
        item: OfflineDownload,
        accesses: Map<EpisodeId, EpisodeAccess>,
        kodikPositions: Map<String, KodikPlaybackPosition>,
    ): EpisodeWatchState {
        if (!item.embedLink.isNullOrBlank()) {
            return kodikPositions[item.episodeId.id].toWatchState()
        }
        return accesses[item.episodeId].toWatchState()
    }
}
