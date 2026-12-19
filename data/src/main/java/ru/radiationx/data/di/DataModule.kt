package ru.radiationx.data.di

import android.content.Context
import android.content.SharedPreferences
import android.preference.PreferenceManager
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.core.module.dsl.singleOf
import ru.radiationx.data.R
import ru.radiationx.data.datasource.holders.AuthHolder
import ru.radiationx.data.datasource.holders.CookieHolder
import ru.radiationx.data.datasource.holders.DonationHolder
import ru.radiationx.data.datasource.holders.DownloadsHolder
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.datasource.holders.GenresHolder
import ru.radiationx.data.datasource.holders.HistoryHolder
import ru.radiationx.data.datasource.holders.MenuHolder
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.holders.ReleaseUpdateHolder
import ru.radiationx.data.datasource.holders.SocialAuthHolder
import ru.radiationx.data.datasource.holders.TeamsHolder
import ru.radiationx.data.datasource.holders.UserHolder
import ru.radiationx.data.datasource.holders.YearsHolder
import ru.radiationx.data.datasource.remote.IApiUtils
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.address.ApiConfigChanger
import ru.radiationx.data.datasource.remote.api.AuthApi
import ru.radiationx.data.datasource.remote.api.CheckerApi
import ru.radiationx.data.datasource.remote.api.ConfigurationApi
import ru.radiationx.data.datasource.remote.api.DonationApi
import ru.radiationx.data.datasource.remote.api.FavoriteApi
import ru.radiationx.data.datasource.remote.api.FeedApi
import ru.radiationx.data.datasource.remote.api.MenuApi
import ru.radiationx.data.datasource.remote.api.PageApi
import ru.radiationx.data.datasource.remote.api.ReleaseApi
import ru.radiationx.data.datasource.remote.api.ScheduleApi
import ru.radiationx.data.datasource.remote.api.SearchApi
import ru.radiationx.data.datasource.remote.api.TeamsApi
import ru.radiationx.data.datasource.remote.api.YoutubeApi
import ru.radiationx.data.datasource.remote.interceptors.UnauthorizedInterceptor
import ru.radiationx.data.datasource.remote.parsers.AuthParser
import ru.radiationx.data.datasource.remote.parsers.PagesParser
import ru.radiationx.data.datasource.storage.ApiConfigStorage
import ru.radiationx.data.datasource.storage.AuthStorage
import ru.radiationx.data.datasource.storage.CookiesStorage
import ru.radiationx.data.datasource.storage.DonationStorage
import ru.radiationx.data.datasource.storage.DownloadsStorage
import ru.radiationx.data.datasource.storage.EpisodesCheckerStorage
import ru.radiationx.data.datasource.storage.GenresStorage
import ru.radiationx.data.datasource.storage.HistoryStorage
import ru.radiationx.data.datasource.storage.MenuStorage
import ru.radiationx.data.datasource.storage.PreferencesStorage
import ru.radiationx.data.datasource.storage.ReleaseUpdateStorage
import ru.radiationx.data.datasource.storage.SocialAuthStorage
import ru.radiationx.data.datasource.storage.TeamsStorage
import ru.radiationx.data.datasource.storage.UserStorage
import ru.radiationx.data.datasource.storage.YearsStorage
import ru.radiationx.data.di.providers.ApiClientWrapper
import ru.radiationx.data.di.providers.ApiNetworkClient
import ru.radiationx.data.di.providers.ApiOkHttpProvider
import ru.radiationx.data.di.providers.MainClientWrapper
import ru.radiationx.data.di.providers.MainNetworkClient
import ru.radiationx.data.di.providers.MainOkHttpProvider
import ru.radiationx.data.di.providers.PlayerOkHttpProvider
import ru.radiationx.data.di.providers.SimpleClientWrapper
import ru.radiationx.data.di.providers.SimpleNetworkClient
import ru.radiationx.data.di.providers.SimpleOkHttpProvider
import ru.radiationx.data.downloader.RemoteFileHolder
import ru.radiationx.data.downloader.RemoteFileRepository
import ru.radiationx.data.downloader.RemoteFileStorage
import ru.radiationx.data.interactors.ConfiguringInteractor
import ru.radiationx.data.interactors.HistoryRuntimeCache
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.interactors.ReleaseUpdateMiddleware
import ru.radiationx.data.historyfile.HistoryFileRepository
import ru.radiationx.data.migration.MigrationDataSource
import ru.radiationx.data.migration.MigrationDataSourceImpl
import ru.radiationx.data.notifications.NewEpisodesStorage
import ru.radiationx.data.player.PlayerCacheDataSourceProvider
import ru.radiationx.data.player.PlayerDataSourceProvider
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.CheckerRepository
import ru.radiationx.data.repository.ConfigurationRepository
import ru.radiationx.data.repository.DonationRepository
import ru.radiationx.data.repository.FavoriteRepository
import ru.radiationx.data.repository.FeedRepository
import ru.radiationx.data.repository.HistoryRepository
import ru.radiationx.data.repository.MenuRepository
import ru.radiationx.data.repository.PageRepository
import ru.radiationx.data.repository.ReleaseRepository
import ru.radiationx.data.repository.ScheduleRepository
import ru.radiationx.data.repository.SearchRepository
import ru.radiationx.data.repository.TeamsRepository
import ru.radiationx.data.repository.YoutubeRepository
import ru.radiationx.data.sslcompat.SslCompat
import ru.radiationx.data.system.ApiUtils
import ru.radiationx.data.system.AppCookieJar

@Suppress("DEPRECATION")
val dataModule: Module = module {

    single {
        SslCompat(
            context = get(),
            rawCertResources = listOf(
                R.raw.gsr4,
                R.raw.gtsr1,
                R.raw.gtsr2,
                R.raw.gtsr3,
                R.raw.gtsr4,
                R.raw.isrg_root_x1,
                R.raw.isrg_root_x2,
            ),
            connectionSpecs = listOf(
                ConnectionSpec.COMPATIBLE_TLS,
                ConnectionSpec.CLEARTEXT
            )
        )
    }

    single<Moshi> { Moshi.Builder().build() }

    single<SharedPreferences> { PreferencesProvider(get()).get() }
    single<SharedPreferences>(DataPreferencesQualifier) { DataPreferencesProvider(get()).get() }

    single<MigrationDataSource> { MigrationDataSourceImpl(get(), get(), get(), get()) }

    single { PreferencesStorage(get(), get()) } bind PreferencesHolder::class
    single { EpisodesCheckerStorage(get(qualifier = DataPreferencesQualifier), get()) } bind EpisodesCheckerHolder::class
    single { HistoryStorage(get(qualifier = DataPreferencesQualifier)) } bind HistoryHolder::class
    single { ReleaseUpdateStorage(get(qualifier = DataPreferencesQualifier), get()) } bind ReleaseUpdateHolder::class
    single { NewEpisodesStorage(get(qualifier = DataPreferencesQualifier), get()) }
    single { GenresStorage(get(qualifier = DataPreferencesQualifier)) } bind GenresHolder::class
    single { YearsStorage(get(qualifier = DataPreferencesQualifier)) } bind YearsHolder::class
    single { SocialAuthStorage(get(qualifier = DataPreferencesQualifier)) } bind SocialAuthHolder::class
    single { MenuStorage(get(qualifier = DataPreferencesQualifier)) } bind MenuHolder::class
    single { DownloadsStorage(get(qualifier = DataPreferencesQualifier)) } bind DownloadsHolder::class
    single {
        DonationStorage(
            moshi = get(),
            context = get(),
            sharedPreferences = get(qualifier = DataPreferencesQualifier)
        )
    } bind DonationHolder::class
    single { TeamsStorage(get(), get(qualifier = DataPreferencesQualifier)) } bind TeamsHolder::class
    single { RemoteFileStorage(get(qualifier = DataPreferencesQualifier), get()) } bind RemoteFileHolder::class

    single { CookiesStorage(get()) } bind CookieHolder::class
    single { UserStorage(get()) } bind UserHolder::class
    single { AuthStorage(get(qualifier = DataPreferencesQualifier)) } bind AuthHolder::class

    singleOf(::ApiConfigChanger)
    single { ApiConfigStorage(get(qualifier = DataPreferencesQualifier), get()) }
    singleOf(::ApiConfig)

    singleOf(::AppCookieJar)
    singleOf(::UnauthorizedInterceptor)

    singleOf(::PlayerOkHttpProvider)
    singleOf(::SimpleOkHttpProvider)
    singleOf(::MainOkHttpProvider)
    singleOf(::ApiOkHttpProvider)

    singleOf(::SimpleClientWrapper)
    singleOf(::MainClientWrapper)
    singleOf(::ApiClientWrapper)

    single<IClient>(SimpleClientQualifier) { SimpleNetworkClient(get(), get()) }
    single<IClient>(MainClientQualifier) { MainNetworkClient(get(), get()) }
    single<IClient>(ApiClientQualifier) { ApiNetworkClient(get(), get()) }

    singleOf(::ApiUtils) bind IApiUtils::class

    singleOf(::AuthParser)
    singleOf(::PagesParser)

    single { AuthApi(get(ApiClientQualifier), get(), get(), get()) }
    single { CheckerApi(get(MainClientQualifier), get(), get()) }
    single { ConfigurationApi(get(MainClientQualifier), get(), get()) }
    single { FavoriteApi(get(ApiClientQualifier), get(), get()) }
    single { ReleaseApi(get(ApiClientQualifier), get(), get()) }
    single { SearchApi(get(ApiClientQualifier), get(), get()) }
    single { PageApi(get(ApiClientQualifier), get(), get(), get()) }
    single { YoutubeApi(get(ApiClientQualifier), get(), get()) }
    single { ScheduleApi(get(ApiClientQualifier), get(), get()) }
    single { FeedApi(get(ApiClientQualifier), get(), get()) }
    single { MenuApi(get(ApiClientQualifier), get(), get()) }
    single { DonationApi(get(ApiClientQualifier), get(MainClientQualifier), get(), get()) }
    single { TeamsApi(get(ApiClientQualifier), get(), get()) }

    singleOf(::AuthRepository)
    singleOf(::ReleaseRepository)
    singleOf(::ConfigurationRepository)
    singleOf(::SearchRepository)
    single { PageRepository(get(MainClientQualifier), get()) }
    singleOf(::CheckerRepository)
    singleOf(::HistoryRepository)
    singleOf(::FavoriteRepository)
    singleOf(::YoutubeRepository)
    singleOf(::ScheduleRepository)
    singleOf(::FeedRepository)
    singleOf(::MenuRepository)
    singleOf(::DonationRepository)
    singleOf(::TeamsRepository)
    single {
        RemoteFileRepository(
            context = get(),
            client = get(SimpleClientQualifier),
            holder = get()
        )
    }

    singleOf(::ReleaseUpdateMiddleware)

    singleOf(::ReleaseInteractor)

    singleOf(::HistoryRuntimeCache)
    singleOf(::ConfiguringInteractor)
    singleOf(::HistoryFileRepository)

    /* Player */
    singleOf(::PlayerDataSourceProvider)
    singleOf(::PlayerCacheDataSourceProvider)
}

class PreferencesProvider(
    private val context: Context,
) {
    fun get(): SharedPreferences {
        // for strict-mode pass
        return runBlocking {
            withContext(Dispatchers.IO) {
                PreferenceManager.getDefaultSharedPreferences(context)
            }
        }
    }
}

class DataPreferencesProvider(
    private val context: Context,
) {
    fun get(): SharedPreferences {
        // for strict-mode pass
        return runBlocking {
            withContext(Dispatchers.IO) {
                context.getSharedPreferences(
                    "${context.packageName}_datastorage",
                    Context.MODE_PRIVATE
                )
            }
        }
    }
}
