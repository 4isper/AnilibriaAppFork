package ru.radiationx.anilibria.downloads

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.activities.main.MainActivity
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.buildDownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.formatEta
import ru.radiationx.anilibria.ui.fragments.downloads.formatSpeed
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.shared.ktx.android.immutableFlag

/**
 * Foreground-сервис активных офлайн-загрузок: держит процесс живым, пока качаются
 * серии, и показывает в статус-баре прогресс (процент, скорость, ETA).
 * Останавливается сам, когда активных загрузок не осталось (все готовы/на паузе).
 */
class OfflineDownloadService : Service() {

    companion object {
        private const val CHANNEL_ID = "offline_downloads"
        private const val CHANNEL_NAME = "Загрузки"
        private const val NOTIFICATION_ID = 2001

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
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val downloads = manager.downloads.value
        val metrics = manager.metrics.value
        val summary = buildDownloadsSummary(downloads, metrics)
        if (summary == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground(buildNotification(downloads, metrics, summary))
        scope.launch {
            combine(manager.downloads, manager.metrics) { currentDownloads, currentMetrics ->
                currentDownloads to currentMetrics
            }.collect { (currentDownloads, currentMetrics) ->
                val currentSummary = buildDownloadsSummary(currentDownloads, currentMetrics)
                if (currentSummary == null) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    updateNotification(
                        buildNotification(currentDownloads, currentMetrics, currentSummary)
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
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(
        downloads: List<OfflineDownload>,
        metrics: Map<EpisodeId, DownloadMetrics>,
        summary: DownloadsSummary,
    ): Notification {
        val active = downloads.filter { it.isActive }
        val title = if (summary.activeCount > 1) {
            "Загрузка серий (${summary.activeCount})"
        } else {
            "Загрузка серии"
        }
        val text = if (summary.activeCount == 1 && active.isNotEmpty()) {
            val item = active.first()
            buildString {
                append(item.episodeTitle.ifBlank { "Серия" })
                append(" • ${item.progress.coerceIn(0, 100)}%")
                metrics[item.episodeId]?.let { itemMetrics ->
                    if (itemMetrics.speedBytesPerSec > 0L) {
                        append(" • ${formatSpeed(itemMetrics.speedBytesPerSec)}")
                    }
                    itemMetrics.etaSeconds?.let { append(" • ~${formatEta(it)}") }
                }
            }
        } else {
            buildString {
                append("Скачивается ${summary.activeCount} • ${summary.percent}%")
                if (summary.speedBytesPerSec > 0L) {
                    append(" • ${formatSpeed(summary.speedBytesPerSec)}")
                }
                summary.etaSeconds?.let { append(" • ~${formatEta(it)}") }
            }
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.alib_notification)
            .setColor(ContextCompat.getColor(this, R.color.alib_red))
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(100, summary.percent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent())
            .build()
    }

    /**
     * Обновление прогресса в уведомлении. На Android 13+ без разрешения на
     * уведомления апдейты неприменимы (сам FGS-нотификейшн система всё равно
     * показывает в task manager) — поэтому молча пропускаем.
     */
    @SuppressLint("MissingPermission")
    private fun updateNotification(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        else if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            return
        }
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun contentIntent(): PendingIntent {
        val intent = MainActivity.newIntent(this)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag(),
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Прогресс скачивания серий"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }
}
