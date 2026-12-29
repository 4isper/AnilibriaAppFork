package ru.radiationx.anilibria.downloads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.koin.core.context.GlobalContext
import ru.radiationx.data.offline.OfflineDownloadManager

/** Обработчик действий из уведомлений офлайн-загрузок. */
class OfflineDownloadActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val manager = runCatching { GlobalContext.get().get<OfflineDownloadManager>() }.getOrNull() ?: return
        when (action) {
            OfflineDownloadNotifier.ACTION_PAUSE_ALL -> manager.pauseAllActive()
            OfflineDownloadNotifier.ACTION_CANCEL_ALL -> manager.cancelAllActive()
            OfflineDownloadNotifier.ACTION_RESUME_PAUSED -> manager.resumeAllPaused()
            OfflineDownloadNotifier.ACTION_CANCEL_PAUSED -> manager.cancelAllPaused()
        }
    }
}
