package ru.radiationx.data.entity.domain.kodik

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

/** Серия Kodik в плейлисте нативного плеера. */
@Parcelize
data class KodikPlayEpisode(
    val episodeId: EpisodeId,
    val title: String,
    val embedLink: String,
) : Parcelable

/**
 * Запрос на нативное воспроизведение серии Kodik в VideoPlayerActivity:
 * плеер сам резолвит embed-ссылки в прямые HLS-потоки и играет их через ExoPlayer.
 * [playlist] — упорядоченный список серий озвучки (для плейлиста и автоперехода);
 * если пуст, плейлист состоит из одной текущей серии.
 */
@Parcelize
data class KodikPlayRequest(
    val episodeId: EpisodeId,
    val embedLink: String,
    val releaseTitle: String,
    val episodeTitle: String,
    val playlist: List<KodikPlayEpisode> = emptyList(),
) : Parcelable {

    /** Гарантированный непустой плейлист с текущей серией. */
    val episodes: List<KodikPlayEpisode>
        get() {
            if (playlist.isEmpty()) {
                return listOf(KodikPlayEpisode(episodeId, episodeTitle, embedLink))
            }
            return playlist
        }

    companion object {
        /**
         * @param episodeId id серии для офлайн-загрузок: если серия скачана,
         * плеер сыграет локальный файл. Если не задан — берётся синтетический id.
         * @param playlist упорядоченные серии озвучки; текущая серия добавляется,
         * если её нет в списке.
         */
        fun create(
            embedLink: String,
            releaseTitle: String,
            episodeTitle: String,
            episodeId: EpisodeId? = null,
            playlist: List<KodikPlayEpisode> = emptyList(),
        ): KodikPlayRequest {
            val link = embedLink.trim()
            val title = episodeTitle.trim()
            val currentId = episodeId ?: KodikPlayIds.episodeId(
                link,
                ReleaseId(KodikPlayIds.STANDALONE_RELEASE_ID),
            )
            val current = KodikPlayEpisode(
                episodeId = currentId,
                title = title.ifBlank { "Серия" },
                embedLink = link,
            )
            val entries = when {
                playlist.isEmpty() -> listOf(current)
                playlist.none { it.episodeId == currentId } -> listOf(current) + playlist
                else -> playlist
            }
            return KodikPlayRequest(
                episodeId = currentId,
                embedLink = link,
                releaseTitle = releaseTitle.trim(),
                episodeTitle = title,
                playlist = entries,
            )
        }
    }
}
