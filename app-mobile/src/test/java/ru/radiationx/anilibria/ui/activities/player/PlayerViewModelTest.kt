package ru.radiationx.anilibria.ui.activities.player

import android.content.SharedPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.ui.activities.player.di.SharedPlayerData
import ru.radiationx.anilibria.ui.activities.player.models.PlayerAction
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.kodik.KodikPlayEpisode
import ru.radiationx.data.entity.domain.kodik.KodikPlayRequest
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.data.repository.HistoryRepository
import ru.radiationx.data.repository.KodikRepository
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {

    private val mainDispatcher = UnconfinedTestDispatcher()

    private lateinit var shared: SharedPlayerData
    private lateinit var releaseInteractor: ReleaseInteractor
    private lateinit var historyRepository: HistoryRepository
    private lateinit var checker: EpisodesCheckerHolder
    private lateinit var preferences: PreferencesHolder
    private lateinit var downloadManager: OfflineDownloadManager
    private lateinit var kodikRepository: KodikRepository
    private lateinit var playbackStorage: KodikPlaybackStorage
    private val downloadsFlow = MutableStateFlow<List<OfflineDownload>>(emptyList())

    private var collectorJob: Job? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        shared = SharedPlayerData()
        releaseInteractor = mockk(relaxed = true)
        historyRepository = mockk(relaxed = true)
        checker = mockk(relaxed = true)
        preferences = mockk(relaxed = true)
        every { preferences.playerQuality } returns preferenceOf(PlayerQuality.HD)
        downloadManager = mockk(relaxed = true)
        every { downloadManager.downloads } returns downloadsFlow
        every { downloadManager.completedLocalUris() } returns emptyMap()
        kodikRepository = mockk(relaxed = true)
        playbackStorage = mockk(relaxed = true)
        every { playbackStorage.get(any()) } returns null
        every { releaseInteractor.getCachedFull(any()) } returns null
    }

    @After
    fun tearDown() {
        collectorJob?.cancel()
        Dispatchers.resetMain()
    }

    private fun preferenceOf(value: PlayerQuality): AppPreference<PlayerQuality> {
        val prefs = mockk<SharedPreferences>(relaxed = true)
        return AppPreference(
            key = "player_quality",
            sharedPreferences = prefs,
            get = { value },
            set = { _, _ -> },
        )
    }

    private fun createViewModel() = PlayerViewModel(
        sharedPlayerData = shared,
        releaseInteractor = releaseInteractor,
        historyRepository = historyRepository,
        episodesCheckerHolder = checker,
        preferencesHolder = preferences,
        offlineDownloadManager = downloadManager,
        kodikRepository = kodikRepository,
        kodikPlaybackStorage = playbackStorage,
    )

    private fun collectActions(viewModel: PlayerViewModel): CopyOnWriteArrayList<PlayerAction> {
        val actions = CopyOnWriteArrayList<PlayerAction>()
        collectorJob = CoroutineScope(Dispatchers.Unconfined).launch {
            viewModel.actions.collect { actions += it }
        }
        return actions
    }

    private fun offlineRecord(
        episodeId: EpisodeId,
        status: OfflineDownloadStatus = OfflineDownloadStatus.COMPLETED,
        releaseTitle: String = "Тайтл",
        embedLink: String? = null,
        createdAt: Long = 1L,
    ) = OfflineDownload(
        episodeId = episodeId,
        releaseId = episodeId.releaseId,
        releaseTitle = releaseTitle,
        releasePoster = null,
        episodeTitle = "Серия ${episodeId.id}",
        quality = PlayerQuality.SD,
        sourceUrl = "https://example.com/${episodeId.id}.m3u8",
        status = status,
        progress = 100,
        bytesDownloaded = 100,
        bytesTotal = 100,
        error = null,
        playlistFile = "${episodeId.releaseId.id}/${episodeId.id}_sd/index.m3u8",
        createdAt = createdAt,
        embedLink = embedLink,
    )

    private suspend fun awaitReady(viewModel: PlayerViewModel) {
        withTimeout(3_000) {
            while (shared.dataState.value.let { it.loading || (it.data == null && it.error == null) }) {
                delay(5)
            }
        }
    }

    private suspend fun awaitActions(
        actions: List<PlayerAction>,
        predicate: (List<PlayerAction>) -> Boolean,
    ) {
        withTimeout(3_000) {
            while (!predicate(actions.toList())) {
                delay(5)
            }
        }
    }

    private fun List<PlayerAction>.playEpisodes() = filterIsInstance<PlayerAction.PlayEpisode>()

    private suspend fun awaitFirstPlay(
        viewModel: PlayerViewModel,
        actions: List<PlayerAction>,
    ): PlayerAction.PlayEpisode {
        awaitReady(viewModel)
        awaitActions(actions) { it.playEpisodes().isNotEmpty() }
        return actions.playEpisodes().first()
    }

    @Test
    fun `offline downloaded ani episode plays local file without loading release`() = runBlocking {
        val episodeId = EpisodeId("1", ReleaseId(10289))
        shared.attach(episodeId)
        val localUri = "file:///storage/downloads/10289/1_sd/index.m3u8"
        every { downloadManager.completedLocalUris() } returns mapOf(episodeId to localUri)
        downloadsFlow.value = listOf(offlineRecord(episodeId))

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(episodeId)
        val play = awaitFirstPlay(viewModel, actions)
        assertEquals(episodeId, play.episodeId)
        assertEquals(listOf(localUri), play.episodes.map { it.url })
        assertEquals(0L, play.seek)
        assertFalse(shared.dataState.value.loading)
        assertEquals(1, shared.dataState.value.data?.episodes?.size)
        coVerify(exactly = 0) { releaseInteractor.loadWithFranchises(any()) }
    }

    @Test
    fun `cached release uses local file for downloaded episode and online url for others`() = runBlocking {
        val releaseId = ReleaseId(10289)
        val ep1 = EpisodeId("1", releaseId)
        val ep2 = EpisodeId("2", releaseId)
        shared.attach(ep1)
        val localUri = "file:///storage/downloads/10289/1_sd/index.m3u8"
        every { downloadManager.completedLocalUris() } returns mapOf(ep1 to localUri)

        val first = Episode(ep1, "Серия 1", QualityInfo("https://cdn/1_480.m3u8", null, null), null, null)
        val second = Episode(ep2, "Серия 2", QualityInfo(null, "https://cdn/2_720.m3u8", null), null, null)
        val release = mockk<Release>(relaxed = true)
        every { release.id } returns releaseId
        every { release.names } returns listOf("Тайтл")
        every { release.episodes } returns listOf(first, second)
        every { releaseInteractor.getCachedFull(releaseId) } returns release
        coEvery { releaseInteractor.loadWithFranchises(releaseId) } returns listOf(release)

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(ep1)
        val play = awaitFirstPlay(viewModel, actions)
        // toPlayerRelease разворачивает порядок серий
        assertEquals(listOf(ep2, ep1), play.episodes.map { it.id })
        assertEquals(localUri, play.episodes.first { it.id == ep1 }.url)
        assertEquals("https://cdn/2_720.m3u8", play.episodes.first { it.id == ep2 }.url)
    }

    private fun kodikRequest(): Triple<KodikPlayRequest, EpisodeId, EpisodeId> {
        val releaseId = ReleaseId(-12345)
        val ep1 = EpisodeId("kodik:1", releaseId)
        val ep2 = EpisodeId("kodik:2", releaseId)
        val link1 = "https://kodikplayer.com/seria/1/hash/720p"
        val link2 = "https://kodikplayer.com/seria/2/hash/720p"
        val request = KodikPlayRequest.create(
            embedLink = link1,
            releaseTitle = "Kodik Тайтл",
            episodeTitle = "Серия 1",
            episodeId = ep1,
            playlist = listOf(
                KodikPlayEpisode(ep1, "Серия 1", link1),
                KodikPlayEpisode(ep2, "Серия 2", link2),
            ),
        )
        return Triple(request, ep1, ep2)
    }

    @Test
    fun `kodik offline episode plays local playlist without resolving streams and resumes position`() = runBlocking {
        val (request, ep1, ep2) = kodikRequest()
        shared.attachKodik(request)
        val local1 = "file:///storage/downloads/-12345/kodik_1_sd/index.m3u8"
        every { downloadManager.completedLocalUris() } returns mapOf(ep1 to local1)
        every { playbackStorage.get(ep1) } returns KodikPlaybackPosition(50_000L, 1_000_000L)

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(ep1)
        val play = awaitFirstPlay(viewModel, actions)
        assertEquals(ep1, play.episodeId)
        assertEquals(50_000L, play.seek)
        assertEquals(2, play.episodes.size)
        assertEquals(local1, play.episodes.first { it.id == ep1 }.url)
        assertEquals("https://127.0.0.1/fallback.m3u8", play.episodes.first { it.id == ep2 }.url)
        coVerify(exactly = 0) { kodikRepository.resolveStream(any(), any()) }
    }

    @Test
    fun `kodik finished position resumes from zero and keeps viewed record`() = runBlocking {
        val (request, ep1, _) = kodikRequest()
        shared.attachKodik(request)
        every { downloadManager.completedLocalUris() } returns
            mapOf(ep1 to "file:///storage/downloads/-12345/kodik_1_sd/index.m3u8")
        every { playbackStorage.get(ep1) } returns KodikPlaybackPosition(995_000L, 1_000_000L)

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(ep1)
        val play = awaitFirstPlay(viewModel, actions)
        assertEquals(0L, play.seek)
        // отметку о просмотре досмотренной серии не теряем
        verify(exactly = 0) { playbackStorage.remove(any()) }
    }

    @Test
    fun `kodik episode selection switches to downloaded episode locally`() = runBlocking {
        val (request, ep1, ep2) = kodikRequest()
        shared.attachKodik(request)
        val local1 = "file:///storage/downloads/-12345/kodik_1_sd/index.m3u8"
        val local2 = "file:///storage/downloads/-12345/kodik_2_sd/index.m3u8"
        every { downloadManager.completedLocalUris() } returns mapOf(ep1 to local1, ep2 to local2)

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(ep1)
        awaitFirstPlay(viewModel, actions)

        shared.onEpisodeSelected.set(ep2)
        awaitActions(actions) { it.playEpisodes().size == 2 }

        val second = actions.playEpisodes()[1]
        assertEquals(ep2, second.episodeId)
        assertEquals(local2, second.episodes.first { it.id == ep2 }.url)
        coVerify(exactly = 0) { kodikRepository.resolveStream(any(), any()) }
    }

    @Test
    fun `kodik transition to unresolved episode resolves it online and plays`() = runBlocking {
        val (request, ep1, ep2) = kodikRequest()
        shared.attachKodik(request)
        val link2 = request.episodes.first { it.episodeId == ep2 }.embedLink
        every { downloadManager.completedLocalUris() } returns
            mapOf(ep1 to "file:///storage/downloads/-12345/kodik_1_sd/index.m3u8")
        coEvery { kodikRepository.resolveStream(link2, any()) } returns
            KodikStream(mapOf(720 to "https://cdn.solod/720.m3u8"))

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(ep1)
        awaitFirstPlay(viewModel, actions)

        viewModel.onEpisodeTransition(ep2, 60_000L)
        awaitActions(actions) { it.playEpisodes().size == 2 }
        awaitReady(viewModel)

        val play = actions.playEpisodes()[1]
        assertEquals(ep2, play.episodeId)
        assertEquals("https://cdn.solod/720.m3u8", play.episodes.first { it.id == ep2 }.url)
        coVerify(exactly = 1) { kodikRepository.resolveStream(link2, any()) }
    }

    @Test
    fun `saveEpisodeSeek stores kodik position and marks episode viewed`() = runBlocking {
        val (request, ep1, _) = kodikRequest()
        shared.attachKodik(request)
        val viewModel = createViewModel()

        viewModel.saveEpisodeSeek(ep1, 120_000L, 1_000_000L)
        verify(exactly = 1) {
            playbackStorage.save(ep1, KodikPlaybackPosition(120_000L, 1_000_000L, viewed = true))
        }

        // досмотренная серия: позиция сбрасывается, отметка о просмотре остаётся
        viewModel.saveEpisodeSeek(ep1, 995_000L, 1_000_000L)
        verify(exactly = 1) {
            playbackStorage.save(ep1, KodikPlaybackPosition(0L, 1_000_000L, viewed = true))
        }
        verify(exactly = 0) { playbackStorage.remove(any()) }

        // нулевая позиция не сохраняется
        viewModel.saveEpisodeSeek(ep1, 0L, 1_000_000L)
        verify(exactly = 2) { playbackStorage.save(any(), any()) }

        // историю AniLiberty для Kodik не трогаем
        coVerify(exactly = 0) { releaseInteractor.setAccessSeek(any(), any()) }
    }

    @Test
    fun `offline fallback builds playlist from downloaded episodes when release unavailable`() = runBlocking {
        val releaseId = ReleaseId(10289)
        val ep1 = EpisodeId("1", releaseId)
        val ep2 = EpisodeId("2", releaseId)
        shared.attach(ep1)
        val local1 = "file:///storage/downloads/10289/1_sd/index.m3u8"
        val local2 = "file:///storage/downloads/10289/2_sd/index.m3u8"
        every { downloadManager.completedLocalUris() } returns mapOf(ep1 to local1, ep2 to local2)
        downloadsFlow.value = listOf(
            offlineRecord(ep1, createdAt = 1L),
            offlineRecord(ep2, createdAt = 2L),
        )

        val viewModel = createViewModel()
        val actions = collectActions(viewModel)
        viewModel.initialPlayEpisode(ep1)
        val play = awaitFirstPlay(viewModel, actions)
        assertEquals(listOf(ep1, ep2), play.episodes.map { it.id })
        assertEquals(listOf(local1, local2), play.episodes.map { it.url })
        assertTrue(shared.dataState.value.data?.releases?.single()?.name == "Тайтл")
    }
}
