package ru.radiationx.anilibria.di

import android.app.Application
import android.content.Context
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.definition
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.verify
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.ui.activities.main.MainViewModel
import ru.radiationx.anilibria.ui.activities.updatechecker.CheckerExtra
import ru.radiationx.anilibria.ui.activities.updatechecker.CheckerViewModel
import ru.radiationx.anilibria.ui.fragments.auth.main.Auth2FaCodeExtra
import ru.radiationx.anilibria.ui.fragments.auth.main.AuthViewModel
import ru.radiationx.anilibria.ui.fragments.auth.main.Auth2FaCodeViewModel
import ru.radiationx.anilibria.ui.fragments.auth.social.AuthSocialExtra
import ru.radiationx.anilibria.ui.fragments.auth.social.AuthSocialViewModel
import ru.radiationx.anilibria.ui.fragments.auth.vk.AuthVkExtra
import ru.radiationx.anilibria.ui.fragments.auth.vk.AuthVkViewModel
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsViewModel
import ru.radiationx.anilibria.ui.fragments.donation.detail.DonationDetailViewModel
import ru.radiationx.anilibria.ui.fragments.feed.FeedViewModel
import ru.radiationx.anilibria.ui.fragments.favorites.FavoritesViewModel
import ru.radiationx.anilibria.ui.fragments.history.HistoryViewModel
import ru.radiationx.anilibria.ui.fragments.kodik.KodikDetailViewModel
import ru.radiationx.anilibria.ui.fragments.kodik.KodikViewModel
import ru.radiationx.anilibria.ui.fragments.other.OtherViewModel
import ru.radiationx.anilibria.ui.fragments.page.PageExtra
import ru.radiationx.anilibria.ui.fragments.page.PageViewModel
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseExtra
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseInfoViewModel
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseViewModel
import ru.radiationx.anilibria.ui.fragments.schedule.ScheduleExtra
import ru.radiationx.anilibria.ui.fragments.schedule.ScheduleViewModel
import ru.radiationx.anilibria.ui.fragments.search.CatalogExtra
import ru.radiationx.anilibria.ui.fragments.search.CatalogViewModel
import ru.radiationx.anilibria.ui.fragments.search.FastSearchViewModel
import ru.radiationx.anilibria.ui.fragments.teams.TeamsViewModel
import ru.radiationx.data.di.dataModule

@OptIn(KoinExperimentalAPI::class)
class DiGraphTest {

    @Test
    fun `mobile Koin graph is resolvable`() {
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
                definition<CheckerViewModel>(CheckerExtra::class),
                definition<MainViewModel>(AppNavigator::class),
                definition<AuthViewModel>(AppNavigator::class),
                definition<Auth2FaCodeViewModel>(Auth2FaCodeExtra::class, AppNavigator::class),
                definition<AuthSocialViewModel>(AuthSocialExtra::class, AppNavigator::class),
                definition<AuthVkViewModel>(AuthVkExtra::class, AppNavigator::class),
                definition<FeedViewModel>(AppNavigator::class),
                definition<FastSearchViewModel>(AppNavigator::class),
                definition<CatalogViewModel>(CatalogExtra::class, AppNavigator::class),
                definition<FavoritesViewModel>(AppNavigator::class),
                definition<KodikViewModel>(AppNavigator::class),
                definition<KodikDetailViewModel>(KodikTitleRoute::class),
                definition<OtherViewModel>(AppNavigator::class),
                definition<HistoryViewModel>(AppNavigator::class),
                definition<DonationDetailViewModel>(AppNavigator::class),
                definition<TeamsViewModel>(AppNavigator::class),
                definition<PageViewModel>(PageExtra::class, AppNavigator::class),
                definition<ScheduleViewModel>(ScheduleExtra::class, AppNavigator::class),
                definition<ReleaseViewModel>(ReleaseExtra::class, AppNavigator::class),
                definition<ReleaseInfoViewModel>(ReleaseExtra::class, AppNavigator::class),
                definition<VkCommentsViewModel>(ReleaseExtra::class, AppNavigator::class),
            ),
        )
    }
}
