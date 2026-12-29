package ru.radiationx.anilibria.testutil

import org.junit.Assert.fail
import ru.radiationx.data.entity.domain.Paginated
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId

fun tvRelease(
    id: Int = 1,
    title: String = "Тайтл $id",
    titleEng: String = "Title $id",
    year: String? = "2020",
    season: String? = "Весна",
    series: String? = "1-12",
    genres: List<String> = emptyList(),
    torrentUpdate: Int = 0,
    poster: String? = "//poster/$id",
    link: String = "https://anilibria/$id",
    episodes: List<Episode> = emptyList(),
) = Release(
    id = ReleaseId(id),
    code = ReleaseCode("code-$id"),
    names = listOf(title, titleEng),
    series = series,
    poster = poster,
    torrentUpdate = torrentUpdate,
    status = null,
    statusCode = null,
    types = emptyList(),
    genres = genres,
    voices = emptyList(),
    members = null,
    year = year,
    season = season,
    days = emptyList(),
    description = "Описание $title",
    announce = null,
    favoriteInfo = FavoriteInfo(0, false),
    link = link,
    franchises = emptyList(),
    showDonateDialog = false,
    blockedInfo = BlockedInfo(false, null),
    moonwalkLink = null,
    episodes = episodes,
    sourceEpisodes = emptyList(),
    externalPlaylists = emptyList(),
    rutubePlaylist = emptyList(),
    torrents = emptyList(),
)

fun tvAccess(
    episode: String,
    releaseId: Int,
    lastAccess: Long,
    seek: Long = 0L,
    isViewed: Boolean = false,
): EpisodeAccess = EpisodeAccess(
    id = EpisodeId(episode, ReleaseId(releaseId)),
    seek = seek,
    isViewed = isViewed,
    lastAccess = lastAccess,
)

fun <T> tvPage(data: List<T>, page: Int = 1, hasMore: Boolean = false): Paginated<T> = Paginated(
    data = data,
    page = page,
    allPages = if (hasMore) page + 1 else page,
    perPage = 10,
    allItems = if (hasMore) (page + 1) * 10 else data.size,
)

fun awaitCondition(timeoutMs: Long = 3_000L, block: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (!block()) {
        if (System.currentTimeMillis() > deadline) {
            fail("Условие не выполнено за $timeoutMs мс")
        }
        Thread.sleep(5)
    }
}
