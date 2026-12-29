package ru.radiationx.anilibria.downloads

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.activities.main.MainActivity
import ru.radiationx.anilibria.ui.fragments.downloads.DownloadsSummary
import ru.radiationx.anilibria.ui.fragments.downloads.formatEtaApprox
import ru.radiationx.anilibria.ui.fragments.downloads.formatSpeed
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.shared.ktx.android.immutableFlag

/**
 * Уведомления офлайн-загрузок: прогресс (foreground-сервис) с действиями
 * «Пауза»/«Отмена» и отдельное уведомление «Загрузки на паузе» с действиями
 * «Продолжить»/«Отменить», когда активных загрузок нет.
 */
object OfflineDownloadNotifier {

    const val CHANNEL_ID = "offline_downloads"
    private const val CHANNEL_NAME = "Загрузки"

    const val PROGRESS_NOTIFICATION_ID = 2001
    const val PAUSED_NOTIFICATION_ID = 2002

    const val ACTION_PAUSE_ALL = "ru.radiationx.anilibria.downloads.action.PAUSE_ALL"
    const val ACTION_CANCEL_ALL = "ru.radiationx.anilibria.downloads.action.CANCEL_ALL"
    const val ACTION_RESUME_PAUSED = "ru.radiationx.anilibria.downloads.action.RESUME_PAUSED"
    const val ACTION_CANCEL_PAUSED = "ru.radiationx.anilibria.downloads.action.CANCEL_PAUSED"

    private const val REQUEST_PAUSE_ALL = 21
    private const val REQUEST_CANCEL_ALL = 22
    private const val REQUEST_RESUME_PAUSED = 23
    private const val REQUEST_CANCEL_PAUSED = 24

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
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

    fun buildProgressNotification(
        context: Context,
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
                    itemMetrics.etaSeconds?.let { append(" • ${formatEtaApprox(it)}") }
                }
            }
        } else {
            buildString {
                append("Скачивается ${summary.activeCount} • ${summary.percent}%")
                if (summary.speedBytesPerSec > 0L) {
                    append(" • ${formatSpeed(summary.speedBytesPerSec)}")
                }
                summary.etaSeconds?.let { append(" • ${formatEtaApprox(it)}") }
            }
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.alib_notification)
            .setColor(ContextCompat.getColor(context, R.color.alib_red))
            .setContentTitle(title)
            .setContentText(text)
            .setProgress(100, summary.percent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent(context))
            .addAction(
                R.drawable.ic_pause_24,
                "Пауза",
                actionIntent(context, ACTION_PAUSE_ALL, REQUEST_PAUSE_ALL),
            )
            .addAction(
                R.drawable.ic_close_24,
                "Отмена",
                actionIntent(context, ACTION_CANCEL_ALL, REQUEST_CANCEL_ALL),
            )
            .build()
    }

    fun buildPausedNotification(context: Context, pausedCount: Int): Notification {
        val text = if (pausedCount == 1) {
            "Серия на паузе — продолжите, когда будет удобно"
        } else {
            "Серий на паузе: $pausedCount"
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.alib_notification)
            .setColor(ContextCompat.getColor(context, R.color.alib_red))
            .setContentTitle("Загрузки на паузе")
            .setContentText(text)
            .setOngoing(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentIntent(context))
            .addAction(
                R.drawable.ic_play_24,
                "Продолжить",
                actionIntent(context, ACTION_RESUME_PAUSED, REQUEST_RESUME_PAUSED),
            )
            .addAction(
                R.drawable.ic_close_24,
                "Отменить",
                actionIntent(context, ACTION_CANCEL_PAUSED, REQUEST_CANCEL_PAUSED),
            )
            .build()
    }

    @SuppressLint("MissingPermission")
    fun notifyProgress(context: Context, notification: Notification) {
        if (!canPostNotifications(context)) return
        try {
            NotificationManagerCompat.from(context).notify(PROGRESS_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }

    /** Показывает/скрывает уведомление «Загрузки на паузе» по текущему списку загрузок. */
    fun updatePausedNotification(context: Context, downloads: List<OfflineDownload>) {
        val hasActive = downloads.any { it.isActive }
        val pausedCount = downloads.count { it.status == OfflineDownloadStatus.PAUSED }
        val manager = NotificationManagerCompat.from(context)
        if (!hasActive && pausedCount > 0) {
            if (canPostNotifications(context)) {
                try {
                    manager.notify(PAUSED_NOTIFICATION_ID, buildPausedNotification(context, pausedCount))
                } catch (_: Exception) {
                }
            }
        } else {
            try {
                manager.cancel(PAUSED_NOTIFICATION_ID)
            } catch (_: Exception) {
            }
        }
    }

    fun cancelPausedNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(PAUSED_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = MainActivity.newIntent(context)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag(),
        )
    }

    private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, OfflineDownloadActionReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag(),
        )
    }
}
