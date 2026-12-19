package ru.radiationx.data.datasource.remote.api

import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import ru.radiationx.data.MainClient
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.datasource.remote.common.CheckerReserveSources
import ru.radiationx.data.datasource.remote.fetchResponse
import ru.radiationx.data.entity.response.updater.UpdateDataRootResponse
import javax.inject.Inject

/**
 * Проверка обновлений идёт только по своим источникам форка (check.json / check-tv.json).
 * Запрос app_update к API апстрима не используется: он возвращает данные официального
 * приложения и его ссылки на скачивание.
 */
class CheckerApi @Inject constructor(
    @MainClient private val mainClient: IClient,
    private val reserveSources: CheckerReserveSources,
    private val moshi: Moshi
) {

    suspend fun checkUpdate(): UpdateDataRootResponse {
        var lastError: Throwable? = null
        reserveSources.sources.forEach { url ->
            try {
                return getReserve(url)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Throwable) {
                lastError = ex
            }
        }
        throw lastError ?: IllegalStateException("No update sources available")
    }

    private suspend fun getReserve(url: String): UpdateDataRootResponse = mainClient
        .get(url, emptyMap())
        .fetchResponse(moshi)
}
