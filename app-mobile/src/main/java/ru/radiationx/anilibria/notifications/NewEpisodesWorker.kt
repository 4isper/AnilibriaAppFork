package ru.radiationx.anilibria.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.notifications.NewEpisodesStorage
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.FavoriteRepository
import org.koin.core.context.GlobalContext
import timber.log.Timber

/**
 * Раз в несколько часов смотрит избранное и показывает локальное уведомление,
 * если у релиза появилась новая серия (изменился torrentUpdate).
 */
class NewEpisodesWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            checkNewEpisodes()
            Result.success()
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Throwable) {
            Timber.e(ex, "New episodes check failed")
            Result.retry()
        }
    }

    private suspend fun checkNewEpisodes() {
        if (!GlobalContext.get().get<PreferencesHolder>().notificationsAll.value) return
        if (!NewEpisodesNotifier.canNotify(applicationContext)) return
        if (GlobalContext.get().get<AuthRepository>().getAuthState() != AuthState.AUTH) return

        val storage = GlobalContext.get().get<NewEpisodesStorage>()
        val favorites = loadFavorites()
        if (favorites.isEmpty()) {
            storage.saveLastSeen(emptyMap())
            return
        }

        val current = favorites.associate { it.id.id.toString() to it.torrentUpdate }
        val updatedIds = findUpdatedReleaseIds(storage.getLastSeen(), current)
        val fresh = favorites.filter { it.id.id.toString() in updatedIds }

        if (fresh.isNotEmpty()) {
            NewEpisodesNotifier.show(applicationContext, fresh)
        }

        storage.saveLastSeen(current)
    }

    private suspend fun loadFavorites(): List<Release> {
        val repository = GlobalContext.get().get<FavoriteRepository>()
        val result = mutableListOf<Release>()
        var page = 1
        do {
            val paginated = repository.getFavorites(page)
            result += paginated.data
            page++
        } while (!paginated.isEnd() && page <= MAX_PAGES)
        return result
    }

    companion object {
        private const val MAX_PAGES = 20
    }
}

/**
 * Возвращает id релизов, у которых torrentUpdate вырос относительно прошлой проверки.
 * Релизы, которых нет в [lastSeen], считаются новыми для отслеживания и не попадают в результат:
 * так первый запуск и только что добавленное избранное не вызывают уведомлений.
 */
internal fun findUpdatedReleaseIds(
    lastSeen: Map<String, Int>,
    current: Map<String, Int>,
): Set<String> = current
    .filter { (id, update) -> lastSeen[id]?.let { update > it } == true }
    .keys
