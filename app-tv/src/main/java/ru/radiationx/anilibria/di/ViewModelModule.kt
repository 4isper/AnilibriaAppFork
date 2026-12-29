package ru.radiationx.anilibria.di

import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import ru.radiationx.anilibria.screen.auth.credentials.AuthCredentialsViewModel
import ru.radiationx.anilibria.screen.auth.main.AuthViewModel
import ru.radiationx.anilibria.screen.auth.otp.AuthOtpViewModel
import ru.radiationx.anilibria.screen.config.ConfiguringViewModel
import ru.radiationx.anilibria.screen.details.DetailExtra
import ru.radiationx.anilibria.screen.details.DetailHeaderViewModel
import ru.radiationx.anilibria.screen.details.DetailRecommendsViewModel
import ru.radiationx.anilibria.screen.details.DetailRelatedViewModel
import ru.radiationx.anilibria.screen.details.DetailsViewModel
import ru.radiationx.anilibria.screen.details.other.DetailOtherViewModel
import ru.radiationx.anilibria.screen.launcher.AppLauncherViewModel
import ru.radiationx.anilibria.screen.main.MainFavoritesViewModel
import ru.radiationx.anilibria.screen.main.MainFeedViewModel
import ru.radiationx.anilibria.screen.main.MainScheduleViewModel
import ru.radiationx.anilibria.screen.main.MainViewModel
import ru.radiationx.anilibria.screen.main.MainYouTubeViewModel
import ru.radiationx.anilibria.screen.mainpages.MainPagesViewModel
import ru.radiationx.anilibria.screen.player.end_episode.EndEpisodeViewModel
import ru.radiationx.anilibria.screen.player.end_season.EndSeasonViewModel
import ru.radiationx.anilibria.screen.player.episodes.PlayerEpisodesViewModel
import ru.radiationx.anilibria.screen.player.PlayerExtra
import ru.radiationx.anilibria.screen.player.quality.PlayerQualityViewModel
import ru.radiationx.anilibria.screen.player.speed.PlayerSpeedViewModel
import ru.radiationx.anilibria.screen.player.PlayerViewModel
import ru.radiationx.anilibria.screen.profile.ProfileViewModel
import ru.radiationx.anilibria.screen.schedule.ScheduleViewModel
import ru.radiationx.anilibria.screen.search.SearchFormViewModel
import ru.radiationx.anilibria.screen.search.SearchValuesExtra
import ru.radiationx.anilibria.screen.search.SearchViewModel
import ru.radiationx.anilibria.screen.search.completed.SearchCompletedExtra
import ru.radiationx.anilibria.screen.search.completed.SearchCompletedViewModel
import ru.radiationx.anilibria.screen.search.genre.SearchGenreViewModel
import ru.radiationx.anilibria.screen.search.season.SearchSeasonViewModel
import ru.radiationx.anilibria.screen.search.sort.SearchSortExtra
import ru.radiationx.anilibria.screen.search.sort.SearchSortViewModel
import ru.radiationx.anilibria.screen.search.year.SearchYearViewModel
import ru.radiationx.anilibria.screen.suggestions.SuggestionsRecommendsViewModel
import ru.radiationx.anilibria.screen.suggestions.SuggestionsResultViewModel
import ru.radiationx.anilibria.screen.suggestions.SuggestionsRowsViewModel
import ru.radiationx.anilibria.screen.update.UpdateViewModel
import ru.radiationx.anilibria.screen.update.source.UpdateSourceViewModel
import ru.radiationx.anilibria.screen.watching.WatchingContinueViewModel
import ru.radiationx.anilibria.screen.watching.WatchingFavoritesViewModel
import ru.radiationx.anilibria.screen.watching.WatchingHistoryViewModel
import ru.radiationx.anilibria.screen.watching.WatchingRecommendsViewModel
import ru.radiationx.anilibria.screen.watching.WatchingViewModel
import ru.radiationx.anilibria.screen.youtube.YouTubeViewModel

val viewModelModule: Module = module {

    viewModelOf(::AuthCredentialsViewModel)
    viewModelOf(::AuthViewModel)
    viewModelOf(::AuthOtpViewModel)
    viewModelOf(::ConfiguringViewModel)
    viewModelOf(::AppLauncherViewModel)
    viewModelOf(::MainFavoritesViewModel)
    viewModelOf(::MainFeedViewModel)
    viewModelOf(::MainScheduleViewModel)
    viewModelOf(::MainViewModel)
    viewModelOf(::MainYouTubeViewModel)
    viewModelOf(::MainPagesViewModel)
    viewModelOf(::PlayerSpeedViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::ScheduleViewModel)
    viewModelOf(::SearchFormViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::SuggestionsRecommendsViewModel)
    viewModelOf(::SuggestionsResultViewModel)
    viewModelOf(::SuggestionsRowsViewModel)
    viewModelOf(::UpdateViewModel)
    viewModelOf(::UpdateSourceViewModel)
    viewModelOf(::WatchingContinueViewModel)
    viewModelOf(::WatchingFavoritesViewModel)
    viewModelOf(::WatchingHistoryViewModel)
    viewModelOf(::WatchingRecommendsViewModel)
    viewModelOf(::WatchingViewModel)
    viewModelOf(::YouTubeViewModel)

    viewModel { (extra: DetailExtra) ->
        DetailHeaderViewModel(
            extra,
            get(), get(), get(), get(),
            get(), get(), get()
        )
    }
    viewModel { (extra: DetailExtra) ->
        DetailRecommendsViewModel(extra, get(), get(), get(), get())
    }
    viewModel { (extra: DetailExtra) ->
        DetailRelatedViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: DetailExtra) ->
        DetailsViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: DetailExtra) ->
        DetailOtherViewModel(extra, get(), get())
    }

    viewModel { (extra: SearchCompletedExtra) ->
        SearchCompletedViewModel(extra, get(), get())
    }
    viewModel { (extra: SearchSortExtra) ->
        SearchSortViewModel(extra, get(), get())
    }
    viewModel { (extra: SearchValuesExtra) ->
        SearchGenreViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: SearchValuesExtra) ->
        SearchSeasonViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: SearchValuesExtra) ->
        SearchYearViewModel(extra, get(), get(), get())
    }

    viewModel { (extra: PlayerExtra) ->
        PlayerViewModel(extra, get(), get(), get(), get(), get())
    }
    viewModel { (extra: PlayerExtra) ->
        EndEpisodeViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: PlayerExtra) ->
        EndSeasonViewModel(extra, get(), get(), get(), get())
    }
    viewModel { (extra: PlayerExtra) ->
        PlayerEpisodesViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: PlayerExtra) ->
        PlayerQualityViewModel(extra, get(), get(), get())
    }
}
