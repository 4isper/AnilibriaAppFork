package ru.radiationx.anilibria

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import ru.mintrocket.lib.mintpermissions.ext.initMintPermissions
import ru.mintrocket.lib.mintpermissions.flows.ext.initMintPermissionsFlow
import ru.radiationx.anilibria.di.appModule
import ru.radiationx.anilibria.di.viewModelModule
import ru.radiationx.anilibria.notifications.NewEpisodesScheduler
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.di.dataModule
import ru.radiationx.data.migration.MigrationDataSource
import timber.log.Timber

/*  Created by radiationx on 05.11.17. */
class App : Application() {

    override fun onCreate() {
        super.onCreate()

        if (isMainProcess()) {
            initInMainProcess()
        }
    }


    private fun initInMainProcess() {
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        startKoin {
            androidContext(this@App)
            modules(dataModule, appModule, viewModelModule)
        }

        appVersionCheck()

        NewEpisodesScheduler.sync(
            this,
            GlobalContext.get().get<PreferencesHolder>().notificationsAll.value
        )

        initMintPermissions()
        initMintPermissionsFlow()
    }

    private fun appVersionCheck() {
        val migrationDataSource = GlobalContext.get().get<MigrationDataSource>()
        migrationDataSource.update()
    }

    private fun isMainProcess() = packageName == getCurrentProcessName()

    private fun getCurrentProcessName(): String? {
        val mypid = android.os.Process.myPid()
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val processes = manager.runningAppProcesses
        return processes?.firstOrNull { it.pid == mypid }?.processName
    }

}
