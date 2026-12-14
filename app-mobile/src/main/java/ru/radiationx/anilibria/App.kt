package ru.radiationx.anilibria

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import ru.mintrocket.lib.mintpermissions.ext.initMintPermissions
import ru.mintrocket.lib.mintpermissions.flows.ext.initMintPermissionsFlow
import ru.radiationx.anilibria.di.AppModule
import ru.radiationx.anilibria.notifications.NewEpisodesScheduler
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.di.DataModule
import ru.radiationx.data.migration.MigrationDataSource
import ru.radiationx.quill.Quill
import ru.radiationx.quill.get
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

        initDependencies()

        appVersionCheck()

        NewEpisodesScheduler.sync(this, get<PreferencesHolder>().notificationsAll.value)

        initMintPermissions()
        initMintPermissionsFlow()
    }

    private fun initDependencies() {
        Quill.getRootScope().installModules(AppModule(this), DataModule(this))
    }

    private fun appVersionCheck() {
        val migrationDataSource = get<MigrationDataSource>()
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
