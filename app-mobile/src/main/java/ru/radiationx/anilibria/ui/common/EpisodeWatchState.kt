package ru.radiationx.anilibria.ui.common

import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.shared.ktx.asTimeSecString
import java.util.Date

/**
 * Отметка о просмотре серии для списков: галочка «просмотрено» и подпись
 * позиции, на которой остановился просмотр.
 */
data class EpisodeWatchState(
    val isViewed: Boolean = false,
    val subtitle: String? = null,
)

/** «Остановлена на 12:34» для сохранённой позиции просмотра; null — позиции нет. */
fun stoppedAtSubtitle(seekMs: Long): String? =
    if (seekMs > 0L) "Остановлена на ${Date(seekMs).asTimeSecString()}" else null

/** Отметка о просмотре из сохранённой позиции Kodik-серии. */
fun KodikPlaybackPosition?.toWatchState(): EpisodeWatchState = EpisodeWatchState(
    isViewed = this?.viewed == true,
    subtitle = this?.takeIf { it.viewed }?.let { stoppedAtSubtitle(it.positionMs) },
)

/** Отметка о просмотре из истории просмотров AniLiberty. */
fun EpisodeAccess?.toWatchState(): EpisodeWatchState = EpisodeWatchState(
    isViewed = this?.isViewed == true,
    subtitle = this?.takeIf { it.isViewed }?.let { stoppedAtSubtitle(it.seek) },
)
