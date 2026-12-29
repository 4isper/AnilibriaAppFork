package ru.radiationx.anilibria.ui.fragments.release.details

import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AuthMainRoute
import ru.radiationx.anilibria.navigation.CatalogRoute
import ru.radiationx.anilibria.navigation.DonationDetailRoute
import ru.radiationx.anilibria.navigation.ScheduleRoute
import ru.radiationx.anilibria.navigation.TeamsRoute
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.radiationx.anilibria.model.DonationCardItemState
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.presentation.common.ILinkHandler
import ru.radiationx.anilibria.ui.adapters.release.detail.EpisodeControlPlace
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.buildDownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.chooseOnlineDownloadQuality
import ru.radiationx.anilibria.ui.fragments.downloads.pickDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.toDownloadOptions
import ru.radiationx.anilibria.ui.fragments.kodik.toUserMessage
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.downloader.LocalFile
import ru.radiationx.data.downloader.RemoteFile
import ru.radiationx.data.downloader.RemoteFileRepository
import ru.radiationx.data.downloader.toLocalFile
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.common.preferredQuality
import ru.radiationx.data.entity.domain.kodik.KodikPlayEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.release.ExternalEpisode
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.RutubeEpisode
import ru.radiationx.data.entity.domain.release.SourceEpisode
import ru.radiationx.data.entity.domain.release.TorrentItem
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.entity.domain.types.TorrentId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.offline.OfflineDownloadRequest
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.DonationRepository
import ru.radiationx.data.repository.FavoriteRepository
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.shared.ktx.EventFlow
import ru.radiationx.shared.ktx.coRunCatching
import ru.radiationx.shared_app.common.SystemUtils
import timber.log.Timber

/** Порядок серий Kodik для плейлиста и автоперехода: сезон, затем номер серии. */
private val kodikEpisodeOrder: Comparator<ru.radiationx.data.entity.domain.kodik.KodikEpisode> =
    compareBy({ it.season ?: 0 }, { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }, { it.number })

class ReleaseInfoViewModel constructor(
    private val argExtra: ReleaseExtra,
    private val releaseInteractor: ReleaseInteractor,
    private val authRepository: AuthRepository,
    private val favoriteRepository: FavoriteRepository,
    donationRepository: DonationRepository,
    private val navigator: AppNavigator,
    private val linkHandler: ILinkHandler,
    private val errorHandler: IErrorHandler,
    private val systemUtils: SystemUtils,
    private val appPreferences: PreferencesHolder,
    private val commentsNotifier: ReleaseCommentsNotifier,
    private val remoteFileRepository: RemoteFileRepository,
    private val kodikRepository: KodikRepository,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val kodikPlaybackStorage: KodikPlaybackStorage,
) : ViewModel() {

    private data class KodikExtraState(
        val tabs: List<EpisodesTabState> = emptyList(),
        val links: Map<EpisodeId, String> = emptyMap(),
    )

    private var currentData: Release? = null

    private val remindText =
        "Если серии всё ещё нет в плеере, воспользуйтесь торрентом или веб-плеером"

    private var kodikLoadedReleaseId: ReleaseId? = null
    private val _kodikState = MutableStateFlow(KodikExtraState())

    private val _state = MutableStateFlow(ReleaseDetailScreenState())
    val state = _state.asStateFlow()

    private val loadingJobs = mutableMapOf<TorrentId, Job>()
    private val _currentLoadings =
        MutableStateFlow<Map<TorrentId, MutableStateFlow<Int>>>(emptyMap())

    val playWebAction = EventFlow<ActionPlayWeb>()

    /** Событие запуска нативного плеера для серии Kodik. */
    val kodikPlayAction = EventFlow<KodikPlayRequest>()

    /** Шит выбора качества для скачивания серии Kodik (открывается после резолва потоков). */
    val kodikDownloadSheet = MutableStateFlow<KodikDownloadSheetState?>(null)

    /** Шит выбора качества для пакетной загрузки серий. */
    val batchDownloadSheet = MutableStateFlow<BatchDownloadSheetState?>(null)
    private var batchPendingEpisodes: List<ReleaseEpisodeItemState> = emptyList()

    /** Активные резолвы для быстрого скачивания Kodik (когда качество зафиксировано в настройках). */
    private val kodikQuickJobs = mutableMapOf<EpisodeId, Job>()
    val playEpisodeAction = EventFlow<ActionPlayEpisode>()
    val showUnauthAction = EventFlow<Unit>()
    val showFileDonateAction = EventFlow<String>()
    val showEpisodesMenuAction = EventFlow<Unit>()
    val showContextEpisodeAction = EventFlow<Episode>()

    /** Контекстное меню серии Kodik: снять отметку о просмотре. */
    val showContextKodikEpisodeAction = EventFlow<EpisodeId>()
    val openDownloadedFileAction = EventFlow<LocalFile>()
    val shareDownloadedFileAction = EventFlow<LocalFile>()

    private fun updateModifiers(block: (ReleaseDetailModifiersState) -> ReleaseDetailModifiersState) {
        _state.update {
            it.copy(
                modifiers = block.invoke(it.modifiers)
            )
        }
    }

    init {
        donationRepository
            .observerDonationInfo()
            .onEach { info ->
                _state.update { state ->
                    val newCardState = info.cardRelease?.let {
                        DonationCardItemState(
                            tag = "donate",
                            title = it.title,
                            subtitle = it.subtitle,
                            canClose = false
                        )
                    }
                    state.copy(donationCardState = newCardState)
                }
            }
            .launchIn(viewModelScope)

        appPreferences
            .episodesIsReverse
            .onEach { episodesReversed ->
                updateModifiers {
                    it.copy(episodesReversed = episodesReversed)
                }
            }
            .launchIn(viewModelScope)

        appPreferences
            .releaseRemind
            .onEach { remindEnabled ->
                _state.update {
                    it.copy(remindText = remindText.takeIf { remindEnabled })
                }
            }
            .launchIn(viewModelScope)

        argExtra.release?.also {
            updateLocalRelease(it, _currentLoadings.value, emptyMap())
        }
        releaseInteractor.getItem(argExtra.id, argExtra.code)?.also {
            updateLocalRelease(it, _currentLoadings.value, emptyMap())
        }
        observeRelease()
        observeKodikToken()
    }

    /** Токен Kodik могли задать/сбросить в настройках — перезагружаем вкладки Kodik. */
    private fun observeKodikToken() {
        kodikRepository
            .observeToken()
            .distinctUntilChanged()
            .drop(1)
            .onEach { token ->
                val release = currentData ?: return@onEach
                if (token.isBlank()) {
                    kodikLoadedReleaseId = null
                    _kodikState.value = KodikExtraState()
                } else {
                    kodikLoadedReleaseId = null
                    loadKodikIfNeeded(release)
                }
            }
            .launchIn(viewModelScope)
    }

    private fun observeRelease() {
        updateModifiers {
            it.copy(detailLoading = true)
        }
        releaseInteractor
            .observeFull(argExtra.id, argExtra.code)
            .onEach { release ->
                updateModifiers {
                    it.copy(detailLoading = false)
                }
                loadKodikIfNeeded(release)
            }
            .flatMapLatest { release ->
                val kodikFlow = combine(_kodikState, kodikPlaybackStorage.observe()) { kodik, positions ->
                    kodik to positions
                }
                combine(
                    _currentLoadings,
                    releaseInteractor.observeAccesses(release.id).map { accesses ->
                        accesses.associateBy { it.id }
                    },
                    kodikFlow,
                    offlineDownloadManager.downloads,
                    offlineDownloadManager.metrics,
                ) { loadings, accesses, (kodik, kodikPositions), downloads, metrics ->
                    updateLocalRelease(
                        release = release,
                        loadings = loadings,
                        accesses = accesses,
                        kodikTabs = kodik.tabs,
                        kodikPositions = kodikPositions,
                        downloads = downloads.associateBy { it.episodeId },
                        metrics = metrics,
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    private fun updateLocalRelease(
        release: Release,
        loadings: Map<TorrentId, MutableStateFlow<Int>>,
        accesses: Map<EpisodeId, EpisodeAccess>,
        kodikTabs: List<EpisodesTabState> = emptyList(),
        kodikPositions: Map<String, KodikPlaybackPosition> = emptyMap(),
        downloads: Map<EpisodeId, OfflineDownload> = emptyMap(),
        metrics: Map<EpisodeId, DownloadMetrics> = emptyMap(),
    ) {
        currentData = release
        val summary = buildDownloadsSummary(downloads.values.toList(), metrics) {
            it.releaseId == release.id
        }
        _state.update {
            it.copy(
                data = release.toState(loadings, accesses, downloads, kodikTabs, kodikPositions),
                downloadSummary = summary,
            )
        }
    }

    /**
     * Подгружает озвучки Kodik для текущего релиза (один раз на релиз).
     * Ошибки/отсутствие токена не ломают экран — вкладки Kodik просто не появятся.
     */
    private fun loadKodikIfNeeded(release: Release) {
        if (kodikLoadedReleaseId == release.id) return
        kodikLoadedReleaseId = release.id
        _kodikState.value = KodikExtraState()
        if (!kodikRepository.hasToken()) return
        val releaseId = release.id
        val names = release.names
        val year = release.year?.filter { it.isDigit() }?.take(4)?.toIntOrNull()
        viewModelScope.launch {
            coRunCatching {
                kodikRepository.findTranslations(releaseId.id, names, year)
            }.onSuccess { releases ->
                if (currentData?.id == releaseId) {
                    _kodikState.value = buildKodikExtra(releaseId, releases)
                }
            }.onFailure { error ->
                Timber.w(error, "Kodik translations load failed")
            }
        }
    }

    private fun buildKodikExtra(
        releaseId: ReleaseId,
        releases: List<KodikRelease>,
    ): KodikExtraState {
        val tabs = mutableListOf<EpisodesTabState>()
        val links = mutableMapOf<EpisodeId, String>()
        releases.forEachIndexed { index, item ->
            val translationKey = item.translation?.id?.toString()
                ?.takeIf { it.isNotBlank() && it != "0" }
                ?: "fallback_$index"
            val tag = "kodik_$translationKey"
            val episodes = if (item.episodes.isNotEmpty()) {
                item.episodes.sortedWith(kodikEpisodeOrder).map { episode ->
                    val episodeId = EpisodeId("$tag:${episode.season}:${episode.number}", releaseId)
                    links[episodeId] = episode.link
                    val fallbackTitle = buildString {
                        if (item.seasons.size > 1 && episode.season != null) {
                            append("Сезон ${episode.season} • ")
                        }
                        append("Серия ${episode.number}")
                    }
                    kodikEpisodeState(
                        id = episodeId,
                        title = episode.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                        tag = tag,
                    )
                }
            } else {
                val episodeId = EpisodeId("$tag:single", releaseId)
                links[episodeId] = item.link
                listOf(
                    kodikEpisodeState(
                        id = episodeId,
                        title = "Смотреть",
                        tag = tag,
                    )
                )
            }
            if (episodes.isNotEmpty()) {
                tabs.add(
                    EpisodesTabState(
                        tag = tag,
                        title = item.translationTitle,
                        textColor = null,
                        episodes = episodes,
                    )
                )
            }
        }
        return KodikExtraState(tabs = tabs, links = links)
    }

    private fun kodikEpisodeState(
        id: EpisodeId,
        title: String,
        tag: String,
    ) = ReleaseEpisodeItemState(
        id = id,
        title = title,
        subtitle = null,
        updatedAt = null,
        isViewed = false,
        hasUpdate = false,
        hasSd = false,
        hasHd = false,
        hasFullHd = false,
        type = ReleaseEpisodeItemType.KODIK,
        tag = tag,
        actionTitle = "Смотреть",
        hasActionUrl = true,
        actionIconRes = null,
        actionColorRes = null,
    )

    fun markEpisodeUnviewed(episode: Episode) {
        viewModelScope.launch {
            releaseInteractor.markUnViewed(episode.id)
        }
    }

    fun onEpisodeTabClick(tabTag: String) {
        currentData?.let { release ->
        }
        updateModifiers {
            it.copy(selectedEpisodesTabTag = tabTag)
        }
    }

    fun onRemindCloseClick() {
        appPreferences.releaseRemind.value = false
    }

    fun onTorrentClick(id: TorrentId, action: TorrentAction) {
        val torrentItem = currentData?.torrents?.find { it.id == id } ?: return
        val isHevc = torrentItem.quality?.contains("HEVC", true) == true
        when (action) {
            TorrentAction.Open, TorrentAction.Share -> loadTorrent(torrentItem, action)
            TorrentAction.OpenUrl -> systemUtils.externalLink(torrentItem.url.orEmpty())
            TorrentAction.ShareUrl -> systemUtils.shareText(torrentItem.url.orEmpty())
        }
    }

    fun onCancelTorrentClick(ud: TorrentId) {
        loadingJobs[ud]?.cancel()
        loadingJobs.remove(ud)
        _currentLoadings.update { it.minus(ud) }
    }

    private fun loadTorrent(item: TorrentItem, action: TorrentAction) {
        val url = item.url ?: return
        if (loadingJobs[item.id]?.isActive == true) {
            return
        }
        loadingJobs[item.id] = viewModelScope.launch {
            val progress = MutableStateFlow(0)
            _currentLoadings.update {
                it.plus(item.id to progress)
            }
            coRunCatching {
                val bucket = RemoteFile.Bucket.Torrent(item.id.releaseId)
                remoteFileRepository.loadFile(url, bucket, progress)
            }.onSuccess {
                when (action) {
                    TorrentAction.Open -> openDownloadedFileAction.set(it.toLocalFile())
                    TorrentAction.Share -> shareDownloadedFileAction.set(it.toLocalFile())
                    TorrentAction.OpenUrl, TorrentAction.ShareUrl -> {
                        // do nothing
                    }
                }
            }.onFailure {
                errorHandler.handle(it)
            }
            _currentLoadings.update {
                it.minus(item.id)
            }
        }
    }

    fun onCommentsClick() {
        currentData?.also {
        }
        commentsNotifier.requireOpen()
    }

    fun onClickWatchWeb() {
        currentData?.also { release ->
            release.moonwalkLink?.let {
                playWebAction.set(ActionPlayWeb(it, release.code.code))
            }
        }
    }

    fun onPlayAllClick(place: EpisodeControlPlace) {
        val release = currentData ?: return
        place.handle({
        }, {
        })
        release.episodes.lastOrNull()?.also {
            playEpisodeAction.set(ActionPlayEpisode(it.id))
        }
    }

    fun onClickContinue(place: EpisodeControlPlace) {
        val release = currentData ?: return
        place.handle({
        }, {
        })
        viewModelScope.launch {
            releaseInteractor.getAccesses(release.id).maxByOrNull { it.lastAccessRaw }?.also {
                playEpisodeAction.set(ActionPlayEpisode(it.id))
            }
        }
    }

    fun onClickEpisodesMenu() {
        currentData?.also {
            showEpisodesMenuAction.set(Unit)
        }
    }

    private fun onRutubeEpisodeClick(
        release: Release,
        episode: RutubeEpisode,
    ) {
        playWebAction.set(ActionPlayWeb(episode.url, release.code.code))
    }

    private fun onExternalEpisodeClick(
        episodeState: ReleaseEpisodeItemState,
        release: Release,
        episode: ExternalEpisode,
    ) {
        episode.url?.also { systemUtils.externalLink(it) }
    }

    private fun onSourceEpisodeClick(
        release: Release,
        episode: SourceEpisode,
        quality: PlayerQuality?,
    ) {
        val savedQuality = appPreferences.playerQuality.value
        val finalQuality = quality ?: savedQuality
        val url = episode.qualityInfo.getUrlFor(finalQuality) ?: return
        onDownloadLinkSelected(url)
    }

    private fun onOnlineEpisodeClick(
        release: Release,
        episode: Episode,
    ) {
        playEpisodeAction.set(ActionPlayEpisode(episode.id))
    }

    fun onEpisodeClick(
        episodeState: ReleaseEpisodeItemState,
        quality: PlayerQuality?,
    ) {
        val release = currentData ?: return
        when (episodeState.type) {
            ReleaseEpisodeItemType.ONLINE -> {
                val episodeItem = getEpisodeItem(episodeState) ?: return
                onOnlineEpisodeClick(release, episodeItem)
            }

            ReleaseEpisodeItemType.SOURCE -> {
                val episodeItem = getSourceEpisode(episodeState) ?: return
                onSourceEpisodeClick(release, episodeItem, quality)
            }

            ReleaseEpisodeItemType.EXTERNAL -> {
                val episodeItem = getExternalEpisode(episodeState) ?: return
                onExternalEpisodeClick(episodeState, release, episodeItem)
            }

            ReleaseEpisodeItemType.RUTUBE -> {
                val episodeItem = getRutubeEpisode(episodeState) ?: return
                onRutubeEpisodeClick(release, episodeItem)
            }

            ReleaseEpisodeItemType.KODIK -> {
                onKodikEpisodeClick(release, episodeState)
            }
        }
    }

    private fun onKodikEpisodeClick(
        release: Release,
        episodeState: ReleaseEpisodeItemState,
    ) {
        val kodik = _kodikState.value
        val link = kodik.links[episodeState.id] ?: return
        val tab = kodik.tabs.firstOrNull { tab -> tab.episodes.any { it.id == episodeState.id } }
        val playlist = tab?.episodes.orEmpty().mapNotNull { episode ->
            val episodeLink = kodik.links[episode.id]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            KodikPlayEpisode(
                episodeId = episode.id,
                title = episode.title,
                embedLink = episodeLink,
            )
        }
        kodikPlayAction.set(
            KodikPlayRequest.create(
                embedLink = link,
                releaseTitle = release.title.orEmpty(),
                episodeTitle = episodeState.title,
                episodeId = episodeState.id,
                playlist = playlist,
            )
        )
    }

    fun onKodikDownloadClick(episodeState: ReleaseEpisodeItemState) {
        val link = _kodikState.value.links[episodeState.id] ?: return
        val preferred = appPreferences.downloadQuality.value.preferredQuality()
        if (preferred == null) {
            requestKodikDownloadSheet(episodeState, link)
        } else {
            quickKodikDownload(episodeState, link, preferred)
        }
    }

    private fun requestKodikDownloadSheet(episodeState: ReleaseEpisodeItemState, link: String) {
        if (kodikDownloadSheet.value?.loading == true) return
        kodikDownloadSheet.value = KodikDownloadSheetState(
            episodeId = episodeState.id,
            embedLink = link,
            episodeTitle = episodeState.title,
            loading = true,
        )
        viewModelScope.launch {
            coRunCatching {
                kodikRepository.resolveStream(link)
            }.onSuccess { stream ->
                val options = stream.toDownloadOptions()
                kodikDownloadSheet.update { sheet ->
                    if (sheet?.embedLink != link) sheet else sheet.copy(
                        loading = false,
                        options = options,
                        error = if (options.isEmpty()) "Kodik не вернул доступные потоки" else null,
                    )
                }
            }.onFailure { error ->
                kodikDownloadSheet.update { sheet ->
                    if (sheet?.embedLink != link) sheet else sheet.copy(
                        loading = false,
                        error = error.toUserMessage(),
                    )
                }
            }
        }
    }

    /** Качество зафиксировано в настройках: резолвим поток и сразу ставим в загрузку. */
    private fun quickKodikDownload(
        episodeState: ReleaseEpisodeItemState,
        link: String,
        preferred: PlayerQuality,
    ) {
        val existing = offlineDownloadManager.downloads.value.find { it.episodeId == episodeState.id }
        if (existing?.isActive == true) return
        if (kodikQuickJobs[episodeState.id]?.isActive == true) return
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                coRunCatching {
                    kodikRepository.resolveStream(link)
                }.onSuccess { stream ->
                    val option = stream.toDownloadOptions().pickDownloadOption(preferred)
                    if (option == null) {
                        showKodikDownloadError(episodeState, link, "Kodik не вернул доступные потоки")
                    } else {
                        enqueueKodikDownload(
                            episodeId = episodeState.id,
                            embedLink = link,
                            episodeTitle = episodeState.title,
                            option = option,
                        )
                    }
                }.onFailure { error ->
                    showKodikDownloadError(episodeState, link, error.toUserMessage())
                }
            } finally {
                kodikQuickJobs.remove(episodeState.id)
            }
        }
        kodikQuickJobs[episodeState.id] = job
        job.start()
    }

    private fun showKodikDownloadError(
        episodeState: ReleaseEpisodeItemState,
        link: String,
        message: String,
    ) {
        kodikDownloadSheet.value = KodikDownloadSheetState(
            episodeId = episodeState.id,
            embedLink = link,
            episodeTitle = episodeState.title,
            loading = false,
            error = message,
        )
    }

    private fun enqueueKodikDownload(
        episodeId: EpisodeId,
        embedLink: String,
        episodeTitle: String,
        option: KodikDownloadOption,
    ) {
        val release = currentData ?: return
        offlineDownloadManager.enqueue(
            OfflineDownloadRequest(
                episodeId = episodeId,
                releaseId = release.id,
                releaseTitle = release.title.orEmpty(),
                releasePoster = release.poster,
                episodeTitle = episodeTitle,
                quality = option.quality,
                sourceUrl = option.url,
                embedLink = embedLink,
                qualityLabel = option.label,
                voiceTitle = kodikVoiceTitle(episodeId),
            )
        )
    }

    /** Название озвучки Kodik-вкладки, которой принадлежит серия. */
    private fun kodikVoiceTitle(episodeId: EpisodeId): String? =
        _kodikState.value.tabs
            .firstOrNull { tab -> tab.episodes.any { it.id == episodeId } }
            ?.title

    fun onKodikDownloadDismiss() {
        kodikDownloadSheet.value = null
    }

    fun onKodikDownloadSelect(option: KodikDownloadOption) {
        val sheet = kodikDownloadSheet.value ?: return
        val episodeId = sheet.episodeId ?: return
        kodikDownloadSheet.value = null
        enqueueKodikDownload(
            episodeId = episodeId,
            embedLink = sheet.embedLink,
            episodeTitle = sheet.episodeTitle,
            option = option,
        )
    }

    /**
     * Пакетная загрузка серий текущей вкладки («Скачать все» / выбранные серии).
     * Качество берётся из настроек; если там «Спрашивать каждый раз» — один шит
     * выбора качества на всю пачку. Уже скачанные и активные серии пропускаются.
     */
    fun onBatchDownloadClick(episodeStates: List<ReleaseEpisodeItemState>) {
        val episodes = episodeStates.filter {
            it.type == ReleaseEpisodeItemType.KODIK || it.type == ReleaseEpisodeItemType.ONLINE
        }
        if (episodes.isEmpty()) return
        val preferred = appPreferences.downloadQuality.value.preferredQuality()
        if (preferred != null) {
            enqueueBatchDownload(episodes, preferred)
            return
        }
        val hasKodik = episodes.any { it.type == ReleaseEpisodeItemType.KODIK }
        val options = batchDownloadQualityOptions(episodes)
        if (options.isEmpty()) return
        batchPendingEpisodes = episodes
        batchDownloadSheet.value = BatchDownloadSheetState(
            episodesCount = episodes.size,
            options = options,
            note = if (hasKodik) {
                "Для Kodik будет выбрано ближайшее доступное качество потока"
            } else {
                "Для серий без выбранного качества возьмётся ближайшее доступное"
            },
        )
    }

    fun onBatchDownloadDismiss() {
        batchPendingEpisodes = emptyList()
        batchDownloadSheet.value = null
    }

    fun onBatchDownloadSelect(quality: PlayerQuality) {
        val episodes = batchPendingEpisodes
        batchPendingEpisodes = emptyList()
        batchDownloadSheet.value = null
        if (episodes.isNotEmpty()) {
            enqueueBatchDownload(episodes, quality)
        }
    }

    private fun enqueueBatchDownload(
        episodes: List<ReleaseEpisodeItemState>,
        preferred: PlayerQuality,
    ) {
        val release = currentData ?: return
        val kodik = _kodikState.value
        val skipIds = offlineDownloadManager.downloads.value
            .filter { it.isPlayable || it.isActive }
            .map { it.episodeId }
            .toSet()
        val onlineEpisodes = release.episodes.associateBy { it.id }
        val episodeTitles = episodes.associate { it.id to it.title }
        val plans = planReleaseBatchDownloads(
            episodes = episodes,
            preferred = preferred,
            kodikLinks = kodik.links,
            onlineEpisodes = onlineEpisodes,
            skipEpisodeIds = skipIds,
        )
        plans.forEach { plan ->
            when (plan) {
                is BatchDownloadPlan.Kodik -> {
                    // Поток резолвится уже в очереди (OfflineStreamRefresher по embedLink)
                    offlineDownloadManager.enqueue(
                        OfflineDownloadRequest(
                            episodeId = plan.episodeId,
                            releaseId = release.id,
                            releaseTitle = release.title.orEmpty(),
                            releasePoster = release.poster,
                            episodeTitle = episodeTitles[plan.episodeId].orEmpty(),
                            quality = preferred,
                            sourceUrl = "",
                            embedLink = plan.embedLink,
                            voiceTitle = kodikVoiceTitle(plan.episodeId),
                        )
                    )
                }

                is BatchDownloadPlan.Online -> {
                    offlineDownloadManager.enqueue(
                        OfflineDownloadRequest(
                            episodeId = plan.episodeId,
                            releaseId = release.id,
                            releaseTitle = release.title.orEmpty(),
                            releasePoster = release.poster,
                            episodeTitle = onlineEpisodes[plan.episodeId]?.title.orEmpty(),
                            quality = plan.quality,
                            sourceUrl = plan.url,
                            voiceTitle = release.voiceTitle(),
                        )
                    )
                }
            }
        }
    }

    /** Скачивание онлайн-серии в качестве из настроек (без шита выбора). */
    fun onEpisodeDownloadQuickClick(episodeState: ReleaseEpisodeItemState) {
        val preferred = appPreferences.downloadQuality.value.preferredQuality() ?: return
        val quality = chooseOnlineDownloadQuality(
            preferred = preferred,
            hasSd = episodeState.hasSd,
            hasHd = episodeState.hasHd,
            hasFullHd = episodeState.hasFullHd,
        ) ?: return
        onEpisodeDownloadClick(episodeState, quality)
    }

    fun onEpisodeDownloadClick(
        episodeState: ReleaseEpisodeItemState,
        quality: PlayerQuality,
    ) {
        val release = currentData ?: return
        val episode = release.episodes.find { it.id == episodeState.id } ?: return
        val url = episode.qualityInfo.getUrlFor(quality) ?: return
        offlineDownloadManager.enqueue(
            OfflineDownloadRequest(
                episodeId = episode.id,
                releaseId = release.id,
                releaseTitle = release.title.orEmpty(),
                releasePoster = release.poster,
                episodeTitle = episode.title.orEmpty(),
                quality = quality,
                sourceUrl = url,
                voiceTitle = release.voiceTitle(),
            )
        )
    }

    fun onEpisodeDownloadResume(episodeState: ReleaseEpisodeItemState) {
        offlineDownloadManager.resume(episodeState.id)
    }

    fun onEpisodeDownloadCancel(episodeState: ReleaseEpisodeItemState) {
        offlineDownloadManager.cancel(episodeState.id)
    }

    fun onEpisodeDownloadRemove(episodeState: ReleaseEpisodeItemState) {
        offlineDownloadManager.remove(episodeState.id)
    }

    fun onLongClickEpisode(episode: ReleaseEpisodeItemState) {
        when (episode.type) {
            ReleaseEpisodeItemType.ONLINE -> {
                val episodeItem = getEpisodeItem(episode) ?: return
                showContextEpisodeAction.set(episodeItem)
            }

            ReleaseEpisodeItemType.KODIK -> showContextKodikEpisodeAction.set(episode.id)

            else -> Unit
        }
    }

    /** Снимает отметку о просмотре с серии Kodik (долгий тап по серии). */
    fun markKodikEpisodeUnviewed(episodeId: EpisodeId) {
        kodikPlaybackStorage.remove(episodeId)
    }

    private fun getEpisodeItem(episode: ReleaseEpisodeItemState): Episode? {
        if (episode.type != ReleaseEpisodeItemType.ONLINE) return null
        return currentData?.episodes?.find { it.id == episode.id }
    }

    private fun getSourceEpisode(episode: ReleaseEpisodeItemState): SourceEpisode? {
        if (episode.type != ReleaseEpisodeItemType.SOURCE) return null
        return currentData?.sourceEpisodes?.find { it.id == episode.id }
    }

    private fun getExternalEpisode(episode: ReleaseEpisodeItemState): ExternalEpisode? {
        if (episode.type != ReleaseEpisodeItemType.EXTERNAL) return null
        val release = currentData ?: return null
        return release.externalPlaylists
            .find { it.tag == episode.tag }
            ?.episodes
            ?.find { it.id == episode.id }
    }

    private fun getRutubeEpisode(episode: ReleaseEpisodeItemState): RutubeEpisode? {
        if (episode.type != ReleaseEpisodeItemType.RUTUBE) return null
        return currentData?.rutubePlaylist?.find { it.id == episode.id }
    }

    fun onClickLink(url: String) {
        currentData?.also {
            val handled = linkHandler.handle(url, navigator)
            if (!handled) {
                systemUtils.externalLink(url)
            }
        }
    }

    fun onClickDonate() {
        currentData?.also {
            navigator.navigate(DonationDetailRoute)
        }
    }

    fun onClickFav() {
        val releaseId = currentData?.id ?: return
        val favInfo = currentData?.favoriteInfo ?: return
        viewModelScope.launch {
            if (authRepository.getAuthState() != AuthState.AUTH) {
                showUnauthAction.set(Unit)
                return@launch
            }

            if (favInfo.isAdded) {
            } else {
            }
            updateModifiers {
                it.copy(favoriteRefreshing = true)
            }
            coRunCatching {
                if (favInfo.isAdded) {
                    favoriteRepository.deleteFavorite(releaseId)
                } else {
                    favoriteRepository.addFavorite(releaseId)
                }
            }.onSuccess { releaseItem ->
                currentData?.also { data ->
                    val newData = data.copy(
                        favoriteInfo = releaseItem.favoriteInfo
                    )
                    releaseInteractor.updateFullCache(newData)
                }
            }.onFailure {
                errorHandler.handle(it)
            }
            updateModifiers {
                it.copy(favoriteRefreshing = false)
            }
        }
    }

    fun onScheduleClick(day: Int) {
        currentData?.also {
        }
        navigator.navigate(ScheduleRoute(day))
    }

    fun onDescriptionExpandClick() {
        updateModifiers {
            it.copy(descriptionExpanded = !it.descriptionExpanded)
        }
        currentData?.also {
            if (_state.value.modifiers.descriptionExpanded) {
            }
        }
    }

    fun openAuth() {
        navigator.navigate(AuthMainRoute)
    }

    fun openSearch(tag: String, value: String) {
        val data = currentData ?: return
        when (tag) {
            ReleaseInfoState.TAG_GENRE -> {
                navigator.navigate(CatalogRoute(value))
            }

            ReleaseInfoState.TAG_VOICE -> {
                navigator.navigate(TeamsRoute(value))
            }
        }
    }

    fun onDownloadLinkSelected(url: String) {
        currentData?.also {
            if (it.showDonateDialog) {
                showFileDonateAction.set(url)
            } else {
                downloadFile(url)
            }
        }
    }

    fun downloadFile(url: String) {
        val data = currentData ?: return
        systemUtils.externalLink(url)
    }

    fun onDialogPatreonClick() {
        systemUtils.externalLink("https://www.patreon.com/anilibria")
    }

    fun onDialogDonateClick() {
        navigator.navigate(DonationDetailRoute)
    }

    fun onResetEpisodesHistoryClick() {
        viewModelScope.launch {
            currentData?.also {
                releaseInteractor.resetAccessHistory(it.id)
                // сбрасываем и историю Kodik-серий этого релиза
                _kodikState.value.tabs.forEach { tab ->
                    tab.episodes.forEach { episode ->
                        kodikPlaybackStorage.remove(episode.id)
                    }
                }
            }
        }
    }

    fun onCheckAllEpisodesHistoryClick() {
        val release = currentData ?: return
        viewModelScope.launch {
            releaseInteractor.markAllViewed(release.id)
            // отмечаем просмотренными и серии Kodik, сохраняя уже накопленную позицию
            _kodikState.value.tabs.forEach { tab ->
                tab.episodes.forEach { episode ->
                    val existing = kodikPlaybackStorage.get(episode.id)
                    kodikPlaybackStorage.save(
                        episode.id,
                        KodikPlaybackPosition(
                            positionMs = existing?.positionMs ?: 0L,
                            durationMs = existing?.durationMs ?: 0L,
                            viewed = true,
                        ),
                    )
                }
            }
        }
    }

    fun onWebPlayerClick() {
        currentData?.also {
        }
    }

    private fun EpisodeControlPlace.handle(topListener: () -> Unit, bottomListener: () -> Unit) {
        when (this) {
            EpisodeControlPlace.TOP -> topListener()
            EpisodeControlPlace.BOTTOM -> bottomListener()
        }
    }

}

enum class TorrentAction {
    Open,
    Share,
    OpenUrl,
    ShareUrl
}

data class ActionPlayWeb(
    val link: String,
    val code: String,
)

data class ActionPlayEpisode(
    val id: EpisodeId,
)