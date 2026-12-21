package ru.radiationx.anilibria.ui.fragments.release.details

import ru.radiationx.anilibria.ui.fragments.downloads.chooseOnlineDownloadQuality
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.types.EpisodeId

/** План одной загрузки из пакетной постановки серий страницы релиза. */
sealed interface BatchDownloadPlan {
    data class Online(
        val episodeId: EpisodeId,
        val quality: PlayerQuality,
        val url: String,
    ) : BatchDownloadPlan

    data class Kodik(
        val episodeId: EpisodeId,
        val embedLink: String,
    ) : BatchDownloadPlan
}

/**
 * Доступные качества для пакетного шита:
 * для Kodik — все (ближайшее выберется при резолве потока),
 * для ONLINE — объединение флагов выбранных серий.
 */
fun batchDownloadQualityOptions(episodes: List<ReleaseEpisodeItemState>): List<PlayerQuality> {
    val hasKodik = episodes.any { it.type == ReleaseEpisodeItemType.KODIK }
    if (hasKodik) return PlayerQuality.entries.toList()
    return PlayerQuality.entries.filter { quality ->
        episodes.any { episode ->
            episode.type == ReleaseEpisodeItemType.ONLINE && when (quality) {
                PlayerQuality.SD -> episode.hasSd
                PlayerQuality.HD -> episode.hasHd
                PlayerQuality.FULLHD -> episode.hasFullHd
            }
        }
    }
}

/**
 * Строит список загрузок для пакетной постановки в очередь:
 * пропускает уже скачанные/активные серии, серии без ссылки/качества и неподходящие типы.
 */
fun planReleaseBatchDownloads(
    episodes: List<ReleaseEpisodeItemState>,
    preferred: PlayerQuality,
    kodikLinks: Map<EpisodeId, String>,
    onlineEpisodes: Map<EpisodeId, Episode>,
    skipEpisodeIds: Set<EpisodeId>,
): List<BatchDownloadPlan> {
    val plans = mutableListOf<BatchDownloadPlan>()
    episodes.forEach { state ->
        if (state.id in skipEpisodeIds) return@forEach
        when (state.type) {
            ReleaseEpisodeItemType.KODIK -> {
                val link = kodikLinks[state.id]?.takeIf { it.isNotBlank() } ?: return@forEach
                plans += BatchDownloadPlan.Kodik(episodeId = state.id, embedLink = link)
            }

            ReleaseEpisodeItemType.ONLINE -> {
                val quality = chooseOnlineDownloadQuality(
                    preferred = preferred,
                    hasSd = state.hasSd,
                    hasHd = state.hasHd,
                    hasFullHd = state.hasFullHd,
                ) ?: return@forEach
                val url = onlineEpisodes[state.id]
                    ?.qualityInfo
                    ?.getUrlFor(quality)
                    ?.takeIf { it.isNotBlank() }
                    ?: return@forEach
                plans += BatchDownloadPlan.Online(
                    episodeId = state.id,
                    quality = quality,
                    url = url,
                )
            }

            else -> Unit
        }
    }
    return plans
}
