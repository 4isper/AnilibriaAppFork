package ru.radiationx.anilibria.ui.activities.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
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
import ru.radiationx.anilibria.ui.activities.player.di.SharedPlayerData
import ru.radiationx.anilibria.ui.activities.player.mappers.toDataState
import ru.radiationx.anilibria.ui.activities.player.mappers.toPlayerRelease
import ru.radiationx.anilibria.ui.activities.player.mappers.toState
import ru.radiationx.anilibria.ui.activities.player.models.LoadingState
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.anilibria.ui.activities.player.models.PlayerAction
import ru.radiationx.anilibria.ui.activities.player.models.PlayerData
import ru.radiationx.anilibria.ui.activities.player.models.PlayerDataState
import ru.radiationx.anilibria.ui.activities.player.models.PlayerRelease
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.mapper.toQualityInfo
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.repository.HistoryRepository
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.shared.ktx.coRunCatching
import java.util.concurrent.TimeUnit

class PlayerViewModel constructor(
    private val sharedPlayerData: SharedPlayerData,
    private val releaseInteractor: ReleaseInteractor,
    private val historyRepository: HistoryRepository,
    private val episodesCheckerHolder: EpisodesCheckerHolder,
    private val preferencesHolder: PreferencesHolder,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val kodikRepository: KodikRepository,
) : ViewModel() {

    companion object {
        private val seekThreshold = TimeUnit.SECONDS.toMillis(10)
    }


    private val _episodeId = sharedPlayerData.episodeId
    val episodeId = _episodeId.asStateFlow()

    private val _dataState = sharedPlayerData.dataState
    private var _dataJob: Job? = null

    private val _loadingState = MutableStateFlow(LoadingState<PlayerDataState>())
    val loadingState = _loadingState.asStateFlow()

    private val _actions = MutableSharedFlow<PlayerAction>()
    val actions = _actions.asSharedFlow()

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

        sharedPlayerData.onEpisodeSelected.onEach {
            playEpisode(it)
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
    fun saveEpisodeSeek(episodeId: EpisodeId, seek: Long) {
        // Позиции Kodik-серий не пишем в хранилище просмотров AniLiberty
        if (sharedPlayerData.kodikRequest != null) return
        GlobalScope.launch {
            releaseInteractor.setAccessSeek(episodeId, seek)
        }
    }

    private fun playEpisode(episodeId: EpisodeId) {
        launchWithData { data ->
            val quality = preferencesHolder.playerQuality.value
            val access = episodesCheckerHolder.getEpisode(episodeId)
            val offline = offlineUrls()
            val episodeStates = data.episodes.map { it.toState(quality, offline[it.id]) }
            val action = PlayerAction.PlayEpisode(episodeStates, episodeId, access?.seek ?: 0)
            _actions.emit(action)
        }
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
            if (kodikRequest != null && kodikRequest.episodeId == episodeId) {
                loadKodikData(kodikRequest)
                return@launch
            }
            coRunCatching {
                releaseInteractor
                    .loadWithFranchises(episodeId.releaseId)
                    .map { it.toPlayerRelease() }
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
     * Нативное воспроизведение серии Kodik: резолвит embed-ссылку в прямые HLS-потоки
     * и отдаёт их плееру как обычную серию с качествами SD/HD/FULLHD.
     */
    private suspend fun loadKodikData(request: KodikPlayRequest) {
        coRunCatching {
            // Скачанная серия играет с локального плейлиста без обращения к сети
            val localUri = offlineDownloadManager.completedLocalUri(request.episodeId)
            val qualityInfo = if (localUri != null) {
                QualityInfo(urlSd = localUri, urlHd = null, urlFullHd = null)
            } else {
                kodikRepository.resolveStream(request.embedLink).toQualityInfo()
            }
            val episode = Episode(
                id = request.episodeId,
                title = request.episodeTitle.ifBlank { "Смотреть" },
                qualityInfo = qualityInfo,
                updatedAt = null,
                skips = null,
            )
            val release = PlayerRelease(
                id = request.episodeId.releaseId,
                name = request.releaseTitle.ifBlank { "Kodik" },
                episodes = listOf(episode),
            )
            PlayerData(listOf(release))
        }.onSuccess { data ->
            timber.log.Timber.d("KodikStream: player data ready")
            _dataState.update { it.copy(data = data, error = null) }
            playEpisode(request.episodeId)
        }.onFailure { error ->
            timber.log.Timber.e(error, "KodikStream: player data failed")
            _dataState.update { it.copy(error = error) }
        }
        _dataState.update { it.copy(loading = false) }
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

