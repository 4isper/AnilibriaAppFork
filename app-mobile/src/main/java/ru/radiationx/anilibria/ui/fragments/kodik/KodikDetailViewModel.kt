package ru.radiationx.anilibria.ui.fragments.kodik

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.EpisodeDownloadUi
import ru.radiationx.anilibria.ui.fragments.downloads.buildDownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.downloadQualityLabel
import ru.radiationx.anilibria.ui.fragments.downloads.pickDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.toDownloadOptions
import ru.radiationx.anilibria.ui.fragments.downloads.toUi
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.common.preferredQuality
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.offline.OfflineKodikTitle
import ru.radiationx.data.offline.OfflineDownloadRequest
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.shared.ktx.coRunCatching

data class KodikEpisodeUi(
    val key: String,
    val title: String,
    val link: String,
)

data class KodikTranslationTab(
    val key: String,
    val title: String,
    val quality: String?,
    val episodes: List<KodikEpisodeUi>,
    val singleLink: String?,
)

data class KodikDetailScreenState(
    val loading: Boolean = true,
    val loaded: Boolean = false,
    val error: String? = null,
    val title: String = "",
    val titleOrig: String? = null,
    val poster: String? = null,
    val description: String? = null,
    val year: Int? = null,
    val genres: List<String> = emptyList(),
    val rating: Double? = null,
    val episodesCount: Int? = null,
    val kind: String? = null,
    val status: String? = null,
    val studios: List<String> = emptyList(),
    val translations: List<KodikTranslationTab> = emptyList(),
    val selectedTranslationKey: String? = null,
    val releaseId: ReleaseId = ReleaseId(KodikPlayIds.STANDALONE_RELEASE_ID),
    val downloads: Map<EpisodeId, EpisodeDownloadUi> = emptyMap(),
    /** Позиции просмотра Kodik-серий (ключ — `EpisodeId.id`). */
    val playback: Map<String, KodikPlaybackPosition> = emptyMap(),
    val downloadSummary: DownloadsSummary? = null,
    val downloadSheet: KodikDownloadSheetState? = null,
    val batchDownloadSheet: BatchDownloadSheetState? = null,
)

class KodikDetailViewModel constructor(
    private val route: KodikTitleRoute,
    private val kodikRepository: KodikRepository,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val preferencesHolder: PreferencesHolder,
    private val kodikPlaybackStorage: KodikPlaybackStorage,
) : ViewModel() {

    /** Активные резолвы для быстрого скачивания (когда качество зафиксировано в настройках). */
    private val quickJobs = mutableMapOf<EpisodeId, Job>()

    private var batchPendingEpisodes: List<KodikEpisodeUi> = emptyList()

    // Стабильный ключ тайтла (не зависит от озвучки/ссылки, из которой открыли экран)
    private val titleKey: String = route.shikimoriId?.takeIf { it.isNotBlank() }
        ?: route.kinopoiskId?.takeIf { it.isNotBlank() }
        ?: route.titleOrig?.takeIf { it.isNotBlank() }
        ?: route.title?.takeIf { it.isNotBlank() }
        ?: "kodik"

    private val releaseId: ReleaseId = KodikPlayIds.detailReleaseId(titleKey)

    private val _state = MutableStateFlow(
        KodikDetailScreenState(
            title = route.title.orEmpty(),
            releaseId = releaseId,
        )
    )
    val state = _state.asStateFlow()

    init {
        combine(
            offlineDownloadManager.downloads,
            offlineDownloadManager.metrics,
            kodikPlaybackStorage.observe(),
        ) { downloads, metrics, playback ->
            Triple(downloads, metrics, playback)
        }.onEach { (downloads, metrics, playback) ->
            val map = downloads.associate { it.episodeId to it.toUi() }
            val summary = buildDownloadsSummary(downloads, metrics) { it.releaseId == releaseId }
            _state.update {
                it.copy(downloads = map, downloadSummary = summary, playback = playback)
            }
        }.launchIn(viewModelScope)
        load()
    }

    fun load() {
        if (!kodikRepository.hasToken()) {
            _state.update {
                it.copy(
                    loading = false,
                    loaded = true,
                    error = "Не задан API-токен Kodik. Укажите его в настройках.",
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            coRunCatching {
                kodikRepository.loadTitle(
                    id = route.id,
                    shikimoriId = route.shikimoriId,
                    kinopoiskId = route.kinopoiskId,
                    titleOrig = route.titleOrig,
                    year = route.year,
                )
            }.onSuccess { releases ->
                applyReleases(releases)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(loading = false, loaded = true, error = error.toUserMessage())
                }
            }
        }
    }

    fun onTranslationSelect(key: String) {
        _state.update { it.copy(selectedTranslationKey = key) }
    }

    /**
     * Клик по кнопке скачивания серии Kodik:
     * - серия уже скачана -> шит удаления;
     * - качество зафиксировано в настройках -> сразу скачиваем в ближайшем доступном;
     * - иначе резолвим потоки и открываем шит выбора качества.
     */
    fun onEpisodeDownloadClick(link: String, episodeTitle: String) {
        val episodeId = KodikPlayIds.episodeId(link, releaseId)
        val existing = offlineDownloadManager.downloads.value.find { it.episodeId == episodeId }
        if (existing?.status == OfflineDownloadStatus.COMPLETED) {
            _state.update {
                it.copy(
                    downloadSheet = KodikDownloadSheetState(
                        episodeId = episodeId,
                        embedLink = link,
                        episodeTitle = episodeTitle,
                        loading = false,
                        completedQuality = existing.qualityLabel ?: existing.quality.downloadQualityLabel(),
                    )
                )
            }
            return
        }
        // уже идёт загрузка — вторую не запускаем
        if (existing?.isActive == true) return
        if (existing?.status == OfflineDownloadStatus.PAUSED) {
            offlineDownloadManager.resume(episodeId)
            return
        }

        val preferred = preferencesHolder.downloadQuality.value.preferredQuality()
        if (preferred != null) {
            quickDownload(link, episodeTitle, episodeId, preferred)
            return
        }
        requestDownloadSheet(link, episodeTitle, episodeId)
    }

    private fun requestDownloadSheet(link: String, episodeTitle: String, episodeId: EpisodeId) {
        if (_state.value.downloadSheet?.loading == true) return
        _state.update {
            it.copy(
                downloadSheet = KodikDownloadSheetState(
                    episodeId = episodeId,
                    embedLink = link,
                    episodeTitle = episodeTitle,
                    loading = true,
                )
            )
        }
        viewModelScope.launch {
            coRunCatching {
                kodikRepository.resolveStream(link)
            }.onSuccess { stream ->
                val options = stream.toDownloadOptions()
                _state.update { old ->
                    val sheet = old.downloadSheet
                    if (sheet?.episodeId != episodeId) old else old.copy(
                        downloadSheet = sheet.copy(
                            loading = false,
                            options = options,
                            error = if (options.isEmpty()) "Kodik не вернул доступные потоки" else null,
                        )
                    )
                }
            }.onFailure { error ->
                _state.update { old ->
                    val sheet = old.downloadSheet
                    if (sheet?.episodeId != episodeId) old else old.copy(
                        downloadSheet = sheet.copy(
                            loading = false,
                            error = error.toUserMessage(),
                        )
                    )
                }
            }
        }
    }

    private fun quickDownload(
        link: String,
        episodeTitle: String,
        episodeId: EpisodeId,
        preferred: PlayerQuality,
    ) {
        if (quickJobs[episodeId]?.isActive == true) return
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                coRunCatching {
                    kodikRepository.resolveStream(link)
                }.onSuccess { stream ->
                    val option = stream.toDownloadOptions().pickDownloadOption(preferred)
                    if (option == null) {
                        _state.update { old ->
                            old.copy(
                                downloadSheet = KodikDownloadSheetState(
                                    episodeId = episodeId,
                                    embedLink = link,
                                    episodeTitle = episodeTitle,
                                    loading = false,
                                    error = "Kodik не вернул доступные потоки",
                                )
                            )
                        }
                    } else {
                        enqueueDownload(episodeId, link, episodeTitle, option)
                    }
                }.onFailure { error ->
                    _state.update { old ->
                        old.copy(
                            downloadSheet = KodikDownloadSheetState(
                                episodeId = episodeId,
                                embedLink = link,
                                episodeTitle = episodeTitle,
                                loading = false,
                                error = error.toUserMessage(),
                            )
                        )
                    }
                }
            } finally {
                quickJobs.remove(episodeId)
            }
        }
        quickJobs[episodeId] = job
        job.start()
    }

    fun onDownloadDismiss() {
        _state.update { it.copy(downloadSheet = null) }
    }

    fun onDownloadSelect(option: KodikDownloadOption) {
        val sheet = _state.value.downloadSheet ?: return
        val episodeId = sheet.episodeId ?: return
        _state.update { it.copy(downloadSheet = null) }
        enqueueDownload(episodeId, sheet.embedLink, sheet.episodeTitle, option)
    }

    private fun enqueueDownload(
        episodeId: EpisodeId,
        embedLink: String,
        episodeTitle: String,
        option: KodikDownloadOption,
    ) {
        val current = _state.value
        offlineDownloadManager.enqueue(
            OfflineDownloadRequest(
                episodeId = episodeId,
                releaseId = current.releaseId,
                releaseTitle = current.title.ifBlank { "Kodik" },
                releasePoster = current.poster,
                episodeTitle = episodeTitle,
                quality = option.quality,
                sourceUrl = option.url,
                embedLink = embedLink,
                qualityLabel = option.label,
                voiceTitle = kodikVoiceTitle(embedLink),
                kodikTitle = kodikTitleRef(),
            )
        )
    }

    /** Параметры текущей карточки Kodik-тайтла — чтобы вернуться к ней из «Загрузок». */
    private fun kodikTitleRef(): OfflineKodikTitle = OfflineKodikTitle(
        id = route.id,
        shikimoriId = route.shikimoriId,
        kinopoiskId = route.kinopoiskId,
        titleOrig = route.titleOrig,
        year = route.year,
        title = route.title,
    )

    /** Название озвучки (перевода) Kodik, которой принадлежит ссылка серии. */
    private fun kodikVoiceTitle(embedLink: String): String? =
        _state.value.translations
            .firstOrNull { tab ->
                tab.singleLink == embedLink || tab.episodes.any { it.link == embedLink }
            }
            ?.title

    /**
     * Пакетная загрузка серий озвучки: качество из настроек или один шит выбора
     * на всю пачку; поток Kodik резолвится уже в очереди по embedLink.
     */
    fun onBatchDownloadClick(episodes: List<KodikEpisodeUi>) {
        val list = episodes.filter { it.link.isNotBlank() }
        if (list.isEmpty()) return
        val preferred = preferencesHolder.downloadQuality.value.preferredQuality()
        if (preferred != null) {
            enqueueBatchDownload(list, preferred)
            return
        }
        batchPendingEpisodes = list
        _state.update {
            it.copy(
                batchDownloadSheet = BatchDownloadSheetState(
                    episodesCount = list.size,
                    options = PlayerQuality.entries.toList(),
                    note = "Для Kodik будет выбрано ближайшее доступное качество потока",
                )
            )
        }
    }

    fun onBatchDownloadDismiss() {
        batchPendingEpisodes = emptyList()
        _state.update { it.copy(batchDownloadSheet = null) }
    }

    fun onBatchDownloadSelect(quality: PlayerQuality) {
        val list = batchPendingEpisodes
        batchPendingEpisodes = emptyList()
        _state.update { it.copy(batchDownloadSheet = null) }
        if (list.isNotEmpty()) {
            enqueueBatchDownload(list, quality)
        }
    }

    private fun enqueueBatchDownload(episodes: List<KodikEpisodeUi>, preferred: PlayerQuality) {
        val current = _state.value
        val existingByEpisode = offlineDownloadManager.downloads.value.associateBy { it.episodeId }
        episodes.forEach { episode ->
            val episodeId = KodikPlayIds.episodeId(episode.link, releaseId)
            val existing = existingByEpisode[episodeId]
            if (existing != null && (existing.isPlayable || existing.isActive)) return@forEach
            offlineDownloadManager.enqueue(
                OfflineDownloadRequest(
                    episodeId = episodeId,
                    releaseId = current.releaseId,
                    releaseTitle = current.title.ifBlank { "Kodik" },
                    releasePoster = current.poster,
                    episodeTitle = episode.title,
                    quality = preferred,
                    sourceUrl = "",
                    embedLink = episode.link,
                    voiceTitle = kodikVoiceTitle(episode.link),
                    kodikTitle = kodikTitleRef(),
                )
            )
        }
    }

    fun onDownloadRemove() {
        val sheet = _state.value.downloadSheet ?: return
        _state.update { it.copy(downloadSheet = null) }
        sheet.episodeId?.let { offlineDownloadManager.remove(it) }
    }

    fun onDownloadCancel(link: String) {
        offlineDownloadManager.cancel(KodikPlayIds.episodeId(link, releaseId))
    }

    private fun applyReleases(releases: List<KodikRelease>) {
        val best = releases.firstOrNull { !it.poster.isNullOrBlank() } ?: releases.firstOrNull()
        val tabs = releases.mapIndexed { index, release ->
            val translationKey = release.translation?.id?.toString()
                ?.takeIf { it.isNotBlank() && it != "0" }
                ?: "translation_$index"
            val episodes = release.episodes
                .sortedWith(
                    compareBy({ it.season ?: 0 }, { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }, { it.number })
                )
                .map { episode ->
                val episodeTitle = episode.title?.takeIf { it.isNotBlank() } ?: buildString {
                    if (release.seasons.size > 1 && episode.season != null) {
                        append("Сезон ${episode.season} • ")
                    }
                    append("Серия ${episode.number}")
                }
                KodikEpisodeUi(
                    key = "$translationKey:${episode.season}:${episode.number}",
                    title = episodeTitle,
                    link = episode.link,
                )
            }
            KodikTranslationTab(
                key = translationKey,
                title = release.translationTitle,
                quality = release.quality,
                episodes = episodes,
                singleLink = if (episodes.isEmpty()) release.link else null,
            )
        }
        _state.update { old ->
            val keepSelected = old.selectedTranslationKey?.takeIf { key ->
                tabs.any { it.key == key }
            }
            old.copy(
                loading = false,
                loaded = true,
                error = null,
                title = best?.title?.takeIf { it.isNotBlank() }
                    ?: route.title.orEmpty().ifBlank { "Kodik" },
                titleOrig = best?.titleOrig,
                poster = best?.poster,
                description = best?.description,
                year = best?.year ?: route.year,
                genres = best?.genres.orEmpty(),
                rating = best?.rating,
                episodesCount = best?.episodesCount,
                kind = best?.kind,
                status = best?.status,
                studios = best?.studios.orEmpty(),
                translations = tabs,
                selectedTranslationKey = keepSelected ?: tabs.firstOrNull()?.key,
            )
        }
    }
}
