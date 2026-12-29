package ru.radiationx.anilibria.di

import ru.radiationx.anilibria.navigation.AppNavigator
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.ui.activities.main.MainViewModel
import ru.radiationx.anilibria.ui.activities.player.PlayerSettingViewModel
import ru.radiationx.anilibria.ui.activities.player.PlayerViewModel
import ru.radiationx.anilibria.ui.activities.updatechecker.CheckerExtra
import ru.radiationx.anilibria.ui.activities.updatechecker.CheckerViewModel
import ru.radiationx.anilibria.ui.fragments.auth.main.Auth2FaCodeExtra
import ru.radiationx.anilibria.ui.fragments.auth.main.Auth2FaCodeViewModel
import ru.radiationx.anilibria.ui.fragments.auth.main.AuthViewModel
import ru.radiationx.anilibria.ui.fragments.auth.otp.OtpAcceptViewModel
import ru.radiationx.anilibria.ui.fragments.auth.social.AuthSocialExtra
import ru.radiationx.anilibria.ui.fragments.auth.social.AuthSocialViewModel
import ru.radiationx.anilibria.ui.fragments.auth.vk.AuthVkExtra
import ru.radiationx.anilibria.ui.fragments.auth.vk.AuthVkViewModel
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsViewModel
import ru.radiationx.anilibria.ui.fragments.configuring.ConfiguringViewModel
import ru.radiationx.anilibria.ui.fragments.donation.detail.DonationDetailViewModel
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsViewModel
import ru.radiationx.anilibria.ui.fragments.kodik.KodikDetailViewModel
import ru.radiationx.anilibria.ui.fragments.kodik.KodikViewModel
import ru.radiationx.anilibria.ui.fragments.donation.yoomoney.DonationYooMoneyViewModel
import ru.radiationx.anilibria.ui.fragments.favorites.FavoritesViewModel
import ru.radiationx.anilibria.ui.fragments.feed.FeedViewModel
import ru.radiationx.anilibria.ui.fragments.history.HistoryFileViewModel
import ru.radiationx.anilibria.ui.fragments.history.HistoryViewModel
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
import ru.radiationx.anilibria.ui.fragments.youtube.YoutubeViewModel

val viewModelModule: Module = module {

    viewModelOf(::PlayerViewModel)
    viewModelOf(::PlayerSettingViewModel)
    viewModelOf(::OtpAcceptViewModel)
    viewModelOf(::ConfiguringViewModel)
    viewModelOf(::DonationYooMoneyViewModel)
    viewModelOf(::HistoryFileViewModel)
    viewModelOf(::YoutubeViewModel)
    viewModelOf(::DownloadsViewModel)

    viewModel { (route: KodikTitleRoute) ->
        KodikDetailViewModel(route, get(), get(), get(), get())
    }

    viewModel { (extra: CheckerExtra) ->
        CheckerViewModel(extra, get(), get(), get(), get())
    }
    viewModel { (navigator: AppNavigator) ->
        MainViewModel(navigator, get(), get(), get(), get(), get())
    }
    viewModel { (navigator: AppNavigator) ->
        AuthViewModel(navigator, get(), get(), get(), get(), get())
    }
    viewModel { (extra: Auth2FaCodeExtra, navigator: AppNavigator) ->
        Auth2FaCodeViewModel(extra, navigator, get(), get(), get())
    }
    viewModel { (extra: AuthSocialExtra, navigator: AppNavigator) ->
        AuthSocialViewModel(extra, get(), navigator, get())
    }
    viewModel { (extra: AuthVkExtra, navigator: AppNavigator) ->
        AuthVkViewModel(extra, get(), navigator)
    }

    viewModel { (navigator: AppNavigator) ->
        FeedViewModel(
            get(), get(), get(), get(), get(), get(), get(),
            navigator,
            get(), get(), get()
        )
    }
    viewModel { (navigator: AppNavigator) ->
        FastSearchViewModel(get(), navigator, get())
    }
    viewModel { (extra: CatalogExtra, navigator: AppNavigator) ->
        CatalogViewModel(
            extra,
            get(), navigator, get(), get(), get(), get(), get()
        )
    }
    viewModel { (navigator: AppNavigator) ->
        FavoritesViewModel(get(), navigator, get(), get(), get(), get())
    }
    viewModel { (navigator: AppNavigator) ->
        KodikViewModel(navigator, get())
    }
    viewModel { (navigator: AppNavigator) ->
        OtherViewModel(navigator, get(), get(), get(), get(), get())
    }
    viewModel { (navigator: AppNavigator) ->
        HistoryViewModel(navigator, get(), get(), get())
    }
    viewModel { (navigator: AppNavigator) ->
        DonationDetailViewModel(navigator, get(), get())
    }
    viewModel { (navigator: AppNavigator) ->
        TeamsViewModel(navigator, get(), get())
    }
    viewModel { (extra: PageExtra, navigator: AppNavigator) ->
        PageViewModel(extra, get(), navigator, get())
    }
    viewModel { (extra: ScheduleExtra, navigator: AppNavigator) ->
        ScheduleViewModel(extra, get(), navigator, get(), get(), get())
    }
    viewModel { (extra: ReleaseExtra, navigator: AppNavigator) ->
        ReleaseViewModel(
            extra,
            get(), get(), get(), navigator, get(), get()
        )
    }
    viewModel { (extra: ReleaseExtra, navigator: AppNavigator) ->
        ReleaseInfoViewModel(
            extra,
            get(), get(), get(), get(), navigator, get(), get(), get(), get(), get(), get(), get(), get(), get()
        )
    }
    viewModel { (extra: ReleaseExtra, navigator: AppNavigator) ->
        VkCommentsViewModel(
            extra,
            get(), get(), get(), get(), navigator, get()
        )
    }
}
