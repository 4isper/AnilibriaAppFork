package ru.radiationx.anilibria.downloads

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.ui.fragments.downloads.buildDownloadsSummary
import ru.radiationx.data.offline.OfflineDownloadManager

/**
 * Foreground-сервис активных офлайн-загрузок: держит процесс живым, пока качаются
 * серии, и показывает в статус-баре прогресс (процент, скорость, ETA) с действиями
 * «Пауза» и «Отмена». Останавливается сам, когда активных загрузок не осталось.
 */
class OfflineDownloadService : Service() {

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, OfflineDownloadService::class.java),
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var manager: OfflineDownloadManager

    override fun onCreate() {
        super.onCreate()
        manager = GlobalContext.get().get()
        OfflineDownloadNotifier.createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val downloads = manager.downloads.value
        val metrics = manager.metrics.value
        val summary = buildDownloadsSummary(downloads, metrics)
        if (summary == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground(
            OfflineDownloadNotifier.buildProgressNotification(this, downloads, metrics, summary)
        )
        scope.launch {
            combine(manager.downloads, manager.metrics) { currentDownloads, currentMetrics ->
                currentDownloads to currentMetrics
            }.collect { (currentDownloads, currentMetrics) ->
                val currentSummary = buildDownloadsSummary(currentDownloads, currentMetrics)
                if (currentSummary == null) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    OfflineDownloadNotifier.notifyProgress(
                        this@OfflineDownloadService,
                        OfflineDownloadNotifier.buildProgressNotification(
                            this@OfflineDownloadService,
                            currentDownloads,
                            currentMetrics,
                            currentSummary,
                        ),
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                OfflineDownloadNotifier.PROGRESS_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(OfflineDownloadNotifier.PROGRESS_NOTIFICATION_ID, notification)
        }
    }
}
