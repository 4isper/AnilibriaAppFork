package ru.radiationx.anilibria.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.activities.main.MainActivity
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.shared.ktx.android.immutableFlag

object NewEpisodesNotifier {

    private const val CHANNEL_ID = "new_episodes"
    private const val CHANNEL_NAME = "Новые серии"
    private const val NOTIFICATION_ID = 1001
    private const val MAX_LINES = 5

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun show(context: Context, releases: List<Release>) {
        val titles = releases.mapNotNull { it.title }.ifEmpty { listOf("Избранное") }
        post(
            context = context,
            title = "Новые серии в избранном",
            text = titles.first(),
            lines = titles
        )
    }

    fun showTest(context: Context) {
        post(
            context = context,
            title = "Уведомления работают",
            text = "Так будут выглядеть сообщения о новых сериях",
            lines = listOf("Новая серия — пример уведомления")
        )
    }

    @SuppressLint("MissingPermission") // перед показом вызывающий проверяет canNotify()
    private fun post(context: Context, title: String, text: String, lines: List<String>) {
        createChannel(context)

        val visibleLines = lines.take(MAX_LINES)
        val hiddenCount = lines.size - visibleLines.size

        val style = NotificationCompat.InboxStyle()
        visibleLines.forEach { style.addLine(it) }
        if (hiddenCount > 0) {
            style.addLine("и ещё $hiddenCount")
        }

        val notification = NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.alib_notification)
            .setColor(ContextCompat.getColor(context, R.color.alib_red))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setContentIntent(contentIntent(context))
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = MainActivity.newIntent(context)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag()
        )
    }
}
