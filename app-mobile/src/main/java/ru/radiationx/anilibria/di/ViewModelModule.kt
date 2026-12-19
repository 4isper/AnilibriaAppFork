package ru.radiationx.anilibria.di

import com.github.terrakok.cicerone.Router
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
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
import ru.radiationx.anilibria.ui.fragments.donation.jointeam.DonationDialogExtra
import ru.radiationx.anilibria.ui.fragments.donation.jointeam.DonationDialogViewModel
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

    viewModelOf(::MainViewModel)
    viewModelOf(::PlayerViewModel)
    viewModelOf(::PlayerSettingViewModel)
    viewModelOf(::OtpAcceptViewModel)
    viewModelOf(::AuthViewModel)
    viewModelOf(::ConfiguringViewModel)
    viewModelOf(::DonationYooMoneyViewModel)
    viewModelOf(::HistoryFileViewModel)
    viewModelOf(::YoutubeViewModel)

    viewModel { (extra: CheckerExtra) ->
        CheckerViewModel(extra, get(), get(), get(), get())
    }
    viewModel { (extra: Auth2FaCodeExtra) ->
        Auth2FaCodeViewModel(extra, get(), get(), get(), get())
    }
    viewModel { (extra: AuthSocialExtra) ->
        AuthSocialViewModel(extra, get(), get(), get())
    }
    viewModel { (extra: AuthVkExtra) ->
        AuthVkViewModel(extra, get(), get())
    }
    viewModel { (extra: DonationDialogExtra) ->
        DonationDialogViewModel(extra, get(), get())
    }

    viewModel { (router: Router) ->
        FeedViewModel(
            get(), get(), get(), get(), get(), get(), get(),
            router,
            get(), get(), get()
        )
    }
    viewModel { (router: Router) ->
        FastSearchViewModel(get(), router, get())
    }
    viewModel { (extra: CatalogExtra, router: Router) ->
        CatalogViewModel(
            extra,
            get(), router, get(), get(), get(), get(), get()
        )
    }
    viewModel { (router: Router) ->
        FavoritesViewModel(get(), router, get(), get(), get(), get())
    }
    viewModel { (router: Router) ->
        OtherViewModel(router, get(), get(), get(), get(), get())
    }
    viewModel { (router: Router) ->
        HistoryViewModel(router, get(), get(), get())
    }
    viewModel { (router: Router) ->
        DonationDetailViewModel(router, get(), get())
    }
    viewModel { (router: Router) ->
        TeamsViewModel(router, get(), get())
    }
    viewModel { (extra: PageExtra, router: Router) ->
        PageViewModel(extra, get(), router, get())
    }
    viewModel { (extra: ScheduleExtra, router: Router) ->
        ScheduleViewModel(extra, get(), router, get(), get(), get())
    }
    viewModel { (extra: ReleaseExtra, router: Router) ->
        ReleaseViewModel(
            extra,
            get(), get(), get(), router, get(), get()
        )
    }
    viewModel { (extra: ReleaseExtra, router: Router) ->
        ReleaseInfoViewModel(
            extra,
            get(), get(), get(), get(), router, get(), get(), get(), get(), get(), get()
        )
    }
    viewModel { (extra: ReleaseExtra, router: Router) ->
        VkCommentsViewModel(
            extra,
            get(), get(), get(), get(), router, get()
        )
    }
}
