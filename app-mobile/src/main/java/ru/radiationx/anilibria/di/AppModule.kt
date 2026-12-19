package ru.radiationx.anilibria.di

import android.app.Application
import android.content.Context
import com.github.terrakok.cicerone.NavigatorHolder
import com.github.terrakok.cicerone.Router
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import ru.mintrocket.lib.mintpermissions.MintPermissions
import ru.mintrocket.lib.mintpermissions.MintPermissionsController
import ru.mintrocket.lib.mintpermissions.flows.MintPermissionsDialogFlow
import ru.mintrocket.lib.mintpermissions.flows.MintPermissionsFlow
import ru.radiationx.anilibria.AppBuildConfig
import ru.radiationx.anilibria.AppMigrationExecutor
import ru.radiationx.anilibria.MobileCheckerSources
import ru.radiationx.anilibria.apptheme.AppThemeController
import ru.radiationx.anilibria.apptheme.AppThemeControllerImpl
import ru.radiationx.anilibria.navigation.CiceroneHolder
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.presentation.common.ILinkHandler
import ru.radiationx.anilibria.ui.activities.player.PlayerHolder
import ru.radiationx.anilibria.ui.activities.player.di.SharedPlayerData
import ru.radiationx.anilibria.ui.common.ErrorHandler
import ru.radiationx.anilibria.ui.common.LinkRouter
import ru.radiationx.anilibria.ui.common.ScreenMessagesObserver
import ru.radiationx.anilibria.ui.common.Templates
import ru.radiationx.anilibria.ui.fragments.comments.VkCommentsCss
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseCommentsNotifier
import ru.radiationx.anilibria.utils.ShortcutHelper
import ru.radiationx.anilibria.utils.dimensions.DimensionsProvider
import ru.radiationx.anilibria.utils.messages.SystemMessenger
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.datasource.remote.common.CheckerReserveSources
import ru.radiationx.data.migration.MigrationExecutor
import ru.radiationx.shared_app.common.SystemUtils
import ru.radiationx.shared_app.imageloader.LibriaImageLoader
import ru.radiationx.shared_app.imageloader.impls.CoilLibriaImageLoaderImpl

val appModule: Module = module {

    single<Context> { get<Application>() }

    single<SharedBuildConfig> { AppBuildConfig(get()) }
    single<CheckerReserveSources> { MobileCheckerSources() }
    single<MigrationExecutor> { AppMigrationExecutor(get(), get()) }

    single { SystemMessenger() }
    single { ShortcutHelper(get()) }

    single<MintPermissionsController> { MintPermissions.controller }
    single<MintPermissionsDialogFlow> { MintPermissionsFlow.dialogFlow }

    single { Templates(get()) }
    single { VkCommentsCss(get()) }
    single<AppThemeController> { AppThemeControllerImpl(get(), get()) }

    single { CiceroneHolder() }
    single<Router> { get<CiceroneHolder>().getCicerone("root").router }
    single<NavigatorHolder> { get<CiceroneHolder>().getCicerone("root").getNavigatorHolder() }

    single<ILinkHandler> { LinkRouter() }
    single { ErrorHandler(get()) } bind IErrorHandler::class
    single<LibriaImageLoader> { CoilLibriaImageLoaderImpl(get(), get()) }

    single { DimensionsProvider() }
    single { ReleaseCommentsNotifier() }
    single { SharedPlayerData() }

    factory { ScreenMessagesObserver(get(), get()) }
    single { SystemUtils(get()) }
    factory { PlayerHolder(get(), get()) }
}
