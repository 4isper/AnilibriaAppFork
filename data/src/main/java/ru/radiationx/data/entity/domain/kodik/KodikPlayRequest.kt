package ru.radiationx.data.entity.domain.kodik

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

/**
 * Запрос на нативное воспроизведение серии Kodik в VideoPlayerActivity:
 * плеер сам резолвит embed-ссылку в прямые HLS-потоки и играет их через ExoPlayer.
 */
@Parcelize
data class KodikPlayRequest(
    val episodeId: EpisodeId,
    val embedLink: String,
    val releaseTitle: String,
    val episodeTitle: String,
) : Parcelable {

    companion object {
        /**
         * @param episodeId id серии для офлайн-загрузок: если серия скачана,
         * плеер сыграет локальный файл. Если не задан — берётся синтетический id.
         */
        fun create(
            embedLink: String,
            releaseTitle: String,
            episodeTitle: String,
            episodeId: EpisodeId? = null,
        ): KodikPlayRequest {
            val link = embedLink.trim()
            return KodikPlayRequest(
                episodeId = episodeId ?: KodikPlayIds.episodeId(
                    link,
                    ReleaseId(KodikPlayIds.STANDALONE_RELEASE_ID),
                ),
                embedLink = link,
                releaseTitle = releaseTitle.trim(),
                episodeTitle = episodeTitle.trim(),
            )
        }
    }
}
