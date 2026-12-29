package ru.radiationx.anilibria.navigation

import ru.radiationx.anilibria.common.fragment.GuidedRouter
import ru.radiationx.anilibria.screen.AuthCredentialsGuidedScreen
import ru.radiationx.anilibria.screen.AuthGuidedScreen
import ru.radiationx.anilibria.screen.AuthOtpGuidedScreen
import ru.radiationx.anilibria.screen.ConfigScreen
import ru.radiationx.anilibria.screen.DetailOtherGuidedScreen
import ru.radiationx.anilibria.screen.DetailsScreen
import ru.radiationx.anilibria.screen.GuidedScreen
import ru.radiationx.anilibria.screen.MainPagesScreen
import ru.radiationx.anilibria.screen.PlayerEndEpisodeGuidedScreen
import ru.radiationx.anilibria.screen.PlayerEndSeasonGuidedScreen
import ru.radiationx.anilibria.screen.PlayerEpisodesGuidedScreen
import ru.radiationx.anilibria.screen.PlayerQualityGuidedScreen
import ru.radiationx.anilibria.screen.PlayerScreen
import ru.radiationx.anilibria.screen.PlayerSpeedGuidedScreen
import ru.radiationx.anilibria.screen.ScheduleScreen
import ru.radiationx.anilibria.screen.SearchCompletedGuidedScreen
import ru.radiationx.anilibria.screen.SearchGenreGuidedScreen
import ru.radiationx.anilibria.screen.SearchScreen
import ru.radiationx.anilibria.screen.SearchSeasonGuidedScreen
import ru.radiationx.anilibria.screen.SearchSortGuidedScreen
import ru.radiationx.anilibria.screen.SearchYearGuidedScreen
import ru.radiationx.anilibria.screen.SuggestionsScreen
import ru.radiationx.anilibria.screen.TvScreen
import ru.radiationx.anilibria.screen.UpdateScreen
import ru.radiationx.anilibria.screen.UpdateSourceScreen
import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import java.net.URLDecoder
import java.net.URLEncoder

data class TvNavigationSnapshot(
    val mainStack: List<TvStackEntry>,
    val guidedStack: List<GuidedStackEntry>,
)

/**
 * Сериализация стеков [TvRouter] и [GuidedRouter] для сохранения после process death.
 * Формат — построчный текст с URL-кодированием параметров (без Android-зависимостей,
 * поэтому кодируется/декодируется обычными JVM-тестами).
 *
 * Строка: `M:<id>:<type>[:<param>...]` для основного стека,
 *         `G:<id>:<type>[:<param>...]` для guided-стека.
 */
object TvNavigationState {

    private const val VERSION = "v1"
    private const val MAIN_PREFIX = "M"
    private const val GUIDED_PREFIX = "G"
    private const val SEPARATOR = ":"

    private const val TYPE_CONFIG = "config"
    private const val TYPE_MAIN_PAGES = "main_pages"
    private const val TYPE_SCHEDULE = "schedule"
    private const val TYPE_UPDATE = "update"
    private const val TYPE_SUGGESTIONS = "suggestions"
    private const val TYPE_SEARCH = "search"
    private const val TYPE_DETAILS = "details"
    private const val TYPE_PLAYER = "player"

    private const val TYPE_AUTH = "auth"
    private const val TYPE_AUTH_CREDENTIALS = "auth_credentials"
    private const val TYPE_AUTH_OTP = "auth_otp"
    private const val TYPE_UPDATE_SOURCE = "update_source"
    private const val TYPE_DETAIL_OTHER = "detail_other"
    private const val TYPE_SEARCH_YEAR = "search_year"
    private const val TYPE_SEARCH_SEASON = "search_season"
    private const val TYPE_SEARCH_GENRE = "search_genre"
    private const val TYPE_SEARCH_SORT = "search_sort"
    private const val TYPE_SEARCH_COMPLETED = "search_completed"
    private const val TYPE_PLAYER_QUALITY = "player_quality"
    private const val TYPE_PLAYER_SPEED = "player_speed"
    private const val TYPE_PLAYER_EPISODES = "player_episodes"
    private const val TYPE_PLAYER_END_EPISODE = "player_end_episode"
    private const val TYPE_PLAYER_END_SEASON = "player_end_season"

    fun encode(router: TvRouter, guidedRouter: GuidedRouter): String = buildString {
        appendLine(VERSION)
        router.stack.forEach { entry ->
            appendLine(encodeEntry(MAIN_PREFIX, entry.id, encodeMainScreen(entry.screen)))
        }
        guidedRouter.stack.forEach { entry ->
            appendLine(encodeEntry(GUIDED_PREFIX, entry.id, encodeGuidedScreen(entry.screen)))
        }
    }.trimEnd('\n')

    /**
     * Возвращает [TvNavigationSnapshot] или null, если состояние пустое/повреждённое
     * или имеет неизвестную версию формата.
     */
    fun decode(state: String): TvNavigationSnapshot? {
        if (state.isBlank()) return null
        val lines = state.split('\n').map { it.trimEnd('\r') }
        if (lines.firstOrNull() != VERSION) return null

        val mainStack = mutableListOf<TvStackEntry>()
        val guidedStack = mutableListOf<GuidedStackEntry>()

        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            val fields = line.split(SEPARATOR)
            if (fields.size < 3) continue
            val prefix = fields[0]
            val id = fields[1].toLongOrNull() ?: continue
            val type = fields[2]
            val params = fields.drop(3).map(::decodeField)
            when (prefix) {
                MAIN_PREFIX -> decodeMainScreen(type, params)?.let { mainStack.add(TvStackEntry(id, it)) }
                GUIDED_PREFIX -> decodeGuidedScreen(type, params)?.let { guidedStack.add(GuidedStackEntry(id, it)) }
            }
        }

        return TvNavigationSnapshot(mainStack, guidedStack)
    }

    private fun encodeEntry(prefix: String, id: Long, typeAndParams: Pair<String, List<String>>): String =
        buildList {
            add(prefix)
            add(id.toString())
            add(typeAndParams.first)
            typeAndParams.second.forEach { add(encodeField(it)) }
        }.joinToString(SEPARATOR)

    private fun encodeMainScreen(screen: TvScreen): Pair<String, List<String>> = when (screen) {
        is ConfigScreen -> TYPE_CONFIG to emptyList()
        is MainPagesScreen -> TYPE_MAIN_PAGES to emptyList()
        is ScheduleScreen -> TYPE_SCHEDULE to emptyList()
        is UpdateScreen -> TYPE_UPDATE to emptyList()
        is SuggestionsScreen -> TYPE_SUGGESTIONS to emptyList()
        is SearchScreen -> TYPE_SEARCH to emptyList()
        is DetailsScreen -> TYPE_DETAILS to listOf(screen.releaseId.id.toString())
        is PlayerScreen -> TYPE_PLAYER to encodePlayerParams(screen.releaseId, screen.episodeId)
    }

    private fun encodeGuidedScreen(screen: GuidedScreen): Pair<String, List<String>> = when (screen) {
        is AuthGuidedScreen -> TYPE_AUTH to emptyList()
        is AuthCredentialsGuidedScreen -> TYPE_AUTH_CREDENTIALS to emptyList()
        is AuthOtpGuidedScreen -> TYPE_AUTH_OTP to emptyList()
        is UpdateSourceScreen -> TYPE_UPDATE_SOURCE to emptyList()
        is DetailOtherGuidedScreen -> TYPE_DETAIL_OTHER to listOf(screen.releaseId.id.toString())
        is SearchYearGuidedScreen -> TYPE_SEARCH_YEAR to screen.values
        is SearchSeasonGuidedScreen -> TYPE_SEARCH_SEASON to screen.values
        is SearchGenreGuidedScreen -> TYPE_SEARCH_GENRE to screen.values
        is SearchSortGuidedScreen -> TYPE_SEARCH_SORT to listOf(screen.sort.name)
        is SearchCompletedGuidedScreen -> TYPE_SEARCH_COMPLETED to listOf(screen.onlyCompleted.toString())
        is PlayerQualityGuidedScreen -> TYPE_PLAYER_QUALITY to encodePlayerParams(screen.releaseId, screen.episodeId)
        is PlayerSpeedGuidedScreen -> TYPE_PLAYER_SPEED to encodePlayerParams(screen.releaseId, screen.episodeId)
        is PlayerEpisodesGuidedScreen -> TYPE_PLAYER_EPISODES to encodePlayerParams(screen.releaseId, screen.episodeId)
        is PlayerEndEpisodeGuidedScreen -> TYPE_PLAYER_END_EPISODE to encodePlayerParams(screen.releaseId, screen.episodeId)
        is PlayerEndSeasonGuidedScreen -> TYPE_PLAYER_END_SEASON to encodePlayerParams(screen.releaseId, screen.episodeId)
    }

    private fun encodePlayerParams(releaseId: ReleaseId, episodeId: EpisodeId?): List<String> =
        listOf(
            releaseId.id.toString(),
            episodeId?.id.orEmpty(),
            episodeId?.releaseId?.id?.toString().orEmpty(),
        )

    private fun decodeMainScreen(type: String, params: List<String>): TvScreen? = when (type) {
        TYPE_CONFIG -> ConfigScreen()
        TYPE_MAIN_PAGES -> MainPagesScreen()
        TYPE_SCHEDULE -> ScheduleScreen()
        TYPE_UPDATE -> UpdateScreen()
        TYPE_SUGGESTIONS -> SuggestionsScreen()
        TYPE_SEARCH -> SearchScreen()
        TYPE_DETAILS -> decodeReleaseId(params, 0)?.let { DetailsScreen(it) }
        TYPE_PLAYER -> decodeReleaseId(params, 0)?.let { releaseId ->
            PlayerScreen(releaseId, decodeEpisodeId(params, 1, releaseId))
        }
        else -> null
    }

    private fun decodeGuidedScreen(type: String, params: List<String>): GuidedScreen? = when (type) {
        TYPE_AUTH -> AuthGuidedScreen()
        TYPE_AUTH_CREDENTIALS -> AuthCredentialsGuidedScreen()
        TYPE_AUTH_OTP -> AuthOtpGuidedScreen()
        TYPE_UPDATE_SOURCE -> UpdateSourceScreen()
        TYPE_DETAIL_OTHER -> decodeReleaseId(params, 0)?.let { DetailOtherGuidedScreen(it) }
        TYPE_SEARCH_YEAR -> SearchYearGuidedScreen(params)
        TYPE_SEARCH_SEASON -> SearchSeasonGuidedScreen(params)
        TYPE_SEARCH_GENRE -> SearchGenreGuidedScreen(params)
        TYPE_SEARCH_SORT -> params.firstOrNull()?.let { name ->
            SearchForm.Sort.entries.firstOrNull { it.name == name }
        }?.let { SearchSortGuidedScreen(it) }
        TYPE_SEARCH_COMPLETED -> SearchCompletedGuidedScreen(params.firstOrNull()?.toBooleanStrictOrNull() ?: false)
        TYPE_PLAYER_QUALITY -> decodePlayerParams(params)?.let { (releaseId, episodeId) ->
            PlayerQualityGuidedScreen(releaseId, episodeId)
        }
        TYPE_PLAYER_SPEED -> decodePlayerParams(params)?.let { (releaseId, episodeId) ->
            PlayerSpeedGuidedScreen(releaseId, episodeId)
        }
        TYPE_PLAYER_EPISODES -> decodePlayerParams(params)?.let { (releaseId, episodeId) ->
            PlayerEpisodesGuidedScreen(releaseId, episodeId)
        }
        TYPE_PLAYER_END_EPISODE -> decodePlayerParams(params)?.let { (releaseId, episodeId) ->
            PlayerEndEpisodeGuidedScreen(releaseId, episodeId)
        }
        TYPE_PLAYER_END_SEASON -> decodePlayerParams(params)?.let { (releaseId, episodeId) ->
            PlayerEndSeasonGuidedScreen(releaseId, episodeId)
        }
        else -> null
    }

    private fun decodeReleaseId(params: List<String>, index: Int): ReleaseId? =
        params.getOrNull(index)?.toIntOrNull()?.let(::ReleaseId)

    private fun decodeEpisodeId(params: List<String>, index: Int, fallbackReleaseId: ReleaseId): EpisodeId? {
        val episodeId = params.getOrNull(index)?.takeIf { it.isNotEmpty() } ?: return null
        val releaseId = params.getOrNull(index + 1)?.toIntOrNull()?.let(::ReleaseId) ?: fallbackReleaseId
        return EpisodeId(episodeId, releaseId)
    }

    private fun decodePlayerParams(params: List<String>): Pair<ReleaseId, EpisodeId?>? {
        val releaseId = decodeReleaseId(params, 0) ?: return null
        return releaseId to decodeEpisodeId(params, 1, releaseId)
    }

    private fun encodeField(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun decodeField(value: String): String = runCatching {
        URLDecoder.decode(value, Charsets.UTF_8.name())
    }.getOrDefault(value)
}
