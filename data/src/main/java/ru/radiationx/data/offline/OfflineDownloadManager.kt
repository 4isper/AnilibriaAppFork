package ru.radiationx.data.offline

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.radiationx.data.datasource.remote.IClient
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.system.HttpException
import java.io.File
import java.io.IOException
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

/**
 * Менеджер офлайн-загрузок серий: качает HLS-поток (m3u8 + сегменты) в
 * app-specific хранилище, переписывает плейлист на локальные файлы и хранит
 * записи в [OfflineDownloadStorage].
 *
 * Устойчивость:
 * - пауза/продолжение и докачка: уже скачанные сегменты не перекачиваются,
 *   недокачанный сегмент пишется в `*.part` и удаляется при следующем старте;
 * - сетевые ошибки повторяются с backoff ([retryDelaysMs]), после исчерпания
 *   попыток запись помечается FAILED с флагом `autoResume` и продолжится сама
 *   при появлении сети ([onNetworkAvailable]);
 * - прерванные завершением процесса загрузки восстанавливаются как PAUSED с
 *   `autoResume` и продолжаются при старте приложения ([autoResumePending]);
 * - при старте проверяется целостность готовых загрузок и удаляются
 *   осиротевшие папки, не привязанные к записям;
 * - число одновременных загрузок настраивается ([setParallelLimit]).
 * Скорость и ETA отдаются отдельным потоком [metrics].
 */
fun interface OfflineDownloadsRoot {
    fun resolve(): File
}

/**
 * Обновляет прямую ссылку на поток перед скачиванием (нужно для подписанных
 * ссылок Kodik, которые истекают). Возвращает null, если обновить не удалось.
 */
fun interface OfflineStreamRefresher {
    suspend fun refresh(embedLink: String, quality: PlayerQuality): String?
}

/** Текущие скорость и оставшееся время активной загрузки. */
data class DownloadMetrics(
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
)

class OfflineDownloadManager constructor(
    private val client: IClient,
    private val storage: OfflineDownloadStorage,
    root: OfflineDownloadsRoot,
    private val streamRefresher: OfflineStreamRefresher? = null,
    private val retryDelaysMs: List<Long> = DEFAULT_RETRY_DELAYS_MS,
) {

    companion object {
        const val PLAYLIST_NAME = "index.m3u8"
        const val MAX_PARALLEL_LIMIT = 3
        val DEFAULT_RETRY_DELAYS_MS: List<Long> = listOf(2_000L, 4_000L, 8_000L)

        /** Минимальный запас свободного места, ниже которого загрузка не стартует. */
        const val MIN_FREE_SPACE_BYTES = 100L * 1024L * 1024L

        private const val PART_SUFFIX = ".part"
        private const val BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_BYTES_STEP = 512 * 1024L
        private const val MIN_SPEED_SAMPLE_MS = 400L
        private val INVALID_PATH_CHARS = Regex("[^A-Za-z0-9._-]")
    }

    private class SpeedWindow(
        var lastBytes: Long,
        var lastTimeMs: Long,
        var speedBytesPerSec: Double = 0.0,
    )

    private val downloadsDir: File = root.resolve()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()
    private val queue = ArrayDeque<EpisodeId>()
    private val running = HashMap<EpisodeId, Job>()
    private val retryJobs = ConcurrentHashMap<EpisodeId, Job>()
    private val retryAttempts = ConcurrentHashMap<EpisodeId, Int>()
    private val speedWindows = ConcurrentHashMap<EpisodeId, SpeedWindow>()
    private var parallelLimit = 1

    private val _downloads = MutableStateFlow(restoreInterrupted().also { cleanupOrphans(it) })
    val downloads: StateFlow<List<OfflineDownload>> = _downloads.asStateFlow()

    private val _metrics = MutableStateFlow<Map<EpisodeId, DownloadMetrics>>(emptyMap())
    val metrics: StateFlow<Map<EpisodeId, DownloadMetrics>> = _metrics.asStateFlow()

    private fun restoreInterrupted(): List<OfflineDownload> {
        val restored = storage.load().map { download ->
            when {
                // прервано завершением процесса: файлы и прогресс сохраняем, продолжаем автоматически
                download.isActive -> {
                    download.copy(
                        status = OfflineDownloadStatus.PAUSED,
                        error = null,
                        playlistFile = null,
                        autoResume = true,
                    )
                }

                download.status == OfflineDownloadStatus.COMPLETED -> {
                    val playlistFile = resolvePlaylistFile(download)
                    when {
                        playlistFile?.exists() != true -> download.copy(
                            status = OfflineDownloadStatus.FAILED,
                            error = "Файлы загрузки не найдены",
                            playlistFile = null,
                        )

                        !isPlaylistIntact(playlistFile) -> download.copy(
                            status = OfflineDownloadStatus.FAILED,
                            error = "Файлы загрузки повреждены",
                            playlistFile = null,
                        )

                        else -> download
                    }
                }

                else -> download
            }
        }
        storage.save(restored)
        return restored
    }

    /** Проверяет, что локальный плейлист ссылается на существующие непустые файлы. */
    private fun isPlaylistIntact(playlistFile: File): Boolean {
        val dir = playlistFile.parentFile ?: return false
        val lines = runCatching { playlistFile.readLines() }.getOrNull() ?: return false
        var entries = 0
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val path = line.substringBefore('?').substringBefore('#')
            val file = if (path.startsWith("/")) File(path) else File(dir, path)
            if (!file.exists() || file.length() <= 0L) return false
            entries += 1
        }
        return entries > 0
    }

    /** Удаляет папки и файлы в downloadsDir, не принадлежащие ни одной записи. */
    private fun cleanupOrphans(downloads: List<OfflineDownload>) {
        if (!downloadsDir.exists()) return
        val validDirs = downloads.map { buildDirRelative(it) }.toSet()
        downloadsDir.listFiles()?.filter { it.isFile }?.forEach { it.delete() }
        downloadsDir.listFiles()?.filter { it.isDirectory }?.forEach { top ->
            val topName = top.name
            val hasValidChildren = validDirs.any { it == topName || it.startsWith("$topName/") }
            if (!hasValidChildren) {
                deleteRecursively(top)
                return@forEach
            }
            top.listFiles()?.filter { it.isFile }?.forEach { it.delete() }
            top.listFiles()?.filter { it.isDirectory }?.forEach { child ->
                if ("$topName/${child.name}" !in validDirs) {
                    deleteRecursively(child)
                }
            }
        }
    }

    /** Максимальное число одновременно качающихся серий (1..[MAX_PARALLEL_LIMIT]). */
    fun setParallelLimit(limit: Int) {
        synchronized(stateLock) {
            parallelLimit = limit.coerceIn(1, MAX_PARALLEL_LIMIT)
            dispatchLocked()
        }
    }

    fun enqueue(request: OfflineDownloadRequest) {
        val existing = _downloads.value.find { it.episodeId == request.episodeId }
        if (existing != null && existing.isActive) return
        if (existing != null) {
            stopActiveWork(request.episodeId)
            cleanupDir(existing)
        }
        retryAttempts.remove(request.episodeId)
        val record = OfflineDownload(
            episodeId = request.episodeId,
            releaseId = request.releaseId,
            releaseTitle = request.releaseTitle,
            releasePoster = request.releasePoster,
            episodeTitle = request.episodeTitle,
            quality = request.quality,
            sourceUrl = request.sourceUrl,
            status = OfflineDownloadStatus.QUEUED,
            progress = 0,
            bytesDownloaded = 0L,
            bytesTotal = 0L,
            error = null,
            playlistFile = null,
            createdAt = System.currentTimeMillis(),
            embedLink = request.embedLink,
            qualityLabel = request.qualityLabel,
            autoResume = false,
            voiceTitle = request.voiceTitle,
            kodikTitle = request.kodikTitle,
        )
        _downloads.update { list ->
            list.filterNot { it.episodeId == request.episodeId } + record
        }
        persist()
        launchTask(request.episodeId)
    }

    /** Повтор после ошибки (докачивает уже скачанные сегменты). */
    fun retry(episodeId: EpisodeId) {
        val record = _downloads.value.find { it.episodeId == episodeId } ?: return
        if (record.status != OfflineDownloadStatus.FAILED) return
        manualStart(record)
    }

    /** Продолжает приостановленную (или прерванную) загрузку с места остановки. */
    fun resume(episodeId: EpisodeId) {
        val record = _downloads.value.find { it.episodeId == episodeId } ?: return
        if (record.status != OfflineDownloadStatus.PAUSED && record.status != OfflineDownloadStatus.FAILED) return
        manualStart(record)
    }

    private fun manualStart(record: OfflineDownload) {
        retryAttempts.remove(record.episodeId)
        cancelRetryJob(record.episodeId)
        updateRecord(record.episodeId) {
            it.copy(
                status = OfflineDownloadStatus.QUEUED,
                error = null,
                playlistFile = null,
                autoResume = false,
            )
        }
        launchTask(record.episodeId)
    }

    /**
     * Продолжает загрузки, прерванные завершением процесса (автостарт приложения).
     * Вручную поставленные на паузу записи не трогает.
     */
    fun autoResumePending() {
        val candidates = _downloads.value.filter {
            it.status == OfflineDownloadStatus.PAUSED && it.autoResume
        }
        candidates.forEach { record ->
            retryAttempts.remove(record.episodeId)
            cancelRetryJob(record.episodeId)
            updateRecord(record.episodeId) {
                it.copy(
                    status = OfflineDownloadStatus.QUEUED,
                    error = null,
                    playlistFile = null,
                    autoResume = false,
                )
            }
            launchTask(record.episodeId)
        }
    }

    /**
     * Появление сети: возобновляет записи с `autoResume` (сетевые ошибки,
     * прерванные загрузки) и ускоряет ожидающие backoff повторы.
     */
    fun onNetworkAvailable() {
        val candidates = _downloads.value.filter { download ->
            download.autoResume && (
                download.status == OfflineDownloadStatus.FAILED ||
                    download.status == OfflineDownloadStatus.PAUSED ||
                    download.status == OfflineDownloadStatus.QUEUED
                )
        }
        candidates.forEach { record ->
            retryAttempts.remove(record.episodeId)
            cancelRetryJob(record.episodeId)
            updateRecord(record.episodeId) {
                it.copy(
                    status = OfflineDownloadStatus.QUEUED,
                    error = null,
                    playlistFile = null,
                    autoResume = false,
                )
            }
            launchTask(record.episodeId)
        }
    }

    /** Приостанавливает активную загрузку, сохраняя прогресс и скачанные сегменты. */
    fun pause(episodeId: EpisodeId) {
        val record = _downloads.value.find { it.episodeId == episodeId } ?: return
        if (!record.isActive) return
        stopActiveWork(episodeId)
        retryAttempts.remove(episodeId)
        clearMetrics(episodeId)
        updateRecord(episodeId) {
            it.copy(
                status = OfflineDownloadStatus.PAUSED,
                error = null,
                playlistFile = null,
                autoResume = false,
            )
        }
    }

    /** Ставит на паузу все активные и ожидающие загрузки. */
    fun pauseAllActive() {
        _downloads.value.filter { it.isActive }.forEach { pause(it.episodeId) }
    }

    /** Отменяет (удаляет вместе с файлами) все активные и ожидающие загрузки. */
    fun cancelAllActive() {
        _downloads.value.filter { it.isActive }.forEach { cancel(it.episodeId) }
    }

    /** Продолжает все приостановленные загрузки. */
    fun resumeAllPaused() {
        _downloads.value.filter { it.status == OfflineDownloadStatus.PAUSED }.forEach { resume(it.episodeId) }
    }

    /** Удаляет все приостановленные загрузки вместе с частичными файлами. */
    fun cancelAllPaused() {
        _downloads.value.filter { it.status == OfflineDownloadStatus.PAUSED }.forEach { remove(it.episodeId) }
    }

    /** Отменяет активную загрузку и убирает запись (частичные файлы удаляются). */
    fun cancel(episodeId: EpisodeId) {
        val record = _downloads.value.find { it.episodeId == episodeId } ?: return
        stopActiveWork(episodeId)
        retryAttempts.remove(episodeId)
        clearMetrics(episodeId)
        cleanupDir(record)
        _downloads.update { list -> list.filterNot { it.episodeId == episodeId } }
        persist()
    }

    /** Удаляет запись и все скачанные файлы. */
    fun remove(episodeId: EpisodeId) {
        val record = _downloads.value.find { it.episodeId == episodeId } ?: return
        stopActiveWork(episodeId)
        retryAttempts.remove(episodeId)
        clearMetrics(episodeId)
        cleanupDir(record)
        _downloads.update { list -> list.filterNot { it.episodeId == episodeId } }
        persist()
    }

    fun localPlaylistFile(download: OfflineDownload): File? {
        if (!download.isPlayable) return null
        return resolvePlaylistFile(download)?.takeIf { it.exists() }
    }

    fun localPlaylistUri(download: OfflineDownload): String? {
        val file = localPlaylistFile(download) ?: return null
        return Uri.fromFile(file).toString()
    }

    /** `file:// URI` готового к офлайн-просмотру локального плейлиста серии (если скачана). */
    fun completedLocalUri(episodeId: EpisodeId): String? {
        val download = _downloads.value.find { it.episodeId == episodeId } ?: return null
        if (!download.isPlayable) return null
        return localPlaylistUri(download)
    }

    /** Карта `episodeId -> file:// URI` готовых к офлайн-просмотру серий. */
    fun completedLocalUris(): Map<EpisodeId, String> {
        return _downloads.value.mapNotNull { download ->
            if (!download.isPlayable) return@mapNotNull null
            val uri = localPlaylistUri(download) ?: return@mapNotNull null
            download.episodeId to uri
        }.toMap()
    }

    private fun cancelRetryJob(episodeId: EpisodeId) {
        retryJobs.remove(episodeId)?.cancel()
    }

    /** Останавливает текущую/запланированную работу по серии (слот освободится в finally задачи). */
    private fun stopActiveWork(episodeId: EpisodeId) {
        cancelRetryJob(episodeId)
        synchronized(stateLock) {
            queue.remove(episodeId)
            running[episodeId]?.cancel()
        }
    }

    private fun launchTask(episodeId: EpisodeId) {
        synchronized(stateLock) {
            if (!queue.contains(episodeId)) {
                queue.addLast(episodeId)
            }
            dispatchLocked()
        }
    }

    /** Запускает задачи из очереди в пределах [parallelLimit]. Вызывается под [stateLock]. */
    private fun dispatchLocked() {
        val iterator = queue.iterator()
        while (running.size < parallelLimit && iterator.hasNext()) {
            val id = iterator.next()
            // если задача с этим id ещё завершается (отменяется), подождём её finally
            if (running.containsKey(id)) break
            iterator.remove()
            val record = _downloads.value.find { it.episodeId == id }
            if (record == null || record.status != OfflineDownloadStatus.QUEUED) continue
            val job = scope.launch(start = CoroutineStart.LAZY) {
                process(id)
            }
            // Чистим слот и запускаем следующую задачу по завершении корутины.
            // invokeOnCompletion срабатывает и для отменённой до старта задачи
            // (в отличие от finally внутри её тела).
            job.invokeOnCompletion {
                synchronized(stateLock) {
                    if (running[id] === job) {
                        running.remove(id)
                    }
                    dispatchLocked()
                }
            }
            running[id] = job
            job.start()
        }
    }

    private fun scheduleRetry(episodeId: EpisodeId, delayMs: Long) {
        cancelRetryJob(episodeId)
        val job = scope.launch(start = CoroutineStart.LAZY) {
            delay(delayMs)
            retryJobs.remove(episodeId, coroutineContext[Job])
            synchronized(stateLock) {
                val record = _downloads.value.find { it.episodeId == episodeId }
                if (record?.status == OfflineDownloadStatus.QUEUED &&
                    !queue.contains(episodeId) &&
                    !running.containsKey(episodeId)
                ) {
                    queue.addLast(episodeId)
                    dispatchLocked()
                }
            }
        }
        retryJobs[episodeId] = job
        job.start()
    }

    private suspend fun process(episodeId: EpisodeId) {
        val record = _downloads.value.find { it.episodeId == episodeId } ?: return
        if (record.status != OfflineDownloadStatus.QUEUED) return

        updateRecord(episodeId) {
            it.copy(
                status = OfflineDownloadStatus.DOWNLOADING,
                error = null,
                playlistFile = null,
                autoResume = false,
            )
        }

        val dirRelative = buildDirRelative(record)
        val dir = File(downloadsDir, dirRelative)
        try {
            if (!dir.mkdirs() && !dir.isDirectory) {
                throw OfflineDownloadException("Не удалось создать папку загрузки")
            }
            val usableSpace = downloadsDir.usableSpace
            if (usableSpace in 1 until MIN_FREE_SPACE_BYTES) {
                throw OfflineDownloadException("Недостаточно места на устройстве")
            }
            // Недокачанные сегменты прошлой попытки удаляем — сегменты атомарны
            dir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(PART_SUFFIX) }
                ?.forEach { it.delete() }
            val indexFile = File(dir, PLAYLIST_NAME)
            if (indexFile.exists()) indexFile.delete()

            val sourceUrl = refreshSourceUrl(record)
            if (sourceUrl.isBlank()) {
                // Для Kodik (embedLink) сбой резолва потока считаем временным —
                // сработают backoff-повторы и автопродолжение при появлении сети
                if (!record.embedLink.isNullOrBlank()) {
                    throw IOException("Не удалось получить ссылку на поток")
                }
                throw OfflineDownloadException("Не удалось получить ссылку на поток")
            }
            val media = fetchMediaPlaylist(sourceUrl)
            if (media.isEncrypted) {
                throw OfflineDownloadException(
                    "Защищённый поток (${media.encryptionMethod}) не поддерживается для скачивания"
                )
            }

            val initName = media.initSegmentUrl?.let { "init" + extensionOf(it, ".mp4") }
            val segmentNames = media.segmentUrls.mapIndexed { index, url ->
                "seg_" + index.toString().padStart(5, '0') + extensionOf(url, ".ts")
            }
            val totalUnits = segmentNames.size + if (initName != null) 1 else 0
            if (totalUnits <= 0) {
                throw OfflineDownloadException("Пустой список сегментов")
            }
            val expectedNames = buildSet {
                if (initName != null) add(initName)
                addAll(segmentNames)
            }
            // Файлы от другого набора сегментов (например, после смены качества) отбрасываем
            dir.listFiles()
                ?.filter { it.isFile && it.name !in expectedNames }
                ?.forEach { it.delete() }

            var completedUnits = 0
            var baseBytes = 0L
            if (initName != null) {
                val existing = File(dir, initName)
                if (existing.exists() && existing.length() > 0) {
                    completedUnits += 1
                    baseBytes += existing.length()
                }
            }
            segmentNames.forEach { name ->
                val existing = File(dir, name)
                if (existing.exists() && existing.length() > 0) {
                    completedUnits += 1
                    baseBytes += existing.length()
                }
            }
            val startProgress = ((completedUnits * 100) / totalUnits).coerceIn(0, 99)
            onProgress(episodeId, startProgress, baseBytes, force = true)

            suspend fun downloadUnit(url: String, name: String) {
                val target = File(dir, name)
                if (target.exists() && target.length() > 0) return
                val temp = File(dir, name + PART_SUFFIX)
                val written = downloadToFile(url, temp) { writtenSoFar, contentLength ->
                    val fraction = if (contentLength > 0) {
                        (writtenSoFar.toFloat() / contentLength).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val progress = (((completedUnits + fraction) * 100f) / totalUnits)
                        .toInt()
                        .coerceIn(0, 99)
                    onProgress(episodeId, progress, baseBytes + writtenSoFar)
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                baseBytes += written
                completedUnits += 1
                val progress = ((completedUnits * 100) / totalUnits).coerceIn(0, 99)
                onProgress(episodeId, progress, baseBytes, force = completedUnits == totalUnits)
            }

            if (media.initSegmentUrl != null && initName != null) {
                currentCoroutineContext().ensureActive()
                downloadUnit(media.initSegmentUrl, initName)
            }
            media.segmentUrls.forEachIndexed { index, url ->
                currentCoroutineContext().ensureActive()
                downloadUnit(url, segmentNames[index])
            }

            // Проверка целостности перед финализацией: все сегменты на месте и непустые
            val broken = expectedNames.firstOrNull { name ->
                val file = File(dir, name)
                !file.exists() || file.length() <= 0L
            }
            if (broken != null) {
                throw OfflineDownloadException("Не все сегменты скачаны")
            }

            val localPlaylist = media.rewrite(segmentNames, initName)
            val tmpFile = File(dir, "$PLAYLIST_NAME$PART_SUFFIX")
            tmpFile.writeText(localPlaylist)
            if (indexFile.exists()) indexFile.delete()
            if (!tmpFile.renameTo(indexFile)) {
                tmpFile.copyTo(indexFile, overwrite = true)
                tmpFile.delete()
            }

            clearMetrics(episodeId)
            retryAttempts.remove(episodeId)
            updateRecord(episodeId) {
                it.copy(
                    status = OfflineDownloadStatus.COMPLETED,
                    progress = 100,
                    bytesDownloaded = baseBytes,
                    bytesTotal = baseBytes,
                    error = null,
                    playlistFile = "$dirRelative/$PLAYLIST_NAME",
                    autoResume = false,
                )
            }
        } catch (e: CancellationException) {
            // Пауза/отмена: файлы уже скачанных сегментов оставляем для докачки,
            // недокачанный сегмент (.part) удаляем
            clearMetrics(episodeId)
            dir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(PART_SUFFIX) }
                ?.forEach { it.delete() }
            throw e
        } catch (e: Exception) {
            clearMetrics(episodeId)
            // недокачанный сегмент удаляем, готовые оставляем для повтора
            dir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(PART_SUFFIX) }
                ?.forEach { it.delete() }
            val noSpace = e is IOException && (
                e.message?.contains("ENOSPC", ignoreCase = true) == true ||
                    e.message?.contains("No space", ignoreCase = true) == true
                )
            val message = when {
                e is OfflineDownloadException -> e.message
                e is HttpException -> "Ошибка сервера (${e.code})"
                noSpace -> "Недостаточно места на устройстве"
                e is IOException -> "Ошибка сети"
                else -> e.message ?: "Ошибка загрузки"
            }
            // запись могла быть удалена отменой/удалением — тогда ничего не меняем
            if (_downloads.value.none { it.episodeId == episodeId }) return
            val retryable = !noSpace && (e is IOException || (e is HttpException && e.code >= 500))
            if (retryable) {
                val attempt = retryAttempts[episodeId] ?: 0
                if (attempt < retryDelaysMs.size) {
                    retryAttempts[episodeId] = attempt + 1
                    updateRecord(episodeId) {
                        it.copy(
                            status = OfflineDownloadStatus.QUEUED,
                            error = "Ошибка сети, повторяем…",
                            playlistFile = null,
                            autoResume = true,
                        )
                    }
                    scheduleRetry(episodeId, retryDelaysMs[attempt])
                    return
                }
            }
            updateRecord(episodeId) {
                it.copy(
                    status = OfflineDownloadStatus.FAILED,
                    error = message,
                    playlistFile = null,
                    autoResume = retryable,
                )
            }
        }
    }

    /**
     * Для записей с embed-ссылкой (Kodik) обновляет подписанный URL потока.
     * При ошибке/отсутствии обновления используется сохранённый sourceUrl.
     */
    private suspend fun refreshSourceUrl(record: OfflineDownload): String {
        val embedLink = record.embedLink?.takeIf { it.isNotBlank() } ?: return record.sourceUrl
        val refresher = streamRefresher ?: return record.sourceUrl
        val fresh = try {
            refresher.refresh(embedLink, record.quality)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (fresh.isNullOrBlank() || fresh == record.sourceUrl) return record.sourceUrl
        updateRecord(record.episodeId) { it.copy(sourceUrl = fresh) }
        return fresh
    }

    private suspend fun fetchMediaPlaylist(url: String): HlsPlaylist {
        var currentUrl = url
        repeat(2) {
            val body = client.get(currentUrl, emptyMap())
            if (HlsPlaylistParser.isMasterPlaylist(body)) {
                val variants = HlsPlaylistParser.parseMaster(body, currentUrl)
                val best = variants.maxByOrNull { it.bandwidth }
                    ?: throw OfflineDownloadException("Пустой master-плейлист")
                currentUrl = best.url
            } else {
                return HlsPlaylistParser.parseMedia(body, currentUrl)
            }
        }
        throw OfflineDownloadException("Слишком глубокая вложенность HLS-плейлиста")
    }

    private suspend fun downloadToFile(
        url: String,
        target: File,
        onProgress: (written: Long, total: Long) -> Unit,
    ): Long {
        val response = client.getRaw(url, emptyMap())
        response.use { res ->
            val body = res.body
            val contentLength = body.contentLength()
            var writtenTotal = 0L
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        writtenTotal += read
                        onProgress(writtenTotal, contentLength)
                    }
                }
            }
            return writtenTotal
        }
    }

    private fun onProgress(
        episodeId: EpisodeId,
        progress: Int,
        bytesDownloaded: Long,
        force: Boolean = false,
    ) {
        val current = _downloads.value.find { it.episodeId == episodeId } ?: return
        if (current.status != OfflineDownloadStatus.DOWNLOADING) return
        val clampedProgress = progress.coerceIn(0, 100)
        val sameProgress = current.progress == clampedProgress
        val bytesStep = bytesDownloaded - current.bytesDownloaded
        if (!force && sameProgress && bytesStep < PROGRESS_BYTES_STEP) return
        updateRecord(episodeId, persist = false) {
            it.copy(progress = clampedProgress, bytesDownloaded = bytesDownloaded)
        }
        updateMetrics(episodeId, clampedProgress, bytesDownloaded)
    }

    private fun updateMetrics(episodeId: EpisodeId, progress: Int, bytesDownloaded: Long) {
        val now = System.currentTimeMillis()
        val window = speedWindows.computeIfAbsent(episodeId) {
            SpeedWindow(lastBytes = bytesDownloaded, lastTimeMs = now)
        }
        val deltaMs = now - window.lastTimeMs
        if (deltaMs >= MIN_SPEED_SAMPLE_MS) {
            val deltaBytes = (bytesDownloaded - window.lastBytes).coerceAtLeast(0L)
            val instantSpeed = deltaBytes * 1000.0 / deltaMs
            window.speedBytesPerSec = if (window.speedBytesPerSec <= 0.0) {
                instantSpeed
            } else {
                window.speedBytesPerSec * 0.65 + instantSpeed * 0.35
            }
            window.lastTimeMs = now
            window.lastBytes = bytesDownloaded
        }
        val speed = window.speedBytesPerSec.toLong()
        if (speed <= 0L) return
        val etaSeconds: Long? = if (progress in 1..99 && window.speedBytesPerSec > 0.0) {
            val estimatedTotal = bytesDownloaded * 100.0 / progress
            val remainingBytes = (estimatedTotal - bytesDownloaded).coerceAtLeast(0.0)
            (remainingBytes / window.speedBytesPerSec).toLong().coerceAtLeast(0L)
        } else {
            null
        }
        val metrics = DownloadMetrics(speedBytesPerSec = speed, etaSeconds = etaSeconds)
        _metrics.update { current ->
            if (current[episodeId] == metrics) current else current + (episodeId to metrics)
        }
    }

    private fun clearMetrics(episodeId: EpisodeId) {
        speedWindows.remove(episodeId)
        _metrics.update { current ->
            if (episodeId in current) current - episodeId else current
        }
    }

    private fun updateRecord(
        episodeId: EpisodeId,
        persist: Boolean = true,
        transform: (OfflineDownload) -> OfflineDownload,
    ) {
        var changed = false
        _downloads.update { list ->
            changed = false
            list.map { record ->
                if (record.episodeId == episodeId) {
                    val updated = transform(record)
                    if (updated != record) changed = true
                    updated
                } else {
                    record
                }
            }
        }
        if (changed && persist) {
            persist()
        }
    }

    private fun persist() {
        storage.save(_downloads.value)
    }

    private fun buildDirRelative(record: OfflineDownload): String {
        val episodeKey = record.episodeId.id
            .replace(INVALID_PATH_CHARS, "_")
            .ifEmpty { "episode" }
        return "${record.releaseId.id}/${episodeKey}_${record.quality.name.lowercase()}"
    }

    private fun resolvePlaylistFile(download: OfflineDownload): File? {
        return download.playlistFile?.let { File(downloadsDir, it) }
    }

    private fun cleanupDir(download: OfflineDownload) {
        deleteRecursively(File(downloadsDir, buildDirRelative(download)))
    }

    private fun deleteRecursively(file: File) {
        try {
            file.deleteRecursively()
        } catch (_: Exception) {
        }
    }

    private fun extensionOf(url: String, fallback: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return fallback
        val extension = name.substring(dot)
        val valid = extension.length in 2..6 && extension.drop(1).all { it.isLetterOrDigit() }
        return if (valid) extension.lowercase() else fallback
    }
}
