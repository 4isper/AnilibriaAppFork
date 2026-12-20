package ru.radiationx.anilibria.screen

import ru.radiationx.data.entity.domain.search.SearchForm
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId

/** Экраны основного стека (заменяют Cicerone FragmentScreen). */
sealed interface TvScreen

class ConfigScreen : TvScreen
class MainPagesScreen : TvScreen
class ScheduleScreen : TvScreen
class UpdateScreen : TvScreen
class SuggestionsScreen : TvScreen
class SearchScreen : TvScreen

data class DetailsScreen(val releaseId: ReleaseId) : TvScreen

data class PlayerScreen(
    val releaseId: ReleaseId,
    val episodeId: EpisodeId?,
) : TvScreen

/** Полноэкранные мастер-шаги поверх текущего экрана (заменяют GuidedStepSupportFragment). */
sealed interface GuidedScreen

class AuthGuidedScreen : GuidedScreen
class AuthCredentialsGuidedScreen : GuidedScreen
class AuthOtpGuidedScreen : GuidedScreen
class UpdateSourceScreen : GuidedScreen

data class DetailOtherGuidedScreen(val releaseId: ReleaseId) : GuidedScreen

data class SearchYearGuidedScreen(val values: List<String>) : GuidedScreen
data class SearchSeasonGuidedScreen(val values: List<String>) : GuidedScreen
data class SearchGenreGuidedScreen(val values: List<String>) : GuidedScreen
data class SearchSortGuidedScreen(val sort: SearchForm.Sort) : GuidedScreen
data class SearchCompletedGuidedScreen(val onlyCompleted: Boolean) : GuidedScreen

data class PlayerQualityGuidedScreen(
    val releaseId: ReleaseId,
    val episodeId: EpisodeId?,
) : GuidedScreen

data class PlayerSpeedGuidedScreen(
    val releaseId: ReleaseId,
    val episodeId: EpisodeId?,
) : GuidedScreen

data class PlayerEpisodesGuidedScreen(
    val releaseId: ReleaseId,
    val episodeId: EpisodeId?,
) : GuidedScreen

data class PlayerEndEpisodeGuidedScreen(
    val releaseId: ReleaseId,
    val episodeId: EpisodeId?,
) : GuidedScreen

data class PlayerEndSeasonGuidedScreen(
    val releaseId: ReleaseId,
    val episodeId: EpisodeId?,
) : GuidedScreen
