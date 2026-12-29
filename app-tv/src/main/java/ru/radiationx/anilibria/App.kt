package ru.radiationx.anilibria

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import ru.mintrocket.lib.mintpermissions.ext.initMintPermissions
import ru.mintrocket.lib.mintpermissions.flows.ext.initMintPermissionsFlow
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import ru.radiationx.anilibria.di.appModule
import ru.radiationx.anilibria.di.viewModelModule
import ru.radiationx.data.di.dataModule
import timber.log.Timber

class App : Application() {

    companion object {

        /*
        * Это нужно, т.к. contentprovider создается до того, как отработает onCreate и будут доступны все зависимости.
        * Такое происходит, когда приложение не запущено, но система уже стучится за данными в contentprovider.
        * Логика такая - подписываемя с блокировкой на эту релейку в методах, которые выполняют запросы (query, insert, etc.)
        * Главное чтобы логика выполнилась после инициализации приложения
        * */
        val appCreateAction = MutableStateFlow(false)
    }

    override fun onCreate() {
        super.onCreate()



        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        if (isMainProcess()) {
            initInMainProcess()
        }
        appCreateAction.value = true
    }


    private fun initInMainProcess() {
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        initDependencies()
        initMintPermissions()
        initMintPermissionsFlow()

        /* StrictMode.setThreadPolicy(
             StrictMode.ThreadPolicy.Builder()
                 .detectNetwork()
                 .detectDiskReads()
                 .detectDiskWrites()
                 .penaltyLog()
                 .penaltyDeath()
                 .build()
         )*/
        /*StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .penaltyLog()
                .penaltyDeath()
                .build()
        )*/
    }

    private fun initDependencies() {
        startKoin {
            androidContext(this@App)
            modules(dataModule, appModule, viewModelModule)
        }
    }


    private fun isMainProcess() = packageName == getCurrentProcessName()

    private fun getCurrentProcessName(): String? {
        val mypid = android.os.Process.myPid()
        val manager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val processes = manager.runningAppProcesses
        return processes?.firstOrNull { it.pid == mypid }?.processName
    }

}
