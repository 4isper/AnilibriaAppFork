package ru.radiationx.anilibria.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import ru.radiationx.anilibria.R

@Serializable
sealed interface AppRoute : NavKey

/** Корневые маршруты нижних вкладок. */
@Serializable
sealed interface TabRoute : AppRoute

@Serializable
data object FeedTabRoute : TabRoute

@Serializable
data object FavoritesTabRoute : TabRoute

@Serializable
data object CatalogTabRoute : TabRoute

@Serializable
data object KodikTabRoute : TabRoute

@Serializable
data object YoutubeTabRoute : TabRoute

@Serializable
data object OtherTabRoute : TabRoute

val MainTabRoutes: List<TabRoute> = listOf(
    FeedTabRoute,
    FavoritesTabRoute,
    CatalogTabRoute,
    KodikTabRoute,
    YoutubeTabRoute,
    OtherTabRoute,
)

data class MainTab(
    val titleRes: Int,
    val iconRes: Int,
    val route: TabRoute,
)

val AllMainTabs: List<MainTab> = listOf(
    MainTab(R.string.fragment_title_releases, R.drawable.ic_newspaper, FeedTabRoute),
    MainTab(R.string.fragment_title_favorites, R.drawable.ic_star, FavoritesTabRoute),
    MainTab(R.string.fragment_title_search, R.drawable.ic_toolbar_search, CatalogTabRoute),
    MainTab(R.string.fragment_title_kodik, R.drawable.ic_movie_24, KodikTabRoute),
    MainTab(R.string.fragment_title_youtube, R.drawable.ic_youtube, YoutubeTabRoute),
    MainTab(R.string.fragment_title_other, R.drawable.ic_other, OtherTabRoute),
)

/** Вложенные экраны. */
@Serializable
data class ReleaseRoute(
    val id: Int? = null,
    val code: String? = null,
) : AppRoute

@Serializable
data class ScheduleRoute(val day: Int? = null) : AppRoute

@Serializable
data class CatalogRoute(val genre: String? = null) : AppRoute

/** Экран тайтла Kodik (все озвучки и серии выбранного тайтла). */
@Serializable
data class KodikTitleRoute(
    val id: String? = null,
    val shikimoriId: String? = null,
    val kinopoiskId: String? = null,
    val titleOrig: String? = null,
    val year: Int? = null,
    val title: String? = null,
) : AppRoute

/** Локальные офлайн-загрузки серий. */
@Serializable
data object DownloadsRoute : AppRoute

@Serializable
data class HistoryRoute(val importUri: String? = null) : AppRoute

@Serializable
data object DonationDetailRoute : AppRoute

@Serializable
data class TeamsRoute(val query: String? = null) : AppRoute

@Serializable
data class StaticPageRoute(
    val path: String,
    val title: String? = null,
) : AppRoute

@Serializable
data object SettingsRoute : AppRoute

@Serializable
data class UpdateCheckerRoute(val force: Boolean = false) : AppRoute

/** Флоу авторизации: finishChain() закрывает все подряд идущие Auth-экраны. */
@Serializable
sealed interface AuthRoute : AppRoute

@Serializable
data object AuthMainRoute : AuthRoute

@Serializable
data class Auth2FaCodeRoute(
    val login: String,
    val password: String,
) : AuthRoute

@Serializable
data class AuthSocialRoute(val key: String) : AuthRoute

@Serializable
data class AuthVkRoute(val url: String) : AuthRoute

/** Экраны без нижней панели вкладок. */
val AppRoute.isFullscreenRoute: Boolean
    get() = this is AuthRoute || this == SettingsRoute || this is UpdateCheckerRoute
