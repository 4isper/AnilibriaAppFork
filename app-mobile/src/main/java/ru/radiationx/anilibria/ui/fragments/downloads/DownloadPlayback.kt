package ru.radiationx.anilibria.ui.fragments.downloads

import ru.radiationx.data.entity.domain.kodik.KodikPlayEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.data.offline.OfflineDownload

/**
 * Запрос нативного плеера для скачанной серии:
 * - Kodik-запись (есть embedLink) → [KodikPlayRequest] с плейлистом из скачанных серий
 *   того же релиза, чтобы плеер играл локальные файлы, а не грузил релиз AniLibria;
 * - AniLibria-запись → null (плеер запускается по episodeId).
 */
fun buildKodikDownloadPlayRequest(
    item: OfflineDownload,
    downloads: List<OfflineDownload>,
): KodikPlayRequest? {
    val link = item.embedLink?.takeIf { it.isNotBlank() } ?: return null
    val playlist = downloads
        .filter { it.releaseId == item.releaseId && it.isPlayable && !it.embedLink.isNullOrBlank() }
        .sortedBy { it.createdAt }
        .map { record ->
            KodikPlayEpisode(
                episodeId = record.episodeId,
                title = record.episodeTitle.ifBlank { "Серия" },
                embedLink = record.embedLink.orEmpty(),
            )
        }
    return KodikPlayRequest.create(
        embedLink = link,
        releaseTitle = item.releaseTitle,
        episodeTitle = item.episodeTitle,
        episodeId = item.episodeId,
        playlist = playlist,
    )
}
