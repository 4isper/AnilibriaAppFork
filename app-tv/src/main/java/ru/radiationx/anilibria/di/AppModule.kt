package ru.radiationx.anilibria.di

import android.content.Context
import com.github.terrakok.cicerone.Cicerone
import com.github.terrakok.cicerone.NavigatorHolder
import com.github.terrakok.cicerone.Router
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module
import ru.mintrocket.lib.mintpermissions.MintPermissions
import ru.mintrocket.lib.mintpermissions.MintPermissionsController
import ru.mintrocket.lib.mintpermissions.flows.MintPermissionsDialogFlow
import ru.mintrocket.lib.mintpermissions.flows.MintPermissionsFlow
import ru.radiationx.anilibria.AppBuildConfig
import ru.radiationx.anilibria.AppMigrationExecutor
import ru.radiationx.anilibria.TvCheckerSources
import ru.radiationx.anilibria.common.CardsDataConverter
import ru.radiationx.anilibria.common.DetailDataConverter
import ru.radiationx.anilibria.common.LibriaCardRouter
import ru.radiationx.anilibria.common.fragment.GuidedRouter
import ru.radiationx.anilibria.screen.player.PlayerController
import ru.radiationx.anilibria.screen.search.SearchController
import ru.radiationx.anilibria.screen.suggestions.SuggestionsController
import ru.radiationx.anilibria.screen.update.UpdateController
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.datasource.remote.common.CheckerReserveSources
import ru.radiationx.data.migration.MigrationExecutor
import ru.radiationx.shared_app.common.SystemUtils
import ru.radiationx.shared_app.imageloader.LibriaImageLoader
import ru.radiationx.shared_app.imageloader.impls.CoilLibriaImageLoaderImpl

val appModule: Module = module {


    single<SharedBuildConfig> { AppBuildConfig(get()) }
    single<CheckerReserveSources> { TvCheckerSources() }
    single<MigrationExecutor> { AppMigrationExecutor() }

    single<LibriaImageLoader> { CoilLibriaImageLoaderImpl(get(), get()) }

    single<MintPermissionsController> { MintPermissions.controller }
    single<MintPermissionsDialogFlow> { MintPermissionsFlow.dialogFlow }

    single { SystemUtils(get()) }
    single { CardsDataConverter(get()) }
    single { DetailDataConverter() }

    single { GuidedRouter() } bind Router::class
    single<NavigatorHolder> {
        Cicerone.create(get<GuidedRouter>()).getNavigatorHolder()
    }
    singleOf(::LibriaCardRouter)

    single { SearchController() }
    single { UpdateController() }
    single { PlayerController() }
    single { SuggestionsController() }
}
