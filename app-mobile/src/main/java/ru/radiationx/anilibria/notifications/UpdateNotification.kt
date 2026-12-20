package ru.radiationx.anilibria.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.activities.main.MainActivity
import ru.radiationx.anilibria.ui.activities.updatechecker.UpdateDataState
import ru.radiationx.shared.ktx.android.getCompatColor
import ru.radiationx.shared.ktx.android.immutableFlag

fun showUpdateAvailableNotification(context: Context, update: UpdateDataState) {
    if (!update.hasUpdate) return
    val channelId = "anilibria_channel_updates"
    val channelName = "Обновления"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            channelName,
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    val builder = NotificationCompat.Builder(context, channelId)
    val notificationManager = NotificationManagerCompat.from(context)

    builder.setSmallIcon(R.drawable.alib_notification)
    builder.color = context.getCompatColor(R.color.alib_red)
    builder.setContentTitle("Обновление ${context.getString(R.string.app_name)}")
    builder.setContentText("Новая версия: ${update.name}")
    builder.setChannelId(channelId)

    val notifyIntent = MainActivity.updateIntent(context)
    val notifyPendingIntent = PendingIntent.getActivity(
        context,
        0,
        notifyIntent,
        immutableFlag()
    )
    builder.setContentIntent(notifyPendingIntent)
    builder.setAutoCancel(true)
    builder.priority = NotificationCompat.PRIORITY_DEFAULT
    builder.setCategory(NotificationCompat.CATEGORY_EVENT)
    builder.setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)

    val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    if (canNotify) {
        notificationManager.notify(update.code, builder.build())
    }
}
