package ru.radiationx.data.cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.radiationx.data.kodik.KodikCacheStats
import ru.radiationx.data.player.PlayerCacheDataSourceProvider
import ru.radiationx.data.repository.KodikRepository
import java.io.File

/**
 * Учёт и очистка кэша приложения: размер cacheDir (медиа-кэш плеера, кэш картинок Coil,
 * временные файлы), очистка медиа-кэша и временных файлов, а также in-memory кэшей Kodik.
 * Кэш изображений Coil чистится на уровне приложения через LibriaImageLoader.
 */
class AppCacheManager constructor(
    private val context: Context,
    private val playerCacheProvider: PlayerCacheDataSourceProvider,
    private val kodikRepository: KodikRepository,
) {

    companion object {
        private val TEMP_CACHE_DIRS = listOf("anilibria_remote", "anilibria_export", "uil-images")
    }

    /** Суммарный размер всего кэша на диске (cacheDir рекурсивно). */
    suspend fun diskCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        calculateDirSize(context.cacheDir)
    }

    /**
     * Чистит медиа-кэш плеера и временные файлы. Возвращает оценку освобождённого
     * объёма (размер кэша до очистки).
     */
    suspend fun clearDiskCache(): Long = withContext(Dispatchers.IO) {
        val before = calculateDirSize(context.cacheDir)
        try {
            playerCacheProvider.clearCache()
        } catch (_: Exception) {
        }
        TEMP_CACHE_DIRS.forEach { name ->
            File(context.cacheDir, name).listFiles()?.forEach { child ->
                try {
                    child.deleteRecursively()
                } catch (_: Exception) {
                }
            }
        }
        before
    }

    fun clearMemoryCaches() {
        kodikRepository.clearMemoryCaches()
    }

    fun kodikCacheStats(): KodikCacheStats = kodikRepository.cacheStats()
}
