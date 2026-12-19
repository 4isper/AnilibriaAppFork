package ru.radiationx.anilibria.ui.activities.player.di

import kotlinx.coroutines.flow.MutableStateFlow
import ru.radiationx.anilibria.ui.activities.player.models.LoadingState
import ru.radiationx.anilibria.ui.activities.player.models.PlayerData
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.shared.ktx.EventFlow

/**
 * Состояние текущей сессии плеера. Одно на приложение: экран плеера один,
 * а [attach] вызывается в onCreate активности до создания ViewModel.
 */
class SharedPlayerData {

    private var episodeIdFlow: MutableStateFlow<EpisodeId>? = null

    val episodeId: MutableStateFlow<EpisodeId>
        get() = checkNotNull(episodeIdFlow) { "SharedPlayerData.attach() must be called first" }

    val dataState = MutableStateFlow(LoadingState<PlayerData>())

    val onEpisodeSelected = EventFlow<EpisodeId>()

    fun attach(episodeId: EpisodeId) {
        episodeIdFlow = MutableStateFlow(episodeId)
        dataState.value = LoadingState()
    }
}
