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
import ru.radiationx.quill.get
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
        if (!applicationContext.get<PreferencesHolder>().notificationsAll.value) return
        if (!NewEpisodesNotifier.canNotify(applicationContext)) return
        if (applicationContext.get<AuthRepository>().getAuthState() != AuthState.AUTH) return

        val storage = applicationContext.get<NewEpisodesStorage>()
        val favorites = loadFavorites()
        if (favorites.isEmpty()) {
            storage.saveLastSeen(emptyMap())
            return
        }

        val lastSeen = storage.getLastSeen()
        val fresh = favorites.filter { release ->
            val seenUpdate = lastSeen[release.id.id.toString()]
            seenUpdate != null && release.torrentUpdate > seenUpdate
        }

        if (fresh.isNotEmpty()) {
            NewEpisodesNotifier.show(applicationContext, fresh)
        }

        storage.saveLastSeen(
            favorites.associate { it.id.id.toString() to it.torrentUpdate }
        )
    }

    private suspend fun loadFavorites(): List<Release> {
        val repository = applicationContext.get<FavoriteRepository>()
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
