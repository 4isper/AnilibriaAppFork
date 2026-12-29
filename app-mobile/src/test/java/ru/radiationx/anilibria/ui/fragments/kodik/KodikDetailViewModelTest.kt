package ru.radiationx.anilibria.ui.fragments.kodik

import android.content.SharedPreferences
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayIds
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikTranslation
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.offline.OfflineDownloadRequest
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.data.offline.OfflineKodikTitle
import ru.radiationx.data.repository.KodikRepository
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class KodikDetailViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val repository = mockk<KodikRepository>(relaxed = true)
    private val downloadManager = mockk<OfflineDownloadManager>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private val playbackStorage = mockk<KodikPlaybackStorage>(relaxed = true)

    private val downloadsFlow = MutableStateFlow<List<OfflineDownload>>(emptyList())
    private val metricsFlow = MutableStateFlow<Map<EpisodeId, DownloadMetrics>>(emptyMap())
    private val playbackFlow = MutableStateFlow<Map<String, KodikPlaybackPosition>>(emptyMap())
    private var downloadMode: DownloadQualityMode = DownloadQualityMode.ASK

    private val route = KodikTitleRoute(id = "serial-1", year = 2020, title = "Тайтл")
    private val releaseId = KodikPlayIds.detailReleaseId("Тайтл")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { downloadManager.downloads } returns downloadsFlow
        every { downloadManager.metrics } returns metricsFlow
        every { playbackStorage.observe() } returns playbackFlow
        val prefs = mockk<SharedPreferences>(relaxed = true)
        val preference = AppPreference(
            key = "download.quality.mode",
            sharedPreferences = prefs,
            get = { downloadMode },
            set = { _, _ -> },
        )
        every { preferences.downloadQuality } returns preference
        every { repository.hasToken() } returns true
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun release(
        translationId: Int = 10,
        translationTitle: String = "AniDUB",
        poster: String? = "//poster",
        quality: String? = "720p",
        episodes: List<KodikEpisode> = emptyList(),
        link: String = "https://kodik/player",
    ) = KodikRelease(
        id = "serial-1",
        type = "anime-serial",
        link = link,
        title = "Kodik Тайтл",
        titleOrig = "Orig",
        otherTitle = null,
        year = 2020,
        translation = KodikTranslation(translationId, translationTitle, "voice"),
        quality = quality,
        shikimoriId = null,
        kinopoiskId = null,
        imdbId = null,
        episodesCount = episodes.size,
        lastSeason = null,
        lastEpisode = null,
        poster = poster,
        description = "Описание",
        genres = listOf("Экшен"),
        rating = 8.5,
        ageRating = "16+",
        kind = "TV",
        status = "ongoing",
        studios = listOf("Studio"),
        seasons = emptyList(),
        episodes = episodes,
    )

    private fun episode(number: String, season: Int = 1, title: String? = null, link: String = "https://kodik/ep/$number") =
        KodikEpisode(season = season, number = number, title = title, link = link)

    private fun newViewModel() =
        KodikDetailViewModel(route, repository, downloadManager, preferences, playbackStorage)

    private fun record(
        episodeId: EpisodeId,
        status: OfflineDownloadStatus,
        qualityLabel: String? = null,
    ) = OfflineDownload(
        episodeId = episodeId,
        releaseId = episodeId.releaseId,
        releaseTitle = "Kodik Тайтл",
        releasePoster = null,
        episodeTitle = "Серия 1",
        quality = PlayerQuality.SD,
        sourceUrl = "https://cdn/x.m3u8",
        status = status,
        progress = 50,
        bytesDownloaded = 10,
        bytesTotal = 100,
        error = null,
        playlistFile = "${episodeId.releaseId.id}/${episodeId.id}_sd/index.m3u8",
        createdAt = 1L,
        embedLink = null,
        qualityLabel = qualityLabel,
    )

    @Test
    fun `load sorts episodes and builds translation tabs with fallback titles`() = runTest(dispatcher) {
        val first = release(
            translationId = 10,
            poster = null,
            episodes = listOf(
                episode("2"),
                episode("1", title = null),
            ),
        )
        val second = release(
            translationId = 20,
            translationTitle = "AniLibria",
            poster = "https://img/p.jpg",
            episodes = emptyList(),
            link = "https://kodik/single",
            quality = null,
        )
        coEvery { repository.loadTitle("serial-1", null, null, null, 2020) } returns listOf(first, second)

        val viewModel = newViewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.loaded)
        assertFalse(state.loading)
        assertNull(state.error)
        assertEquals("Kodik Тайтл", state.title)
        assertEquals("https://img/p.jpg", state.poster)
        assertEquals(2, state.translations.size)

        val tab = state.translations[0]
        assertEquals("10", tab.key)
        assertEquals("AniDUB", tab.title)
        assertEquals("720p", tab.quality)
        assertNull(tab.singleLink)
        assertEquals(listOf("1", "2"), tab.episodes.map { it.key.split(":").last() })
        assertEquals(listOf("Серия 1", "Серия 2"), tab.episodes.map { it.title })
        assertEquals(listOf("key:1:1", "key:1:2"), tab.episodes.map { "key:${it.key.split(":").drop(1).joinToString(":")}" })

        val singleTab = state.translations[1]
        assertEquals("20", singleTab.key)
        assertTrue(singleTab.episodes.isEmpty())
        assertEquals("https://kodik/single", singleTab.singleLink)

        assertStateHasDownloadsAreEmpty(viewModel)
    }

    private fun assertStateHasDownloadsAreEmpty(viewModel: KodikDetailViewModel) {
        assertTrue(viewModel.state.value.downloads.isEmpty())
        assertNull(viewModel.state.value.downloadSummary)
    }

    @Test
    fun `load without token shows token error`() = runTest(dispatcher) {
        every { repository.hasToken() } returns false
        val viewModel = newViewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.loading)
        assertTrue(state.loaded)
        assertTrue(state.error.orEmpty().contains("Не задан API-токен Kodik"))
        coVerifyZeroLoadTitle()
    }

    private suspend fun coVerifyZeroLoadTitle() {
        coVerifyLoadTitleCount(0)
    }

    private suspend fun coVerifyLoadTitleCount(count: Int) {
        io.mockk.coVerify(exactly = count) { repository.loadTitle(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `load failure sets message and load retries successfully`() = runTest(dispatcher) {
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } throws IOException("offline")
        val viewModel = newViewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.error.orEmpty().contains("Нет соединения с сервером Kodik"))
        assertFalse(viewModel.state.value.loading)

        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1"))))
        viewModel.load()
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertTrue(viewModel.state.value.loaded)
        assertEquals(1, viewModel.state.value.translations.single().episodes.size)
    }

    @Test
    fun `translation select updates selected key`() = runTest(dispatcher) {
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(translationId = 10), release(translationId = 20))
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onTranslationSelect("20")
        assertEquals("20", viewModel.state.value.selectedTranslationKey)
    }

    @Test
    fun `download click on completed episode opens removal sheet`() = runTest(dispatcher) {
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1", link = "https://kodik/ep/1"))))
        val viewModel = newViewModel()
        advanceUntilIdle()
        val link = "https://kodik/ep/1"
        val episodeId = KodikPlayIds.episodeId(link, releaseId)
        downloadsFlow.value = listOf(record(episodeId, OfflineDownloadStatus.COMPLETED, "720p"))

        viewModel.onEpisodeDownloadClick(link, "Серия 1")

        val sheet = requireNotNull(viewModel.state.value.downloadSheet)
        assertEquals(episodeId, sheet.episodeId)
        assertEquals(link, sheet.embedLink)
        assertFalse(sheet.loading)
        assertEquals("720p", sheet.completedQuality)
        verify(exactly = 0) { downloadManager.enqueue(any()) }
        io.mockk.coVerify(exactly = 0) { repository.resolveStream(any(), any()) }
    }

    @Test
    fun `download click ignores active and resumes paused episode`() = runTest(dispatcher) {
        val link = "https://kodik/ep/1"
        val episodeId = KodikPlayIds.episodeId(link, releaseId)
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1", link = link))))
        val viewModel = newViewModel()
        advanceUntilIdle()

        downloadsFlow.value = listOf(record(episodeId, OfflineDownloadStatus.DOWNLOADING))
        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        assertNull(viewModel.state.value.downloadSheet)
        verify(exactly = 0) { downloadManager.resume(any()) }

        downloadsFlow.value = listOf(record(episodeId, OfflineDownloadStatus.PAUSED))
        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        verify(exactly = 1) { downloadManager.resume(episodeId) }
    }

    @Test
    fun `quick download resolves streams and picks closest quality`() = runTest(dispatcher) {
        downloadMode = DownloadQualityMode.HD
        val link = "https://kodik/ep/1"
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1", link = link))))
        coEvery { repository.resolveStream(link, any()) } returns
            KodikStream(mapOf(480 to "https://cdn/480", 720 to "https://cdn/720"))
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        advanceUntilIdle()

        val requestSlot = slot<OfflineDownloadRequest>()
        verify(exactly = 1) { downloadManager.enqueue(capture(requestSlot)) }
        val request = requestSlot.captured
        assertEquals(KodikPlayIds.episodeId(link, releaseId), request.episodeId)
        assertEquals(releaseId, request.releaseId)
        assertEquals("Kodik Тайтл", request.releaseTitle)
        assertEquals("Серия 1", request.episodeTitle)
        assertEquals(PlayerQuality.HD, request.quality)
        assertEquals("https://cdn/720", request.sourceUrl)
        assertEquals(link, request.embedLink)
        assertEquals("720p", request.qualityLabel)
        // в загрузке сохраняется название озвучки (перевода)
        assertEquals("AniDUB", request.voiceTitle)
        assertEquals(
            OfflineKodikTitle(id = "serial-1", year = 2020, title = "Тайтл"),
            request.kodikTitle,
        )
        assertNull(viewModel.state.value.downloadSheet)
    }

    @Test
    fun `quick download reports empty streams and resolve failure in sheet`() = runTest(dispatcher) {
        downloadMode = DownloadQualityMode.SD
        val link = "https://kodik/ep/1"
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1", link = link))))
        coEvery { repository.resolveStream(link, any()) } returns KodikStream(emptyMap())
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        advanceUntilIdle()
        var sheet = requireNotNull(viewModel.state.value.downloadSheet)
        assertEquals("Kodik не вернул доступные потоки", sheet.error)
        assertFalse(sheet.loading)
        verify(exactly = 0) { downloadManager.enqueue(any()) }

        coEvery { repository.resolveStream(link, any()) } throws IOException("offline")
        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        advanceUntilIdle()
        sheet = requireNotNull(viewModel.state.value.downloadSheet)
        assertEquals("Нет соединения с сервером Kodik", sheet.error)
    }

    @Test
    fun `ask mode loads quality options and select enqueues download`() = runTest(dispatcher) {
        downloadMode = DownloadQualityMode.ASK
        val link = "https://kodik/ep/1"
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1", link = link))))
        coEvery { repository.resolveStream(link, any()) } returns
            KodikStream(mapOf(1080 to "https://cdn/1080", 480 to "https://cdn/480", 720 to "https://cdn/720"))
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        advanceUntilIdle()

        val sheet = requireNotNull(viewModel.state.value.downloadSheet)
        assertFalse(sheet.loading)
        assertNull(sheet.error)
        assertEquals(listOf("480p", "720p", "1080p"), sheet.options.map { it.label })
        assertEquals(listOf(PlayerQuality.SD, PlayerQuality.HD, PlayerQuality.FULLHD), sheet.options.map { it.quality })

        val chosen = sheet.options[1]
        viewModel.onDownloadSelect(chosen)

        assertNull(viewModel.state.value.downloadSheet)
        val requestSlot = slot<OfflineDownloadRequest>()
        verify(exactly = 1) { downloadManager.enqueue(capture(requestSlot)) }
        val request = requestSlot.captured
        assertEquals(chosen.quality, request.quality)
        assertEquals("https://cdn/720", request.sourceUrl)
        assertEquals("720p", request.qualityLabel)
        assertEquals("AniDUB", request.voiceTitle)
        assertEquals(
            OfflineKodikTitle(id = "serial-1", year = 2020, title = "Тайтл"),
            request.kodikTitle,
        )
    }

    @Test
    fun `download sheet dismiss remove and cancel actions`() = runTest(dispatcher) {
        val link = "https://kodik/ep/1"
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1", link = link))))
        coEvery { repository.resolveStream(link, any()) } returns KodikStream(mapOf(480 to "https://cdn/480"))
        val viewModel = newViewModel()
        advanceUntilIdle()

        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        advanceUntilIdle()
        viewModel.onDownloadDismiss()
        assertNull(viewModel.state.value.downloadSheet)

        viewModel.onDownloadCancel(link)
        verify { downloadManager.cancel(KodikPlayIds.episodeId(link, releaseId)) }

        val episodeId = KodikPlayIds.episodeId(link, releaseId)
        downloadsFlow.value = listOf(record(episodeId, OfflineDownloadStatus.COMPLETED))
        viewModel.onEpisodeDownloadClick(link, "Серия 1")
        viewModel.onDownloadRemove()
        verify { downloadManager.remove(episodeId) }
        assertNull(viewModel.state.value.downloadSheet)
    }

    @Test
    fun `batch download ask mode opens sheet and select enqueues skipping active and completed`() = runTest(dispatcher) {
        downloadMode = DownloadQualityMode.ASK
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1"), episode("2"), episode("3"))))
        val viewModel = newViewModel()
        advanceUntilIdle()

        val episodes = listOf(
            KodikEpisodeUi("k1", "Серия 1", "https://kodik/ep/1"),
            KodikEpisodeUi("k2", "Серия 2", "https://kodik/ep/2"),
            KodikEpisodeUi("k3", "Серия 3", "https://kodik/ep/3"),
            KodikEpisodeUi("k4", "Пустая", " "),
        )
        val activeId = KodikPlayIds.episodeId("https://kodik/ep/1", releaseId)
        val completedId = KodikPlayIds.episodeId("https://kodik/ep/3", releaseId)
        downloadsFlow.value = listOf(
            record(activeId, OfflineDownloadStatus.DOWNLOADING),
            record(completedId, OfflineDownloadStatus.COMPLETED),
        )

        viewModel.onBatchDownloadClick(episodes)
        val sheet = requireNotNull(viewModel.state.value.batchDownloadSheet)
        assertEquals(3, sheet.episodesCount)
        assertEquals(PlayerQuality.entries.toList(), sheet.options)

        viewModel.onBatchDownloadSelect(PlayerQuality.HD)

        assertNull(viewModel.state.value.batchDownloadSheet)
        val requests = mutableListOf<OfflineDownloadRequest>()
        verify(exactly = 1) { downloadManager.enqueue(capture(requests)) }
        val request = requests.single()
        assertEquals(KodikPlayIds.episodeId("https://kodik/ep/2", releaseId), request.episodeId)
        assertEquals(PlayerQuality.HD, request.quality)
        assertEquals("", request.sourceUrl)
        assertEquals("https://kodik/ep/2", request.embedLink)
        assertEquals("Серия 2", request.episodeTitle)
        assertEquals(releaseId, request.releaseId)
        assertEquals("AniDUB", request.voiceTitle)
        assertEquals(
            OfflineKodikTitle(id = "serial-1", year = 2020, title = "Тайтл"),
            request.kodikTitle,
        )
    }

    @Test
    fun `batch download fixed quality enqueues immediately and dismiss clears pending`() = runTest(dispatcher) {
        downloadMode = DownloadQualityMode.SD
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1"), episode("2"))))
        val viewModel = newViewModel()
        advanceUntilIdle()
        val episodes = listOf(
            KodikEpisodeUi("k1", "Серия 1", "https://kodik/ep/1"),
            KodikEpisodeUi("k2", "Серия 2", "https://kodik/ep/2"),
        )

        viewModel.onBatchDownloadClick(episodes)
        val requests = mutableListOf<OfflineDownloadRequest>()
        verify(exactly = 2) { downloadManager.enqueue(capture(requests)) }
        assertTrue(requests.all { it.quality == PlayerQuality.SD && it.sourceUrl.isEmpty() })
        assertNull(viewModel.state.value.batchDownloadSheet)

        // ASK-режим: dismiss очищает отложенную пачку
        downloadMode = DownloadQualityMode.ASK
        viewModel.onBatchDownloadClick(episodes)
        viewModel.onBatchDownloadDismiss()
        assertNull(viewModel.state.value.batchDownloadSheet)
        viewModel.onBatchDownloadSelect(PlayerQuality.HD)
        verify(exactly = 2) { downloadManager.enqueue(any()) }
    }

    @Test
    fun `downloads flow updates summary and map`() = runTest(dispatcher) {
        coEvery { repository.loadTitle(any(), any(), any(), any(), any()) } returns
            listOf(release(episodes = listOf(episode("1"))))
        val viewModel = newViewModel()
        advanceUntilIdle()
        val id = EpisodeId("kodik:abc", releaseId)
        val activeId = EpisodeId("kodik:active", releaseId)
        downloadsFlow.value = listOf(
            record(id, OfflineDownloadStatus.PAUSED),
            record(activeId, OfflineDownloadStatus.DOWNLOADING),
            record(EpisodeId("foreign", ru.radiationx.data.entity.domain.types.ReleaseId(5)), OfflineDownloadStatus.DOWNLOADING),
        )
        metricsFlow.value = mapOf(activeId to DownloadMetrics(speedBytesPerSec = 1000L, etaSeconds = 42L))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(3, state.downloads.size)
        val summary = requireNotNull(state.downloadSummary)
        assertEquals(1, summary.activeCount)
        assertEquals(50, summary.percent)
        assertEquals(1000L, summary.speedBytesPerSec)
        assertEquals(42L, summary.etaSeconds)
    }
}
