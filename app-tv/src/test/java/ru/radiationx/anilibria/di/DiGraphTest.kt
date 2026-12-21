package ru.radiationx.anilibria.di

import android.app.Application
import android.content.Context
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.definition
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.verify
import ru.radiationx.anilibria.screen.details.DetailExtra
import ru.radiationx.anilibria.screen.details.DetailHeaderViewModel
import ru.radiationx.anilibria.screen.details.DetailRecommendsViewModel
import ru.radiationx.anilibria.screen.details.DetailRelatedViewModel
import ru.radiationx.anilibria.screen.details.DetailsViewModel
import ru.radiationx.anilibria.screen.details.other.DetailOtherViewModel
import ru.radiationx.anilibria.screen.player.PlayerExtra
import ru.radiationx.anilibria.screen.player.PlayerViewModel
import ru.radiationx.anilibria.screen.player.end_episode.EndEpisodeViewModel
import ru.radiationx.anilibria.screen.player.end_season.EndSeasonViewModel
import ru.radiationx.anilibria.screen.player.episodes.PlayerEpisodesViewModel
import ru.radiationx.anilibria.screen.player.quality.PlayerQualityViewModel
import ru.radiationx.anilibria.screen.search.SearchValuesExtra
import ru.radiationx.anilibria.screen.search.completed.SearchCompletedExtra
import ru.radiationx.anilibria.screen.search.completed.SearchCompletedViewModel
import ru.radiationx.anilibria.screen.search.genre.SearchGenreViewModel
import ru.radiationx.anilibria.screen.search.season.SearchSeasonViewModel
import ru.radiationx.anilibria.screen.search.sort.SearchSortExtra
import ru.radiationx.anilibria.screen.search.sort.SearchSortViewModel
import ru.radiationx.anilibria.screen.search.year.SearchYearViewModel
import ru.radiationx.data.di.dataModule

@OptIn(KoinExperimentalAPI::class)
class DiGraphTest {

    @Test
    fun `tv Koin graph is resolvable`() {
        val graph = module {
            includes(dataModule, appModule, viewModelModule)
        }
        graph.verify(
            extraTypes = listOf(
                Context::class,
                Application::class,
                List::class,
                okhttp3.ConnectionSpec::class,
                okhttp3.OkHttpClient::class,
            ),
            injections = injectedParameters(
                definition<DetailHeaderViewModel>(DetailExtra::class),
                definition<DetailRecommendsViewModel>(DetailExtra::class),
                definition<DetailRelatedViewModel>(DetailExtra::class),
                definition<DetailsViewModel>(DetailExtra::class),
                definition<DetailOtherViewModel>(DetailExtra::class),
                definition<SearchCompletedViewModel>(SearchCompletedExtra::class),
                definition<SearchSortViewModel>(SearchSortExtra::class),
                definition<SearchGenreViewModel>(SearchValuesExtra::class),
                definition<SearchSeasonViewModel>(SearchValuesExtra::class),
                definition<SearchYearViewModel>(SearchValuesExtra::class),
                definition<PlayerViewModel>(PlayerExtra::class),
                definition<EndEpisodeViewModel>(PlayerExtra::class),
                definition<EndSeasonViewModel>(PlayerExtra::class),
                definition<PlayerEpisodesViewModel>(PlayerExtra::class),
                definition<PlayerQualityViewModel>(PlayerExtra::class),
            ),
        )
    }
}
