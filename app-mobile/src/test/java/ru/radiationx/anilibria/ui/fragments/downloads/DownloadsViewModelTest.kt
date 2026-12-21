package ru.radiationx.anilibria.ui.fragments.downloads

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.offline.OfflineDownloadStatus

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val downloadsFlow = MutableStateFlow<List<OfflineDownload>>(emptyList())
    private val metricsFlow = MutableStateFlow<Map<EpisodeId, DownloadMetrics>>(emptyMap())
    private lateinit var manager: OfflineDownloadManager
    private lateinit var viewModel: DownloadsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        manager = mockk(relaxed = true)
        every { manager.downloads } returns downloadsFlow
        every { manager.metrics } returns metricsFlow
        viewModel = DownloadsViewModel(manager)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun record(
        episode: String,
        releaseId: Int = 10289,
        releaseTitle: String = "Тайтл",
        status: OfflineDownloadStatus = OfflineDownloadStatus.COMPLETED,
        embedLink: String? = null,
        qualityLabel: String? = null,
        createdAt: Long = episode.hashCode().toLong(),
        progress: Int = 100,
    ) = OfflineDownload(
        episodeId = EpisodeId(episode, ReleaseId(releaseId)),
        releaseId = ReleaseId(releaseId),
        releaseTitle = releaseTitle,
        releasePoster = null,
        episodeTitle = "Серия $episode",
        quality = PlayerQuality.SD,
        sourceUrl = "https://example.com/$episode.m3u8",
        status = status,
        progress = progress,
        bytesDownloaded = 1000,
        bytesTotal = 1000,
        error = null,
        playlistFile = "$releaseId/${episode}_sd/index.m3u8",
        createdAt = createdAt,
        embedLink = embedLink,
        qualityLabel = qualityLabel,
    )

    @Test
    fun `state groups downloads by release and computes summary and paused count`() = runTest(dispatcher) {
        val first = record("1", releaseTitle = "Первый", status = OfflineDownloadStatus.DOWNLOADING, progress = 50)
        val second = record("2", releaseTitle = "Первый", status = OfflineDownloadStatus.PAUSED, progress = 40)
        val third = record("k1", releaseId = 777, releaseTitle = " ", status = OfflineDownloadStatus.COMPLETED, embedLink = "https://kodik/1")
        downloadsFlow.value = listOf(first, second, third)
        metricsFlow.value = mapOf(first.episodeId to DownloadMetrics(speedBytesPerSec = 1_048_576))

        val state = viewModel.state.value
        assertEquals(2, state.groups.size)
        assertEquals("Первый", state.groups[0].title)
        assertEquals(listOf(first.episodeId, second.episodeId), state.groups[0].items.map { it.episodeId })
        assertEquals("Релиз", state.groups[1].title)
        assertEquals(1, state.pausedCount)
        assertEquals(1, state.summary?.activeCount)
        assertEquals(1_048_576L, state.metrics[first.episodeId]?.speedBytesPerSec)
        assertEquals(
            DownloadsUsage(releasesCount = 2, episodesCount = 3, totalBytes = 3000L),
            state.usage
        )
    }

    @Test
    fun `click completed kodik record emits play event with playlist of downloaded kodik episodes`() = runTest(dispatcher) {
        val k1 = record("k1", status = OfflineDownloadStatus.COMPLETED, embedLink = "https://kodik/1", createdAt = 10)
        val k2 = record("k2", status = OfflineDownloadStatus.COMPLETED, embedLink = "https://kodik/2", createdAt = 20)
        val ani = record("19", status = OfflineDownloadStatus.COMPLETED, embedLink = null, createdAt = 5)
        downloadsFlow.value = listOf(k1, k2, ani)

        val events = mutableListOf<DownloadsPlayEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.playEvent.collect { events += it } }
        viewModel.onItemClick(k2)
        job.cancel()

        val event = events.single()
        assertEquals(k2.episodeId, event.episodeId)
        val request = requireNotNull(event.kodikRequest)
        assertEquals("https://kodik/2", request.embedLink)
        assertEquals(listOf("k1", "k2"), request.episodes.map { it.episodeId.id })
        assertEquals("Тайтл", request.releaseTitle)
    }

    @Test
    fun `click completed ani record emits event without kodik request`() = runTest(dispatcher) {
        val ani = record("19", status = OfflineDownloadStatus.COMPLETED, embedLink = null)
        downloadsFlow.value = listOf(ani)

        val events = mutableListOf<DownloadsPlayEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.playEvent.collect { events += it } }
        viewModel.onItemClick(ani)
        job.cancel()

        assertEquals(ani.episodeId, events.single().episodeId)
        assertNull(events.single().kodikRequest)
    }

    @Test
    fun `click failed retries and paused resumes while active does nothing`() = runTest(dispatcher) {
        val failed = record("1", status = OfflineDownloadStatus.FAILED)
        val paused = record("2", status = OfflineDownloadStatus.PAUSED)
        val active = record("3", status = OfflineDownloadStatus.DOWNLOADING)

        val events = mutableListOf<DownloadsPlayEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.playEvent.collect { events += it } }
        viewModel.onItemClick(failed)
        viewModel.onItemClick(paused)
        viewModel.onItemClick(active)
        job.cancel()

        verify(exactly = 1) { manager.retry(failed.episodeId) }
        verify(exactly = 1) { manager.resume(paused.episodeId) }
        assertTrue(events.isEmpty())
    }

    @Test
    fun `item and batch actions delegate to manager`() = runTest(dispatcher) {
        val item = record("1", status = OfflineDownloadStatus.DOWNLOADING)
        viewModel.onPauseClick(item)
        viewModel.onResumeClick(item)
        viewModel.onCancelClick(item)
        viewModel.onRemoveClick(item)
        viewModel.onRetryClick(item)
        viewModel.onPauseAllClick()
        viewModel.onResumeAllClick()

        verify(exactly = 1) { manager.pause(item.episodeId) }
        verify(exactly = 1) { manager.resume(item.episodeId) }
        verify(exactly = 1) { manager.cancel(item.episodeId) }
        verify(exactly = 1) { manager.remove(item.episodeId) }
        verify(exactly = 1) { manager.retry(item.episodeId) }
        verify(exactly = 1) { manager.pauseAllActive() }
        verify(exactly = 1) { manager.resumeAllPaused() }
    }
}
