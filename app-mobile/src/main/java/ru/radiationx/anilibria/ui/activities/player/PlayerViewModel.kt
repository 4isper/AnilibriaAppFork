package ru.radiationx.anilibria.ui.activities.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.radiationx.anilibria.ui.activities.player.di.SharedPlayerData
import ru.radiationx.anilibria.ui.activities.player.mappers.toDataState
import ru.radiationx.anilibria.ui.activities.player.mappers.toPlayerRelease
import ru.radiationx.anilibria.ui.activities.player.mappers.toState
import ru.radiationx.anilibria.ui.activities.player.models.LoadingState
import ru.radiationx.anilibria.ui.activities.player.models.PlayerAction
import ru.radiationx.anilibria.ui.activities.player.models.PlayerData
import ru.radiationx.anilibria.ui.activities.player.models.PlayerDataState
import ru.radiationx.anilibria.ui.activities.player.models.PlayerRelease
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikPlayEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.data.entity.domain.kodik.KodikStreamException
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.mapper.toQualityInfo
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.repository.HistoryRepository
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.shared.ktx.coRunCatching
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class PlayerViewModel constructor(
    private val sharedPlayerData: SharedPlayerData,
    private val releaseInteractor: ReleaseInteractor,
    private val historyRepository: HistoryRepository,
    private val episodesCheckerHolder: EpisodesCheckerHolder,
    private val preferencesHolder: PreferencesHolder,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val kodikRepository: KodikRepository,
    private val kodikPlaybackStorage: KodikPlaybackStorage,
) : ViewModel() {

    companion object {
        private val seekThreshold = TimeUnit.SECONDS.toMillis(10)

        /** Сколько серий Kodik резолвим параллельно при сборке плейлиста. */
        private const val KODIK_PLAYLIST_CONCURRENCY = 6

        /** Ожидание загрузки релиза для скачанной серии, прежде чем играть локальный файл. */
        private const val OFFLINE_RELEASE_LOAD_TIMEOUT_MS = 2_500L

        /** Предохранитель от вечного ожидания релиза (сеть недоступна/сервер молчит). */
        private const val RELEASE_LOAD_TIMEOUT_MS = 20_000L
    }

    private val _episodeId = sharedPlayerData.episodeId
    val episodeId = _episodeId.asStateFlow()

    private val _dataState = sharedPlayerData.dataState
    private var _dataJob: Job? = null

    private val _loadingState = MutableStateFlow(LoadingState<PlayerDataState>())
    val loadingState = _loadingState.asStateFlow()

    private val _actions = MutableSharedFlow<PlayerAction>()
    val actions = _actions.asSharedFlow()

    /** Сессия Kodik-плеера и закэшированные потоки серий (в рамках текущего запроса). */
    private var kodikSessionRequest: KodikPlayRequest? = null
    private val kodikResolved = ConcurrentHashMap<EpisodeId, QualityInfo>()

    init {
        combine(
            _episodeId,
            _dataState
        ) { episodeId, dataState ->
            _loadingState.value = LoadingState(
                loading = dataState.loading,
                data = dataState.data?.toDataState(episodeId),
                error = dataState.error
            )
        }.launchIn(viewModelScope)

        episodeId
            .map { it.releaseId }
            .distinctUntilChanged()
            .onEach {
                // У Kodik синтетический releaseId — историю AniLiberty им не засоряем
                if (sharedPlayerData.kodikRequest == null) {
                    historyRepository.putReleaseId(it)
                }
            }
            .launchIn(viewModelScope)

        preferencesHolder
            .playerQuality
            .drop(1)
            .onEach { quality ->
                withData { data ->
                    val offline = offlineUrls()
                    val episodeStates = data.episodes.map { it.toState(quality, offline[it.id]) }
                    val action = PlayerAction.PlaylistChange(episodeStates)
                    _actions.emit(action)
                }
            }
            .launchIn(viewModelScope)

        sharedPlayerData.onEpisodeSelected.onEach { selectedId ->
            val kodikRequest = sharedPlayerData.kodikRequest
            if (kodikRequest != null) {
                selectKodikEpisode(kodikRequest, selectedId)
            } else {
                playEpisode(selectedId)
            }
        }.launchIn(viewModelScope)
    }

    fun initialPlayEpisode(episodeId: EpisodeId) {
        loadData(episodeId)
    }

    fun refresh() {
        loadData(_episodeId.value)
    }

    fun onPlaylistClick() {
        launchWithData {
            _actions.emit(PlayerAction.ShowPlaylist)
        }
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun saveEpisodeSeek(episodeId: EpisodeId, seek: Long, duration: Long? = null) {
        val kodikRequest = sharedPlayerData.kodikRequest
        if (kodikRequest != null) {
            // Позицию Kodik-серии храним отдельно, не трогая историю AniLiberty
            if (seek <= 0L) return
            val existing = kodikPlaybackStorage.get(episodeId)
            val durationMs = duration?.takeIf { it > 0L } ?: existing?.durationMs ?: 0L
            val finished = durationMs > 0L && seek >= durationMs - seekThreshold
            // Досмотренную серию в следующий раз запускаем с начала, но отметку
            // о просмотре сохраняем — она нужна спискам серий и «Загрузкам»
            kodikPlaybackStorage.save(
                episodeId,
                KodikPlaybackPosition(
                    positionMs = if (finished) 0L else seek,
                    durationMs = durationMs,
                    viewed = true,
                ),
            )
            return
        }
        GlobalScope.launch {
            releaseInteractor.setAccessSeek(episodeId, seek)
        }
    }

    private fun playEpisode(episodeId: EpisodeId) {
        launchWithData { data ->
            val quality = preferencesHolder.playerQuality.value
            val isKodik = sharedPlayerData.kodikRequest != null
            val access = if (isKodik) null else episodesCheckerHolder.getEpisode(episodeId)
            val offline = offlineUrls()
            val episodeStates = data.episodes.map { it.toState(quality, offline[it.id]) }
            val startSeek = if (isKodik) {
                kodikResumeSeek(episodeId)
            } else {
                access?.seek ?: 0L
            }
            val action = PlayerAction.PlayEpisode(episodeStates, episodeId, startSeek)
            _actions.emit(action)
        }
    }

    /** Позиция продолжения Kodik-серии (0, если не смотрели или уже досмотрена). */
    private fun kodikResumeSeek(episodeId: EpisodeId, duration: Long? = null): Long {
        val saved = kodikPlaybackStorage.get(episodeId) ?: return 0L
        val knownDuration = duration?.takeIf { it > 0L } ?: saved.durationMs
        val finished = knownDuration > 0L && saved.positionMs >= knownDuration - seekThreshold
        // Запись не удаляем: досмотренная серия должна остаться отмеченной просмотренной
        if (finished) return 0L
        return saved.positionMs.coerceAtLeast(0L)
    }

    /** Карта `episodeId -> file:// URI` скачанных серий: они играют с локального файла. */
    private fun offlineUrls(): Map<EpisodeId, String> {
        return offlineDownloadManager.completedLocalUris()
    }

    fun onEpisodeChanged(episodeId: EpisodeId) {
        _episodeId.value = episodeId
    }

    fun onEpisodeTransition(episodeId: EpisodeId, duration: Long) {
        _episodeId.value = episodeId
        val kodikRequest = sharedPlayerData.kodikRequest
        if (kodikRequest != null) {
            val episode = _dataState.value.data?.getEpisode(episodeId)
            if (episode == null || episode.qualityInfo.available.isEmpty()) {
                // Автопереход на нерезолвленную серию — резолвим её и запускаем
                loadData(episodeId)
                return
            }
            viewModelScope.launch {
                val seek = kodikResumeSeek(episodeId, duration)
                _actions.emit(PlayerAction.Play(seek))
            }
            return
        }
        viewModelScope.launch {
            val access = episodesCheckerHolder.getEpisode(episodeId)
            val accessSeek = access?.seek
            if ((accessSeek ?: 0) >= duration - seekThreshold) {
                _actions.emit(PlayerAction.Play(0))
            } else {
                _actions.emit(PlayerAction.Play(accessSeek))
            }
        }
    }

    private fun loadData(episodeId: EpisodeId) {
        _dataJob?.cancel()
        _dataJob = null
        _dataState.value = LoadingState()
        _episodeId.value = episodeId
        _dataJob = viewModelScope.launch {
            _dataState.update { LoadingState(loading = true) }
            val kodikRequest = sharedPlayerData.kodikRequest
            if (kodikRequest != null && kodikRequest.episodes.any { it.episodeId == episodeId }) {
                loadKodikData(kodikRequest, episodeId)
                return@launch
            }
            // Скачанная серия, а релиза ещё нет в памяти (например, запуск из «Загрузок»
            // без сети): играем локальный файл сразу, не дожидаясь сети и релиза
            val offline = offlineUrls()
            val isOfflineEpisode = offline.containsKey(episodeId)
            if (isOfflineEpisode && releaseInteractor.getCachedFull(episodeId.releaseId) == null) {
                val offlineData = buildOfflinePlayerData(episodeId)
                if (offlineData != null) {
                    _dataState.update { it.copy(data = offlineData, error = null) }
                    playEpisode(episodeId)
                    _dataState.update { it.copy(loading = false) }
                    return@launch
                }
            }
            coRunCatching {
                val timeoutMs = if (isOfflineEpisode) {
                    OFFLINE_RELEASE_LOAD_TIMEOUT_MS
                } else {
                    RELEASE_LOAD_TIMEOUT_MS
                }
                val releases = withTimeoutOrNull(timeoutMs) {
                    releaseInteractor.loadWithFranchises(episodeId.releaseId)
                } ?: throw IllegalStateException("Не удалось загрузить релиз")
                releases.map { it.toPlayerRelease() }
            }.onSuccess { releases ->
                _dataState.update { it.copy(data = PlayerData(releases), error = null) }
                playEpisode(episodeId)
            }.onFailure { error ->
                // Нет сети/сервера, но серия скачана — собираем плейлист из локальных загрузок
                val offlineData = buildOfflinePlayerData(episodeId)
                if (offlineData != null) {
                    _dataState.update { it.copy(data = offlineData, error = null) }
                    playEpisode(episodeId)
                } else {
                    _dataState.update { it.copy(error = error) }
                }
            }
            _dataState.update { it.copy(loading = false) }
        }
    }

    /**
     * Клик по серии в плейлисте Kodik: если серия уже зарезолвлена (или скачана) —
     * играем сразу, иначе резолвим её и перезапускаем плейлист с нужной серии.
     */
    private fun selectKodikEpisode(request: KodikPlayRequest, episodeId: EpisodeId) {
        if (request.episodes.none { it.episodeId == episodeId }) return
        val episode = _dataState.value.data?.getEpisode(episodeId)
        if (episode != null && episode.qualityInfo.available.isNotEmpty()) {
            playEpisode(episodeId)
        } else {
            loadData(episodeId)
        }
    }

    /**
     * Нативное воспроизведение Kodik: резолвит embed-ссылки всего плейлиста озвучки
     * в прямые HLS-потоки (текущая серия — обязательно, остальные параллельно с
     * ограничением), чтобы работали плейлист-шит и автопереход серий как у AniLibria.
     * Скачанные серии играют с локального плейлиста без обращения к сети.
     */
    private suspend fun loadKodikData(request: KodikPlayRequest, targetEpisodeId: EpisodeId) {
        coRunCatching {
            withContext(Dispatchers.Default) {
                if (kodikSessionRequest != request) {
                    kodikSessionRequest = request
                    kodikResolved.clear()
                }
                val offline = offlineUrls()
                val playlist = request.episodes
                val target = playlist.firstOrNull { it.episodeId == targetEpisodeId }
                    ?: throw KodikStreamException("Серия не найдена в плейлисте")
                val targetIsOffline = offline.containsKey(targetEpisodeId)
                val targetQuality = resolveKodikQuality(target, offline, required = true)
                    ?: throw KodikStreamException("Kodik не вернул доступные потоки")
                // Если целевая серия скачана, не ждём резолва остальных серий по сети:
                // они дорезолвятся по требованию при выборе/переходе
                val pending = if (targetIsOffline) {
                    emptyList()
                } else {
                    playlist.filter {
                        it.episodeId != targetEpisodeId && kodikQualityFor(it, offline) == null
                    }
                }
                if (pending.isNotEmpty()) {
                    val semaphore = Semaphore(KODIK_PLAYLIST_CONCURRENCY)
                    coroutineScope {
                        pending.forEach { episode ->
                            launch {
                                semaphore.withPermit {
                                    runCatching { resolveKodikQuality(episode, offline, required = false) }
                                }
                            }
                        }
                    }
                }
                val episodes = playlist.map { item ->
                    val qualityInfo = if (item.episodeId == targetEpisodeId) {
                        targetQuality
                    } else {
                        kodikQualityFor(item, offline)
                            ?: QualityInfo(urlSd = null, urlHd = null, urlFullHd = null)
                    }
                    Episode(
                        id = item.episodeId,
                        title = item.title.ifBlank { "Серия" },
                        qualityInfo = qualityInfo,
                        updatedAt = null,
                        skips = null,
                    )
                }
                val release = PlayerRelease(
                    id = targetEpisodeId.releaseId,
                    name = request.releaseTitle.ifBlank { "Kodik" },
                    episodes = episodes,
                )
                PlayerData(listOf(release))
            }
        }.onSuccess { data ->
            Timber.d(
                "KodikStream: player data ready, episodes=%d, resolved=%d",
                data.episodes.size,
                data.episodes.count { it.qualityInfo.available.isNotEmpty() },
            )
            _dataState.update { it.copy(data = data, error = null) }
            playEpisode(targetEpisodeId)
        }.onFailure { error ->
            Timber.e(error, "KodikStream: player data failed")
            _dataState.update { it.copy(error = error) }
        }
        _dataState.update { it.copy(loading = false) }
    }

    private fun kodikQualityFor(
        episode: KodikPlayEpisode,
        offline: Map<EpisodeId, String>,
    ): QualityInfo? {
        offline[episode.episodeId]?.let { localUri ->
            return QualityInfo(urlSd = localUri, urlHd = null, urlFullHd = null)
        }
        return kodikResolved[episode.episodeId]
    }

    private suspend fun resolveKodikQuality(
        episode: KodikPlayEpisode,
        offline: Map<EpisodeId, String>,
        required: Boolean,
    ): QualityInfo? {
        kodikQualityFor(episode, offline)?.let { return it }
        return try {
            val qualityInfo = kodikRepository.resolveStream(episode.embedLink).toQualityInfo()
            if (qualityInfo.available.isNotEmpty()) {
                kodikResolved[episode.episodeId] = qualityInfo
                qualityInfo
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (required) throw e
            null
        }
    }

    private fun buildOfflinePlayerData(episodeId: EpisodeId): PlayerData? {
        val downloads = offlineDownloadManager.downloads.value
            .filter { it.releaseId == episodeId.releaseId && it.isPlayable }
            .sortedBy { it.createdAt }
        if (downloads.none { it.episodeId == episodeId }) return null
        val episodes = downloads.map { download ->
            Episode(
                id = download.episodeId,
                title = download.episodeTitle.takeIf { it.isNotBlank() } ?: "Серия",
                qualityInfo = QualityInfo(urlSd = null, urlHd = null, urlFullHd = null),
                updatedAt = null,
                skips = null,
            )
        }
        val release = PlayerRelease(
            id = episodeId.releaseId,
            name = downloads.first().releaseTitle.ifBlank { "Загрузки" },
            episodes = episodes,
        )
        return PlayerData(listOf(release))
    }

    private inline fun withData(block: (PlayerData) -> Unit) {
        val data = _dataState.value.data ?: return
        block.invoke(data)
    }

    private inline fun launchWithData(crossinline block: suspend CoroutineScope.(PlayerData) -> Unit) {
        val data = _dataState.value.data ?: return
        viewModelScope.launch {
            block.invoke(this, data)
        }
    }

}
