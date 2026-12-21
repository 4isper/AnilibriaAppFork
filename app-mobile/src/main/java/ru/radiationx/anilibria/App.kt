package ru.radiationx.anilibria

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import ru.mintrocket.lib.mintpermissions.ext.initMintPermissions
import ru.mintrocket.lib.mintpermissions.flows.ext.initMintPermissionsFlow
import ru.radiationx.anilibria.di.appModule
import ru.radiationx.anilibria.downloads.OfflineDownloadService
import ru.radiationx.anilibria.di.viewModelModule
import ru.radiationx.anilibria.notifications.NewEpisodesScheduler
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.di.dataModule
import ru.radiationx.data.migration.MigrationDataSource
import ru.radiationx.data.offline.OfflineDownloadManager
import timber.log.Timber

/*  Created by radiationx on 05.11.17. */
class App : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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

        initDownloadServiceObserver()

        NewEpisodesScheduler.sync(
            this,
            GlobalContext.get().get<PreferencesHolder>().notificationsAll.value
        )

        initMintPermissions()
        initMintPermissionsFlow()
    }

    /**
     * Пока есть активные офлайн-загрузки — держим foreground-сервис с уведомлением
     * о прогрессе; когда активных не осталось, сервис останавливается сам.
     */
    private fun initDownloadServiceObserver() {
        val downloadManager = GlobalContext.get().get<OfflineDownloadManager>()
        appScope.launch {
            var serviceStarted = false
            downloadManager.downloads.collect { downloads ->
                val hasActive = downloads.any { it.isActive }
                if (hasActive && !serviceStarted) {
                    serviceStarted = true
                    runCatching { OfflineDownloadService.start(this@App) }
                        .onFailure { serviceStarted = false }
                } else if (!hasActive) {
                    serviceStarted = false
                }
            }
        }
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
