package ru.radiationx.anilibria.ui.fragments.schedule

import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.ReleaseRoute
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.anilibria.model.ScheduleItemState
import ru.radiationx.anilibria.model.toState
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.schedule.ScheduleDay
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.repository.ScheduleRepository
import ru.radiationx.shared.ktx.EventFlow
import ru.radiationx.shared.ktx.asDayName
import ru.radiationx.shared.ktx.coRunCatching
import ru.radiationx.shared_app.common.SystemUtils
import java.util.Calendar

data class ScheduleExtra(
    val day: Int?,
)

class ScheduleViewModel constructor(
    private val argExtra: ScheduleExtra,
    private val scheduleRepository: ScheduleRepository,
    private val navigator: AppNavigator,
    private val errorHandler: IErrorHandler,
    private val systemUtils: SystemUtils,
    private val shortcutHelper: ShortcutHelper
) : ViewModel() {

    private var firstData = true

    private val _state = MutableStateFlow(ScheduleScreenState())
    val state = _state.asStateFlow()

    private val _scrollEvent = EventFlow<ScheduleDayState>()
    val scrollEvent = _scrollEvent.observe()

    private val currentDays = mutableListOf<ScheduleDay>()

    init {
        scheduleRepository
            .observeSchedule()
            .onEach { scheduleDays ->
                currentDays.clear()
                currentDays.addAll(scheduleDays)
                val dayStates = scheduleDays.map { scheduleDay ->
                    val calendarDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
                    var dayName = scheduleDay.day.asDayName()
                    if (scheduleDay.day == calendarDay) {
                        dayName += " (сегодня)"
                    }
                    val items = scheduleDay.items.map { it.toState() }
                    ScheduleDayState(dayName, items)
                }

                _state.update {
                    it.copy(dayItems = dayStates)
                }
                handleFirstData()
            }
            .launchIn(viewModelScope)
    }

    fun onBackPressed() {
        navigator.back()
    }

    fun onHorizontalScroll(position: Int) {
    }

    fun onItemClick(item: ScheduleItemState, position: Int) {
        val releaseItem = findRelease(item.release.id) ?: return
        navigator.navigate(ReleaseRoute(id = releaseItem.id.id, code = releaseItem.code.code))
    }

    fun onCopyClick(item: ReleaseItemState) {
        val releaseItem = findRelease(item.id) ?: return
        systemUtils.copyToClipBoard(releaseItem.link.orEmpty())
    }

    fun onShareClick(item: ReleaseItemState) {
        val releaseItem = findRelease(item.id) ?: return
        systemUtils.shareText(releaseItem.link.orEmpty())
    }

    fun onShortcutClick(item: ReleaseItemState) {
        val releaseItem = findRelease(item.id) ?: return
        shortcutHelper.addShortcut(releaseItem)
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            coRunCatching {
                scheduleRepository.loadSchedule()
            }.onFailure {
                errorHandler.handle(it)
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    private fun findRelease(id: ReleaseId): Release? {
        return currentDays
            .flatMap { it.items }
            .find { it.releaseItem.id == id }
            ?.releaseItem
    }

    private fun handleFirstData() {
        if (firstData) {
            firstData = false
            val currentDay = argExtra.day ?: Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            currentDays
                .indexOfFirst { it.day == currentDay }
                .let { _state.value.dayItems.getOrNull(it) }
                ?.also { _scrollEvent.set(it) }
        }
    }
}