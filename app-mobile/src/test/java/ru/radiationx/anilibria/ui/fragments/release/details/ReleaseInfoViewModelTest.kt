package ru.radiationx.anilibria.ui.fragments.release.details

import android.content.SharedPreferences
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.anilibria.navigation.AppNavigator
import ru.radiationx.anilibria.navigation.AuthMainRoute
import ru.radiationx.anilibria.navigation.CatalogRoute
import ru.radiationx.anilibria.navigation.DonationDetailRoute
import ru.radiationx.anilibria.navigation.ScheduleRoute
import ru.radiationx.anilibria.navigation.TeamsRoute
import ru.radiationx.anilibria.presentation.common.IErrorHandler
import ru.radiationx.anilibria.presentation.common.ILinkHandler
import ru.radiationx.anilibria.ui.adapters.release.detail.EpisodeControlPlace
import ru.radiationx.anilibria.ui.fragments.downloads.BatchDownloadSheetState
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadOption
import ru.radiationx.anilibria.ui.fragments.downloads.KodikDownloadSheetState
import ru.radiationx.data.datasource.holders.AppPreference
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.downloader.RemoteFileRepository
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.domain.donation.DonationCard
import ru.radiationx.data.entity.domain.donation.DonationInfo
import ru.radiationx.data.entity.domain.kodik.KodikEpisode
import ru.radiationx.data.entity.domain.kodik.KodikRelease
import ru.radiationx.data.entity.domain.kodik.KodikSeason
import ru.radiationx.data.entity.domain.kodik.KodikStream
import ru.radiationx.data.entity.domain.kodik.KodikTokenMissingException
import ru.radiationx.data.entity.domain.kodik.KodikTranslation
import ru.radiationx.data.entity.domain.release.BlockedInfo
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.release.ExternalEpisode
import ru.radiationx.data.entity.domain.release.ExternalPlaylist
import ru.radiationx.data.entity.domain.release.FavoriteInfo
import ru.radiationx.data.entity.domain.release.Members
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.RutubeEpisode
import ru.radiationx.data.entity.domain.release.SourceEpisode
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.interactors.ReleaseInteractor
import ru.radiationx.data.kodik.KodikPlaybackPosition
import ru.radiationx.data.kodik.KodikPlaybackStorage
import ru.radiationx.data.offline.DownloadMetrics
import ru.radiationx.data.offline.OfflineDownload
import ru.radiationx.data.offline.OfflineDownloadManager
import ru.radiationx.data.offline.OfflineDownloadRequest
import ru.radiationx.data.offline.OfflineDownloadStatus
import ru.radiationx.data.repository.AuthRepository
import ru.radiationx.data.repository.DonationRepository
import ru.radiationx.data.repository.FavoriteRepository
import ru.radiationx.data.repository.KodikRepository
import ru.radiationx.shared_app.common.SystemUtils
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseInfoViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val releaseInteractor = mockk<ReleaseInteractor>(relaxed = true)
    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val favoriteRepository = mockk<FavoriteRepository>(relaxed = true)
    private val donationRepository = mockk<DonationRepository>(relaxed = true)
    private val navigator = mockk<AppNavigator>(relaxed = true)
    private val linkHandler = mockk<ILinkHandler>(relaxed = true)
    private val errorHandler = mockk<IErrorHandler>(relaxed = true)
    private val systemUtils = mockk<SystemUtils>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private val commentsNotifier = mockk<ReleaseCommentsNotifier>(relaxed = true)
    private val remoteFileRepository = mockk<RemoteFileRepository>(relaxed = true)
    private val kodikRepository = mockk<KodikRepository>(relaxed = true)
    private val downloadManager = mockk<OfflineDownloadManager>(relaxed = true)
    private val kodikPlaybackStorage = mockk<KodikPlaybackStorage>(relaxed = true)

    private val releaseId = ReleaseId(10289)
    private val releaseCode = ReleaseCode("release-code")

    private lateinit var releaseFlow: MutableStateFlow<Release>
    private lateinit var accessesFlow: MutableStateFlow<List<EpisodeAccess>>
    private lateinit var donationFlow: MutableStateFlow<DonationInfo>
    private lateinit var tokenFlow: MutableStateFlow<String>
    private val downloadsFlow = MutableStateFlow<List<OfflineDownload>>(emptyList())
    private val metricsFlow = MutableStateFlow<Map<EpisodeId, DownloadMetrics>>(emptyMap())
    private val kodikPositionsFlow = MutableStateFlow<Map<String, KodikPlaybackPosition>>(emptyMap())

    private lateinit var episodesReversePref: AppPreference<Boolean>
    private lateinit var releaseRemindPref: AppPreference<Boolean>
    private lateinit var playerQualityPref: AppPreference<PlayerQuality>
    private lateinit var downloadQualityPref: AppPreference<DownloadQualityMode>

    private val enqueued = mutableListOf<OfflineDownloadRequest>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        episodesReversePref = testPreference("episodes_reverse", false)
        releaseRemindPref = testPreference("release_remind", false)
        playerQualityPref = testPreference("player_quality", PlayerQuality.HD)
        downloadQualityPref = testPreference("download_quality", DownloadQualityMode.ASK)

        every { preferences.episodesIsReverse } returns episodesReversePref
        every { preferences.releaseRemind } returns releaseRemindPref
        every { preferences.playerQuality } returns playerQualityPref
        every { preferences.downloadQuality } returns downloadQualityPref

        releaseFlow = MutableStateFlow(sampleRelease())
        accessesFlow = MutableStateFlow(emptyList())
        donationFlow = MutableStateFlow(emptyDonation())
        tokenFlow = MutableStateFlow("token")

        every { releaseInteractor.getItem(any(), any()) } returns null
        every { releaseInteractor.observeFull(any(), any()) } returns releaseFlow
        every { releaseInteractor.observeAccesses(any()) } returns accessesFlow
        every { donationRepository.observerDonationInfo() } returns donationFlow
        every { downloadManager.downloads } returns downloadsFlow
        every { downloadManager.metrics } returns metricsFlow
        every { kodikPlaybackStorage.observe() } returns kodikPositionsFlow
        every { kodikPlaybackStorage.get(any()) } returns null
        every { downloadManager.enqueue(any()) } answers { enqueued += arg<OfflineDownloadRequest>(0) }
        every { kodikRepository.observeToken() } returns tokenFlow
        every { kodikRepository.hasToken() } answers { tokenFlow.value.isNotBlank() }
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun <T> testPreference(key: String, initial: T): AppPreference<T> {
        var stored = initial
        return AppPreference(
            key = key,
            sharedPreferences = mockk<SharedPreferences>(relaxed = true),
            get = { stored },
            set = { _, value -> stored = value },
        )
    }

    private fun emptyDonation() = DonationInfo(
        cardNewDonations = null,
        cardRelease = null,
        detailContent = emptyList(),
        contentDialogs = emptyList(),
        yooMoneyDialog = null,
    )

    private fun episode(
        id: String,
        title: String = "Серия $id",
        sd: String? = "https://cdn/$id/sd.m3u8",
        hd: String? = "https://cdn/$id/hd.m3u8",
        fullHd: String? = null,
    ) = Episode(
        id = EpisodeId(id, releaseId),
        title = title,
        qualityInfo = QualityInfo(urlSd = sd, urlHd = hd, urlFullHd = fullHd),
        updatedAt = null,
        skips = null,
    )

    private fun sourceEpisode(
        id: String,
        sd: String? = "https://src/$id/sd",
        hd: String? = "https://src/$id/hd",
    ) = SourceEpisode(
        id = EpisodeId(id, releaseId),
        title = "Источник $id",
        updatedAt = null,
        qualityInfo = QualityInfo(urlSd = sd, urlHd = hd, urlFullHd = null),
    )

    private fun externalPlaylist(
        tag: String = "sibnet",
        episodes: List<ExternalEpisode> = listOf(
            ExternalEpisode(EpisodeId("ext1", releaseId), "Внешняя 1", "https://ext/1")
        ),
    ) = ExternalPlaylist(
        tag = tag,
        title = "Плеер $tag",
        actionText = "Открыть",
        episodes = episodes,
    )

    private fun rutubeEpisode(id: String = "rt1", url: String = "https://rutube/$id") = RutubeEpisode(
        id = EpisodeId(id, releaseId),
        title = "Rutube $id",
        updatedAt = null,
        rutubeId = id,
        url = url,
    )

    private fun sampleRelease(
        episodes: List<Episode> = listOf(episode("1"), episode("2")),
        sourceEpisodes: List<SourceEpisode> = listOf(sourceEpisode("s1")),
        externalPlaylists: List<ExternalPlaylist> = listOf(externalPlaylist()),
        rutubePlaylist: List<RutubeEpisode> = listOf(rutubeEpisode()),
        showDonateDialog: Boolean = false,
        moonwalkLink: String? = "https://moonwalk/1",
        favoriteInfo: FavoriteInfo = FavoriteInfo(rating = 8, isAdded = false),
        year: String? = "2020",
        names: List<String> = listOf("Тайтл", "Title"),
        members: Members? = null,
        voices: List<String> = emptyList(),
    ) = Release(
        id = releaseId,
        code = releaseCode,
        names = names,
        series = "1",
        poster = "//poster",
        torrentUpdate = 0,
        status = "Выходит",
        statusCode = Release.STATUS_CODE_PROGRESS,
        types = listOf("TV"),
        genres = emptyList(),
        voices = voices,
        members = members,
        year = year,
        season = "Весна",
        days = listOf("1"),
        description = "Описание релиза",
        announce = null,
        favoriteInfo = favoriteInfo,
        link = "https://anilibria/release",
        franchises = emptyList(),
        showDonateDialog = showDonateDialog,
        blockedInfo = BlockedInfo(isBlocked = false, reason = null),
        moonwalkLink = moonwalkLink,
        episodes = episodes,
        sourceEpisodes = sourceEpisodes,
        externalPlaylists = externalPlaylists,
        rutubePlaylist = rutubePlaylist,
        torrents = emptyList(),
    )

    private fun kodikEpisode(
        season: Int? = 1,
        number: String = "1",
        title: String? = null,
        link: String = "https://kodik/ep/$number",
    ) = KodikEpisode(season = season, number = number, title = title, link = link)

    private fun kodikRelease(
        translationId: Int? = 10,
        translationTitle: String? = "AniDUB",
        episodes: List<KodikEpisode> = emptyList(),
        link: String = "https://kodik/player",
        seasons: List<KodikSeason> = emptyList(),
    ) = KodikRelease(
        id = "serial-1",
        type = "anime-serial",
        link = link,
        title = "Kodik Тайтл",
        titleOrig = "Orig",
        otherTitle = null,
        year = 2020,
        translation = translationId?.let { KodikTranslation(it, translationTitle.orEmpty(), "voice") },
        quality = "720p",
        shikimoriId = null,
        kinopoiskId = null,
        imdbId = null,
        episodesCount = episodes.size,
        lastSeason = null,
        lastEpisode = null,
        poster = null,
        description = null,
        genres = emptyList(),
        rating = null,
        ageRating = null,
        kind = null,
        status = null,
        studios = emptyList(),
        seasons = seasons,
        episodes = episodes,
    )

    private fun createViewModel(
        release: Release = sampleRelease(),
        extra: ReleaseExtra = ReleaseExtra(id = release.id, code = release.code, release = release),
    ): ReleaseInfoViewModel {
        releaseFlow = MutableStateFlow(release)
        every { releaseInteractor.observeFull(any(), any()) } returns releaseFlow
        return ReleaseInfoViewModel(
            argExtra = extra,
            releaseInteractor = releaseInteractor,
            authRepository = authRepository,
            favoriteRepository = favoriteRepository,
            donationRepository = donationRepository,
            navigator = navigator,
            linkHandler = linkHandler,
            errorHandler = errorHandler,
            systemUtils = systemUtils,
            appPreferences = preferences,
            commentsNotifier = commentsNotifier,
            remoteFileRepository = remoteFileRepository,
            kodikRepository = kodikRepository,
            offlineDownloadManager = downloadManager,
            kodikPlaybackStorage = kodikPlaybackStorage,
        )
    }

    private fun ReleaseInfoViewModel.tab(tag: String): EpisodesTabState =
        requireNotNull(state.value.data).episodesTabs.first { it.tag == tag }

    private fun ReleaseInfoViewModel.tabs(): List<EpisodesTabState> =
        requireNotNull(state.value.data).episodesTabs

    private fun downloadRecord(
        episodeId: EpisodeId,
        status: OfflineDownloadStatus = OfflineDownloadStatus.DOWNLOADING,
        playlistFile: String? = "${episodeId.releaseId.id}/${episodeId.id}_sd/index.m3u8",
    ) = OfflineDownload(
        episodeId = episodeId,
        releaseId = episodeId.releaseId,
        releaseTitle = "Тайтл",
        releasePoster = null,
        episodeTitle = "Серия",
        quality = PlayerQuality.SD,
        sourceUrl = "https://cdn/x.m3u8",
        status = status,
        progress = 50,
        bytesDownloaded = 10,
        bytesTotal = 100,
        error = null,
        playlistFile = playlistFile,
        createdAt = 1L,
    )

    // --- initial state & Kodik tabs ---

    @Test
    fun `init maps release, episodes, downloads, donation and preferences`() = runTest(dispatcher) {
        episodesReversePref.value = true
        releaseRemindPref.value = true
        val release = sampleRelease(
            episodes = listOf(episode("1"), episode("2", sd = null, hd = "https://cdn/2/hd.m3u8"))
        )
        every { releaseInteractor.observeFull(any(), any()) } returns releaseFlow.also {
            releaseFlow.value = release
        }
        val access = EpisodeAccess(release.episodes[0].id, 65_000L, true, 200L)
        accessesFlow.value = listOf(access)
        val record = downloadRecord(release.episodes[1].id, OfflineDownloadStatus.DOWNLOADING)
        downloadsFlow.value = listOf(record)
        metricsFlow.value = mapOf(record.episodeId to DownloadMetrics(1_000L, 30L))
        donationFlow.value = emptyDonation().copy(
            cardRelease = DonationCard("Сбор", "Подзаголовок")
        )

        val viewModel = createViewModel(release)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.modifiers.detailLoading)
        assertTrue(state.modifiers.episodesReversed)
        assertEquals("Если серии всё ещё нет в плеере, воспользуйтесь торрентом или веб-плеером", state.remindText)
        assertNotNull(state.donationCardState)
        assertEquals("Сбор", state.donationCardState?.title)
        assertEquals("donate", state.donationCardState?.tag)
        assertFalse(state.donationCardState?.canClose ?: true)

        val data = requireNotNull(state.data)
        assertEquals(releaseId, data.id)
        assertEquals("Тайтл", data.info.titleRus)
        assertEquals("Title", data.info.titleEng)
        assertEquals("Описание релиза", data.info.description)
        assertEquals(listOf(java.util.Calendar.MONDAY), data.info.days)
        assertTrue(data.info.isOngoing)
        assertEquals("8", data.info.favorite.rating)
        assertNull(data.blockedInfo)

        val control = requireNotNull(data.episodesControl)
        assertTrue(control.hasEpisodes)
        assertTrue(control.hasWeb)
        assertTrue(control.hasViewed)
        assertEquals("Продолжить c 1 серии", control.continueTitle)

        val online = viewModel.tab("online")
        assertEquals(2, online.episodes.size)
        val first = online.episodes[0]
        assertTrue(first.isViewed)
        assertEquals("Остановлена на 01:05", first.subtitle)
        assertTrue(first.hasSd)
        assertNull(first.download)
        val second = online.episodes[1]
        assertFalse(second.hasSd)
        assertTrue(second.hasHd)
        assertEquals(OfflineDownloadStatus.DOWNLOADING, second.download?.status)
        assertEquals(50, second.download?.progress)

        assertEquals(1, state.downloadSummary?.activeCount)
        assertEquals(50, state.downloadSummary?.percent)
        assertNotNull(viewModel.tab("source"))
        assertNotNull(viewModel.tab("rutube"))
        assertNotNull(viewModel.tab("sibnet"))
    }

    @Test
    fun `init uses cached release when extra has no release payload`() = runTest(dispatcher) {
        val cached = sampleRelease(names = listOf("Из кэша", "Cached"))
        every { releaseInteractor.getItem(releaseId, releaseCode) } returns cached
        releaseFlow = MutableStateFlow(cached)
        every { releaseInteractor.observeFull(releaseId, releaseCode) } returns releaseFlow

        val viewModel = createViewModel(
            release = cached,
            extra = ReleaseExtra(id = releaseId, code = releaseCode, release = null)
        )
        advanceUntilIdle()

        verify { releaseInteractor.getItem(releaseId, releaseCode) }
        assertEquals("Из кэша", viewModel.state.value.data?.info?.titleRus)
        assertFalse(viewModel.state.value.modifiers.detailLoading)
    }

    @Test
    fun `release flow updates update mapped state`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals("Тайтл", viewModel.state.value.data?.info?.titleRus)

        releaseFlow.value = sampleRelease(names = listOf("Новое имя", "New")).copy(
            favoriteInfo = FavoriteInfo(9, true)
        )
        advanceUntilIdle()

        assertEquals("Новое имя", viewModel.state.value.data?.info?.titleRus)
        assertEquals("9", viewModel.state.value.data?.info?.favorite?.rating)
        assertTrue(requireNotNull(viewModel.state.value.data?.info?.favorite).isAdded)
    }

    @Test
    fun `kodik translations build sorted tabs, links and fallback titles`() = runTest(dispatcher) {
        val seasons = listOf(
            KodikSeason(1, null, null, emptyList()),
            KodikSeason(2, null, null, emptyList()),
        )
        val first = kodikRelease(
            translationId = 10,
            translationTitle = "AniDUB",
            seasons = seasons,
            episodes = listOf(
                kodikEpisode(season = 2, number = "10", title = " ", link = "https://k/2-10"),
                kodikEpisode(season = 1, number = "2", title = null, link = "https://k/1-2"),
                kodikEpisode(season = 1, number = "1", title = "Первая", link = "https://k/1-1"),
                kodikEpisode(season = null, number = "3", title = "Бонус", link = "https://k/bonus"),
            ),
        )
        val second = kodikRelease(
            translationId = 0,
            translationTitle = " ",
            episodes = emptyList(),
            link = "https://k/single",
        )
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(first, second)

        val release = sampleRelease(names = listOf("Тайтл", "Title"), year = "2020")
        val viewModel = createViewModel(release)
        advanceUntilIdle()

        coVerify {
            kodikRepository.findTranslations(releaseId.id, listOf("Тайтл", "Title"), 2020)
        }

        val tabs = viewModel.tabs()
        val firstTab = tabs.first { it.tag == "kodik_10" }
        assertEquals("AniDUB", firstTab.title)
        assertEquals(
            listOf("kodik_10:null:3", "kodik_10:1:1", "kodik_10:1:2", "kodik_10:2:10"),
            firstTab.episodes.map { it.id.id }
        )
        assertEquals(
            listOf("Бонус", "Первая", "Сезон 1 • Серия 2", "Сезон 2 • Серия 10"),
            firstTab.episodes.map { it.title }
        )
        assertTrue(firstTab.episodes.all { it.type == ReleaseEpisodeItemType.KODIK })
        assertTrue(firstTab.episodes.all { it.hasActionUrl })

        val fallbackTab = tabs.first { it.tag == "kodik_fallback_1" }
        assertEquals("Озвучка", fallbackTab.title)
        val single = fallbackTab.episodes.single()
        assertEquals("kodik_fallback_1:single", single.id.id)
        assertEquals("Смотреть", single.title)
    }

    @Test
    fun `kodik episode click emits playlist of its translation`() = runTest(dispatcher) {
        val translations = listOf(
            kodikRelease(
                translationId = 10,
                translationTitle = "AniDUB",
                episodes = listOf(
                    kodikEpisode(season = 1, number = "2", link = "https://k/2"),
                    kodikEpisode(season = 1, number = "1", link = "https://k/1"),
                ),
            ),
            kodikRelease(
                translationId = 20,
                translationTitle = "Другая",
                episodes = listOf(kodikEpisode(season = 1, number = "1", link = "https://k/other")),
            ),
        )
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns translations
        val viewModel = createViewModel()
        advanceUntilIdle()

        val tab = viewModel.tab("kodik_10")
        val target = tab.episodes.first { it.id.id == "kodik_10:1:2" }
        val events = mutableListOf<ru.radiationx.data.entity.domain.kodik.KodikPlayRequest>()
        backgroundScope.launch(dispatcher) { viewModel.kodikPlayAction.collect { events += it } }

        viewModel.onEpisodeClick(target, null)

        val request = events.single()
        assertEquals(target.id, request.episodeId)
        assertEquals("https://k/2", request.embedLink)
        assertEquals("Тайтл", request.releaseTitle)
        assertEquals("Серия 2", request.episodeTitle)
        assertEquals(listOf("kodik_10:1:1", "kodik_10:1:2"), request.episodes.map { it.episodeId.id })
        assertEquals(listOf("https://k/1", "https://k/2"), request.episodes.map { it.embedLink })
    }

    @Test
    fun `kodik click with unknown link does nothing`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        val events = mutableListOf<ru.radiationx.data.entity.domain.kodik.KodikPlayRequest>()
        backgroundScope.launch(dispatcher) { viewModel.kodikPlayAction.collect { events += it } }

        viewModel.onEpisodeClick(
            ReleaseEpisodeItemState(
                id = EpisodeId("missing", releaseId),
                title = "Нет",
                subtitle = null,
                updatedAt = null,
                isViewed = false,
                hasUpdate = false,
                hasSd = false,
                hasHd = false,
                hasFullHd = false,
                type = ReleaseEpisodeItemType.KODIK,
                tag = "kodik_10",
                actionTitle = "Смотреть",
                actionColorRes = null,
                actionIconRes = null,
                hasActionUrl = true,
            ),
            null,
        )

        assertTrue(events.isEmpty())
    }

    @Test
    fun `kodik tabs reset when token is cleared and reload when token is set`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = "https://k/1")))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(1, viewModel.tabs().count { it.tag.startsWith("kodik_") })

        tokenFlow.value = ""
        advanceUntilIdle()
        assertEquals(0, viewModel.tabs().count { it.tag.startsWith("kodik_") })

        tokenFlow.value = "new-token"
        advanceUntilIdle()
        assertEquals(1, viewModel.tabs().count { it.tag.startsWith("kodik_") })
        coVerify(exactly = 2) { kodikRepository.findTranslations(any(), any(), any()) }
    }

    @Test
    fun `kodik loading skipped without token and reloads only once per release`() = runTest(dispatcher) {
        tokenFlow.value = ""
        val viewModel = createViewModel()
        advanceUntilIdle()
        coVerify(exactly = 0) { kodikRepository.findTranslations(any(), any(), any()) }

        tokenFlow.value = "token"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = "https://k/1")))
        )
        advanceUntilIdle()
        coVerify(exactly = 1) { kodikRepository.findTranslations(any(), any(), any()) }

        releaseFlow.value = sampleRelease(names = listOf("Тайтл обновлённый", "Title"))
        advanceUntilIdle()
        coVerify(exactly = 1) { kodikRepository.findTranslations(any(), any(), any()) }
    }

    @Test
    fun `kodik translation load failure does not break release screen`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } throws IOException("offline")
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(0, viewModel.tabs().count { it.tag.startsWith("kodik_") })
        assertNotNull(viewModel.state.value.data)
        assertEquals("Тайтл", viewModel.state.value.data?.info?.titleRus)
        assertFalse(viewModel.state.value.modifiers.detailLoading)
    }

    // --- episodes & actions ---

    @Test
    fun `online episode click emits play event and play all plays last episode`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        val online = viewModel.tab("online").episodes
        val events = mutableListOf<ActionPlayEpisode>()
        backgroundScope.launch(dispatcher) { viewModel.playEpisodeAction.collect { events += it } }

        viewModel.onEpisodeClick(online.first(), null)
        assertEquals(online.first().id, events.single().id)

        events.clear()
        viewModel.onPlayAllClick(EpisodeControlPlace.TOP)
        assertEquals(online.last().id, events.single().id)
    }

    @Test
    fun `continue click plays episode with latest access`() = runTest(dispatcher) {
        val release = sampleRelease()
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        coEvery { releaseInteractor.getAccesses(releaseId) } returns listOf(
            EpisodeAccess(release.episodes[0].id, 0L, false, 100L),
            EpisodeAccess(release.episodes[1].id, 0L, false, 500L),
        )
        val events = mutableListOf<ActionPlayEpisode>()
        backgroundScope.launch(dispatcher) { viewModel.playEpisodeAction.collect { events += it } }

        viewModel.onClickContinue(EpisodeControlPlace.BOTTOM)

        assertEquals(release.episodes[1].id, events.single().id)
    }

    @Test
    fun `source episode click downloads via external link or emits donate action`() = runTest(dispatcher) {
        val release = sampleRelease(showDonateDialog = false)
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        playerQualityPref.value = PlayerQuality.HD

        val source = viewModel.tab("source").episodes.single()
        viewModel.onEpisodeClick(source, null)
        verify { systemUtils.externalLink("https://src/s1/hd") }

        viewModel.onEpisodeClick(source, PlayerQuality.SD)
        verify { systemUtils.externalLink("https://src/s1/sd") }

        val donateEvents = mutableListOf<String>()
        backgroundScope.launch(dispatcher) { viewModel.showFileDonateAction.collect { donateEvents += it } }
        releaseFlow.value = sampleRelease(showDonateDialog = true)
        advanceUntilIdle()
        val donateSource = viewModel.tab("source").episodes.single()
        viewModel.onEpisodeClick(donateSource, PlayerQuality.SD)
        assertEquals(listOf("https://src/s1/sd"), donateEvents)
        // внешняя ссылка не должна открываться при диалоге доната
        verify(exactly = 1) { systemUtils.externalLink("https://src/s1/sd") }
    }

    @Test
    fun `external, rutube and web clicks emit expected events`() = runTest(dispatcher) {
        val release = sampleRelease(
            externalPlaylists = listOf(
                externalPlaylist(
                    episodes = listOf(
                        ExternalEpisode(EpisodeId("ext1", releaseId), "Есть ссылка", "https://ext/1"),
                        ExternalEpisode(EpisodeId("ext2", releaseId), "Вторая", "https://ext/2"),
                    )
                ),
                externalPlaylist(
                    tag = "broken",
                    episodes = listOf(
                        ExternalEpisode(EpisodeId("ext3", releaseId), "Без ссылки", null),
                    ),
                ),
            ),
            rutubePlaylist = listOf(rutubeEpisode("rt1", "https://rutube/rt1")),
        )
        val viewModel = createViewModel(release)
        advanceUntilIdle()

        val webEvents = mutableListOf<ActionPlayWeb>()
        backgroundScope.launch(dispatcher) { viewModel.playWebAction.collect { webEvents += it } }

        // вкладка с серией без ссылки отфильтрована маппером
        assertTrue(viewModel.tabs().none { it.tag == "broken" })

        val external = viewModel.tab("sibnet").episodes
        viewModel.onEpisodeClick(external[0], null)
        verify { systemUtils.externalLink("https://ext/1") }

        viewModel.onEpisodeClick(external[1], null)
        verify { systemUtils.externalLink("https://ext/2") }

        val rutube = viewModel.tab("rutube").episodes.single()
        viewModel.onEpisodeClick(rutube, null)
        assertEquals(ActionPlayWeb("https://rutube/rt1", releaseCode.code), webEvents.single())

        webEvents.clear()
        viewModel.onClickWatchWeb()
        assertEquals(ActionPlayWeb("https://moonwalk/1", releaseCode.code), webEvents.single())
    }

    @Test
    fun `click watch web does nothing without moonwalk link`() = runTest(dispatcher) {
        val viewModel = createViewModel(sampleRelease(moonwalkLink = null))
        advanceUntilIdle()
        val events = mutableListOf<ActionPlayWeb>()
        backgroundScope.launch(dispatcher) { viewModel.playWebAction.collect { events += it } }

        viewModel.onClickWatchWeb()

        assertTrue(events.isEmpty())
    }

    @Test
    fun `long click emits context episode only for online episodes`() = runTest(dispatcher) {
        val release = sampleRelease()
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        val events = mutableListOf<Episode>()
        backgroundScope.launch(dispatcher) { viewModel.showContextEpisodeAction.collect { events += it } }

        val online = viewModel.tab("online").episodes.first()
        viewModel.onLongClickEpisode(online)
        assertEquals(release.episodes.first(), events.single())

        events.clear()
        val source = viewModel.tab("source").episodes.single()
        viewModel.onLongClickEpisode(source)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `history actions delegate to release interactor`() = runTest(dispatcher) {
        val release = sampleRelease()
        val viewModel = createViewModel(release)
        advanceUntilIdle()

        viewModel.markEpisodeUnviewed(release.episodes[0])
        coVerify { releaseInteractor.markUnViewed(release.episodes[0].id) }

        viewModel.onResetEpisodesHistoryClick()
        advanceUntilIdle()
        coVerify { releaseInteractor.resetAccessHistory(releaseId) }

        viewModel.onCheckAllEpisodesHistoryClick()
        advanceUntilIdle()
        coVerify { releaseInteractor.markAllViewed(releaseId) }
    }

    @Test
    fun `favorite click requires auth and emits unauth action`() = runTest(dispatcher) {
        val release = sampleRelease(favoriteInfo = FavoriteInfo(8, isAdded = false))
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        coEvery { authRepository.getAuthState() } returns AuthState.NO_AUTH
        val events = mutableListOf<Unit>()
        backgroundScope.launch(dispatcher) { viewModel.showUnauthAction.collect { events += it } }

        viewModel.onClickFav()
        advanceUntilIdle()

        assertEquals(1, events.size)
        coVerify(exactly = 0) { favoriteRepository.addFavorite(any()) }
        assertFalse(viewModel.state.value.modifiers.favoriteRefreshing)
    }

    @Test
    fun `favorite click adds and removes favorite and updates cache`() = runTest(dispatcher) {
        val release = sampleRelease(favoriteInfo = FavoriteInfo(8, isAdded = false))
        val added = release.copy(favoriteInfo = FavoriteInfo(9, isAdded = true))
        coEvery { authRepository.getAuthState() } returns AuthState.AUTH
        coEvery { favoriteRepository.addFavorite(releaseId) } returns added
        val viewModel = createViewModel(release)
        advanceUntilIdle()

        viewModel.onClickFav()
        advanceUntilIdle()

        coVerify { favoriteRepository.addFavorite(releaseId) }
        verify { releaseInteractor.updateFullCache(added) }
        assertFalse(viewModel.state.value.modifiers.favoriteRefreshing)

        val removed = release.copy(favoriteInfo = FavoriteInfo(8, isAdded = false))
        coEvery { favoriteRepository.deleteFavorite(releaseId) } returns removed
        releaseFlow.value = added
        advanceUntilIdle()
        viewModel.onClickFav()
        advanceUntilIdle()

        coVerify { favoriteRepository.deleteFavorite(releaseId) }
        verify { releaseInteractor.updateFullCache(removed) }
        assertFalse(viewModel.state.value.modifiers.favoriteRefreshing)
    }

    @Test
    fun `favorite click failure reports error and resets refreshing`() = runTest(dispatcher) {
        val release = sampleRelease(favoriteInfo = FavoriteInfo(8, isAdded = false))
        coEvery { authRepository.getAuthState() } returns AuthState.AUTH
        val error = IOException("network")
        coEvery { favoriteRepository.addFavorite(releaseId) } throws error
        val viewModel = createViewModel(release)
        advanceUntilIdle()

        viewModel.onClickFav()
        advanceUntilIdle()

        verify { errorHandler.handle(error) }
        assertFalse(viewModel.state.value.modifiers.favoriteRefreshing)
    }

    @Test
    fun `link handling uses handler first then external fallback`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        every { linkHandler.handle("https://handled", navigator, true) } returns true
        viewModel.onClickLink("https://handled")
        verify(exactly = 0) { systemUtils.externalLink("https://handled") }

        every { linkHandler.handle("https://external", navigator, true) } returns false
        viewModel.onClickLink("https://external")
        verify { systemUtils.externalLink("https://external") }
    }

    @Test
    fun `navigation, comments, search and donate actions`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onClickDonate()
        verify { navigator.navigate(DonationDetailRoute) }

        viewModel.onDialogDonateClick()
        verify(exactly = 2) { navigator.navigate(DonationDetailRoute) }

        viewModel.onDialogPatreonClick()
        verify { systemUtils.externalLink("https://www.patreon.com/anilibria") }

        viewModel.onScheduleClick(4)
        verify { navigator.navigate(ScheduleRoute(4)) }

        viewModel.openAuth()
        verify { navigator.navigate(AuthMainRoute) }

        viewModel.openSearch(ReleaseInfoState.TAG_GENRE, "Экшен")
        verify { navigator.navigate(CatalogRoute("Экшен")) }

        viewModel.openSearch(ReleaseInfoState.TAG_VOICE, "AniDUB")
        verify { navigator.navigate(TeamsRoute("AniDUB")) }

        viewModel.onCommentsClick()
        verify { commentsNotifier.requireOpen() }

        viewModel.onClickEpisodesMenu()
        assertFalse(viewModel.state.value.modifiers.descriptionExpanded)
        viewModel.onDescriptionExpandClick()
        assertTrue(viewModel.state.value.modifiers.descriptionExpanded)
        viewModel.onDescriptionExpandClick()
        assertFalse(viewModel.state.value.modifiers.descriptionExpanded)

        viewModel.onRemindCloseClick()
        assertFalse(releaseRemindPref.value)

        viewModel.onDownloadLinkSelected("https://file")
        verify { systemUtils.externalLink("https://file") }
    }

    @Test
    fun `download link selected emits donate action when release requires donation`() = runTest(dispatcher) {
        val viewModel = createViewModel(sampleRelease(showDonateDialog = true))
        advanceUntilIdle()
        val events = mutableListOf<String>()
        backgroundScope.launch(dispatcher) { viewModel.showFileDonateAction.collect { events += it } }

        viewModel.onDownloadLinkSelected("https://file")

        assertEquals(listOf("https://file"), events)
        verify(exactly = 0) { systemUtils.externalLink("https://file") }
    }

    @Test
    fun `episodes menu event is emitted only with loaded release`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        val events = mutableListOf<Unit>()
        backgroundScope.launch(dispatcher) { viewModel.showEpisodesMenuAction.collect { events += it } }

        viewModel.onClickEpisodesMenu()

        assertEquals(1, events.size)
    }

    // --- Kodik single download ---

    @Test
    fun `kodik download ASK resolves sheet options and enqueues selected stream`() = runTest(dispatcher) {
        val link = "https://k/1"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = link)))
        )
        coEvery { kodikRepository.resolveStream(link, any()) } coAnswers {
            delay(100)
            KodikStream(
                mapOf(360 to "https://cdn/360", 720 to "https://cdn/720", 1080 to "https://cdn/1080")
            )
        }
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        viewModel.onKodikDownloadClick(item)
        assertTrue(viewModel.kodikDownloadSheet.value?.loading == true)
        assertEquals(item.id, viewModel.kodikDownloadSheet.value?.episodeId)
        assertEquals(link, viewModel.kodikDownloadSheet.value?.embedLink)

        advanceUntilIdle()
        val sheet = requireNotNull(viewModel.kodikDownloadSheet.value)
        assertFalse(sheet.loading)
        assertNull(sheet.error)
        assertEquals(listOf(360, 720, 1080), sheet.options.map { it.qualityValue })
        assertEquals(listOf(PlayerQuality.SD, PlayerQuality.HD, PlayerQuality.FULLHD), sheet.options.map { it.quality })
        assertEquals(listOf("360p", "720p", "1080p"), sheet.options.map { it.label })

        viewModel.onKodikDownloadSelect(sheet.options[1])
        assertNull(viewModel.kodikDownloadSheet.value)

        val request = enqueued.single()
        assertEquals(item.id, request.episodeId)
        assertEquals(releaseId, request.releaseId)
        assertEquals("Тайтл", request.releaseTitle)
        assertEquals("//poster", request.releasePoster)
        assertEquals("Серия 1", request.episodeTitle)
        assertEquals(PlayerQuality.HD, request.quality)
        assertEquals("https://cdn/720", request.sourceUrl)
        assertEquals(link, request.embedLink)
        assertEquals("720p", request.qualityLabel)
    }

    @Test
    fun `kodik download dismiss closes sheet and select without sheet is ignored`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onKodikDownloadSelect(KodikDownloadOption(720, PlayerQuality.HD, "720p", "https://cdn/720"))
        assertTrue(enqueued.isEmpty())

        viewModel.kodikDownloadSheet.value = KodikDownloadSheetState(
            episodeId = null,
            embedLink = "https://k/1",
            episodeTitle = "Серия 1",
        )
        viewModel.onKodikDownloadSelect(KodikDownloadOption(720, PlayerQuality.HD, "720p", "https://cdn/720"))
        assertTrue(enqueued.isEmpty())

        viewModel.kodikDownloadSheet.value = KodikDownloadSheetState(
            episodeId = EpisodeId("kodik_10:1:1", releaseId),
            embedLink = "https://k/1",
            episodeTitle = "Серия 1",
        )
        viewModel.onKodikDownloadDismiss()
        assertNull(viewModel.kodikDownloadSheet.value)
    }

    @Test
    fun `kodik download sheet maps failure, empty stream and ignores second click while loading`() = runTest(dispatcher) {
        val link = "https://k/1"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(
                episodes = listOf(
                    kodikEpisode(number = "1", link = link),
                    kodikEpisode(number = "2", link = "https://k/2"),
                )
            )
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val first = viewModel.tab("kodik_10").episodes.first { it.id.id.endsWith(":1") }
        val second = viewModel.tab("kodik_10").episodes.first { it.id.id.endsWith(":2") }

        // ошибка сети
        coEvery { kodikRepository.resolveStream(link, any()) } throws IOException("offline")
        viewModel.onKodikDownloadClick(first)
        advanceUntilIdle()
        assertEquals("Нет соединения с сервером Kodik", viewModel.kodikDownloadSheet.value?.error)
        assertFalse(viewModel.kodikDownloadSheet.value?.loading ?: true)
        assertTrue(enqueued.isEmpty())

        // пустой поток
        viewModel.onKodikDownloadDismiss()
        coEvery { kodikRepository.resolveStream(link, any()) } returns KodikStream(emptyMap())
        viewModel.onKodikDownloadClick(first)
        advanceUntilIdle()
        assertEquals("Kodik не вернул доступные потоки", viewModel.kodikDownloadSheet.value?.error)
        assertTrue(viewModel.kodikDownloadSheet.value?.options.isNullOrEmpty())

        // повторный клик другой серии во время загрузки игнорируется
        viewModel.onKodikDownloadDismiss()
        coEvery { kodikRepository.resolveStream(link, any()) } coAnswers {
            delay(1_000)
            KodikStream(mapOf(720 to "https://cdn/720"))
        }
        coEvery { kodikRepository.resolveStream("https://k/2", any()) } returns
            KodikStream(mapOf(480 to "https://cdn/480"))
        viewModel.onKodikDownloadClick(first)
        assertTrue(viewModel.kodikDownloadSheet.value?.loading == true)
        viewModel.onKodikDownloadClick(second)
        assertEquals(first.id, viewModel.kodikDownloadSheet.value?.episodeId)
        advanceUntilIdle()
        // два предыдущих сценария + текущий in-flight запрос
        coVerify(exactly = 3) { kodikRepository.resolveStream(link, any()) }
        coVerify(exactly = 0) { kodikRepository.resolveStream("https://k/2", any()) }
    }

    @Test
    fun `kodik download with fixed quality resolves and enqueues without sheet`() = runTest(dispatcher) {
        downloadQualityPref.value = DownloadQualityMode.HD
        val link = "https://k/1"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = link)))
        )
        coEvery { kodikRepository.resolveStream(link, any()) } returns KodikStream(
            mapOf(360 to "https://cdn/360", 720 to "https://cdn/720")
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        viewModel.onKodikDownloadClick(item)
        advanceUntilIdle()

        assertNull(viewModel.kodikDownloadSheet.value)
        val request = enqueued.single()
        assertEquals(item.id, request.episodeId)
        assertEquals(PlayerQuality.HD, request.quality)
        assertEquals("https://cdn/720", request.sourceUrl)
        assertEquals(link, request.embedLink)
        assertEquals("720p", request.qualityLabel)
        // озвучка берётся из названия Kodik-вкладки
        assertEquals("AniDUB", request.voiceTitle)
    }

    @Test
    fun `kodik quick download shows sheet error on failure or missing token`() = runTest(dispatcher) {
        downloadQualityPref.value = DownloadQualityMode.SD
        val link = "https://k/1"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = link)))
        )
        coEvery { kodikRepository.resolveStream(link, any()) } throws KodikTokenMissingException()
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        viewModel.onKodikDownloadClick(item)
        advanceUntilIdle()

        assertEquals("Не задан API-токен Kodik. Укажите его в настройках.", viewModel.kodikDownloadSheet.value?.error)
        assertEquals(item.id, viewModel.kodikDownloadSheet.value?.episodeId)
        assertTrue(enqueued.isEmpty())

        viewModel.onKodikDownloadDismiss()
        coEvery { kodikRepository.resolveStream(link, any()) } returns KodikStream(emptyMap())
        viewModel.onKodikDownloadClick(item)
        advanceUntilIdle()
        assertEquals("Kodik не вернул доступные потоки", viewModel.kodikDownloadSheet.value?.error)
        assertTrue(enqueued.isEmpty())
    }

    @Test
    fun `kodik quick download skips active existing download and missing link`() = runTest(dispatcher) {
        downloadQualityPref.value = DownloadQualityMode.HD
        val link = "https://k/1"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = link)))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()
        downloadsFlow.value = listOf(downloadRecord(item.id, OfflineDownloadStatus.DOWNLOADING))

        viewModel.onKodikDownloadClick(item)
        advanceUntilIdle()
        coVerify(exactly = 0) { kodikRepository.resolveStream(link, any()) }
        assertTrue(enqueued.isEmpty())

        viewModel.onKodikDownloadClick(item.copy(id = EpisodeId("unknown", releaseId)))
        assertNull(viewModel.kodikDownloadSheet.value)
        coVerify(exactly = 0) { kodikRepository.resolveStream(link, any()) }
    }

    @Test
    fun `kodik quick download does not duplicate in-flight request and allows retry after completion`() = runTest(dispatcher) {
        downloadQualityPref.value = DownloadQualityMode.HD
        val link = "https://k/1"
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = link)))
        )
        coEvery { kodikRepository.resolveStream(link, any()) } coAnswers {
            delay(100)
            KodikStream(mapOf(720 to "https://cdn/720"))
        }
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        viewModel.onKodikDownloadClick(item)
        viewModel.onKodikDownloadClick(item)
        advanceUntilIdle()
        coVerify(exactly = 1) { kodikRepository.resolveStream(link, any()) }
        assertEquals(1, enqueued.size)

        // после завершения Job удалён из карты — повторный клик снова резолвит
        viewModel.onKodikDownloadClick(item)
        advanceUntilIdle()
        coVerify(exactly = 2) { kodikRepository.resolveStream(link, any()) }
        assertEquals(2, enqueued.size)
    }

    // --- batch downloads ---

    @Test
    fun `batch download with fixed quality enqueues kodik and online skipping existing`() = runTest(dispatcher) {
        downloadQualityPref.value = DownloadQualityMode.HD
        val release = sampleRelease(
            episodes = listOf(
                episode("1", sd = "https://cdn/1/sd.m3u8", hd = "https://cdn/1/hd.m3u8"),
                episode("2", sd = "https://cdn/2/sd.m3u8", hd = null),
                episode("3", sd = null, hd = null, fullHd = null),
            ),
        )
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(
                episodes = listOf(
                    kodikEpisode(number = "1", link = "https://k/1"),
                    kodikEpisode(number = "2", link = "https://k/2"),
                )
            )
        )
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        val online = viewModel.tab("online").episodes
        val kodik = viewModel.tab("kodik_10").episodes
        // вторая онлайн-серия уже скачана, вторая Kodik-серия качается
        downloadsFlow.value = listOf(
            downloadRecord(online[1].id, OfflineDownloadStatus.COMPLETED),
            downloadRecord(kodik[1].id, OfflineDownloadStatus.DOWNLOADING),
        )
        advanceUntilIdle()

        viewModel.onBatchDownloadClick(online + kodik + viewModel.tab("source").episodes)

        assertNull(viewModel.batchDownloadSheet.value)
        assertEquals(2, enqueued.size)

        val onlineRequest = enqueued.first { it.episodeId == online[0].id }
        assertEquals(PlayerQuality.HD, onlineRequest.quality)
        assertEquals("https://cdn/1/hd.m3u8", onlineRequest.sourceUrl)
        assertEquals("Серия 1", onlineRequest.episodeTitle)
        assertNull(onlineRequest.embedLink)
        // у тестового релиза нет участников — озвучка не заполняется
        assertNull(onlineRequest.voiceTitle)

        val kodikRequest = enqueued.first { it.episodeId == kodik[0].id }
        assertEquals(PlayerQuality.HD, kodikRequest.quality)
        assertEquals("", kodikRequest.sourceUrl)
        assertEquals("https://k/1", kodikRequest.embedLink)
        assertEquals("Серия 1", kodikRequest.episodeTitle)
        assertEquals("AniDUB", kodikRequest.voiceTitle)
    }

    @Test
    fun `batch download ASK opens sheet with union qualities and enqueues on select`() = runTest(dispatcher) {
        val release = sampleRelease(
            episodes = listOf(
                episode("1", sd = "https://cdn/1/sd.m3u8", hd = null),
                episode("2", sd = null, hd = "https://cdn/2/hd.m3u8", fullHd = "https://cdn/2/fhd.m3u8"),
            ),
        )
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        val online = viewModel.tab("online").episodes

        viewModel.onBatchDownloadClick(online)

        val sheet = requireNotNull(viewModel.batchDownloadSheet.value)
        assertEquals(2, sheet.episodesCount)
        assertEquals(listOf(PlayerQuality.SD, PlayerQuality.HD, PlayerQuality.FULLHD), sheet.options)
        assertEquals("Для серий без выбранного качества возьмётся ближайшее доступное", sheet.note)
        assertTrue(enqueued.isEmpty())

        viewModel.onBatchDownloadSelect(PlayerQuality.SD)

        assertNull(viewModel.batchDownloadSheet.value)
        assertEquals(2, enqueued.size)
        val first = enqueued.first { it.episodeId == online[0].id }
        assertEquals(PlayerQuality.SD, first.quality)
        assertEquals("https://cdn/1/sd.m3u8", first.sourceUrl)
        // у второй серии нет SD — берётся ближайшее HD
        val second = enqueued.first { it.episodeId == online[1].id }
        assertEquals(PlayerQuality.HD, second.quality)
        assertEquals("https://cdn/2/hd.m3u8", second.sourceUrl)
    }

    @Test
    fun `batch download ASK with kodik uses all qualities and note`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(
                episodes = listOf(
                    kodikEpisode(number = "1", link = "https://k/1"),
                    kodikEpisode(number = "2", link = " "),
                )
            )
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val kodik = viewModel.tab("kodik_10").episodes

        viewModel.onBatchDownloadClick(kodik)

        val sheet = requireNotNull(viewModel.batchDownloadSheet.value)
        assertEquals(2, sheet.episodesCount)
        assertEquals(PlayerQuality.entries, sheet.options)
        assertEquals("Для Kodik будет выбрано ближайшее доступное качество потока", sheet.note)

        viewModel.onBatchDownloadSelect(PlayerQuality.FULLHD)

        val request = enqueued.single()
        assertEquals(kodik[0].id, request.episodeId)
        assertEquals(PlayerQuality.FULLHD, request.quality)
        assertEquals("", request.sourceUrl)
        assertEquals("https://k/1", request.embedLink)
        // серия с пустой ссылкой пропущена
        assertTrue(enqueued.none { it.episodeId == kodik[1].id })
    }

    @Test
    fun `batch download dismiss clears pending episodes and invalid selections are ignored`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            sampleRelease(episodes = listOf(episode("1", sd = "https://cdn/1/sd.m3u8")))
        )
        advanceUntilIdle()
        val online = viewModel.tab("online").episodes

        viewModel.onBatchDownloadClick(online)
        assertNotNull(viewModel.batchDownloadSheet.value)
        viewModel.onBatchDownloadDismiss()
        assertNull(viewModel.batchDownloadSheet.value)
        viewModel.onBatchDownloadSelect(PlayerQuality.SD)
        assertTrue(enqueued.isEmpty())

        // только не-скачиваемые типы — шит не открывается
        viewModel.onBatchDownloadClick(viewModel.tab("source").episodes)
        assertNull(viewModel.batchDownloadSheet.value)

        // онлайн-серия без доступных качеств — опций нет, шит не открывается
        val release = sampleRelease(episodes = listOf(episode("1", sd = null, hd = null, fullHd = null)))
        val noStreamsVm = createViewModel(release)
        advanceUntilIdle()
        val noStreams = noStreamsVm.tab("online").episodes
        assertEquals(1, noStreams.size)
        noStreamsVm.onBatchDownloadClick(noStreams)
        assertNull(noStreamsVm.batchDownloadSheet.value)
        assertTrue(enqueued.isEmpty())
    }

    // --- online downloads ---

    @Test
    fun `online download quick click enqueues preferred quality or ignores when ask`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            sampleRelease(episodes = listOf(episode("1", sd = "https://cdn/1/sd.m3u8", hd = "https://cdn/1/hd.m3u8")))
        )
        advanceUntilIdle()
        val item = viewModel.tab("online").episodes.single()

        viewModel.onEpisodeDownloadQuickClick(item)
        assertTrue(enqueued.isEmpty())

        downloadQualityPref.value = DownloadQualityMode.HD
        viewModel.onEpisodeDownloadQuickClick(item)
        val request = enqueued.single()
        assertEquals(item.id, request.episodeId)
        assertEquals(PlayerQuality.HD, request.quality)
        assertEquals("https://cdn/1/hd.m3u8", request.sourceUrl)
        assertEquals("Серия 1", request.episodeTitle)
        assertNull(request.embedLink)
    }

    @Test
    fun `online download stores release voice title`() = runTest(dispatcher) {
        downloadQualityPref.value = DownloadQualityMode.ASK
        val release = sampleRelease(
            episodes = listOf(episode("1", sd = "https://cdn/1/sd.m3u8")),
            voices = listOf("AniBaza"),
        )
        val viewModel = createViewModel(release)
        advanceUntilIdle()

        viewModel.onEpisodeDownloadClick(viewModel.tab("online").episodes.single(), PlayerQuality.SD)
        assertEquals("AniBaza", enqueued.single().voiceTitle)
    }

    @Test
    fun `release voice title prefers members voicing and falls back to legacy voices`() {
        val withMembers = sampleRelease(
            members = Members(
                timing = emptyList(),
                voicing = listOf("AniLibria", "AniDUB", "AniLibria"),
                editing = emptyList(),
                decorating = emptyList(),
                translating = emptyList(),
            ),
        )
        assertEquals("AniLibria, AniDUB", withMembers.voiceTitle())
        assertEquals("AniBaza", sampleRelease(voices = listOf("AniBaza")).voiceTitle())
        assertNull(sampleRelease().voiceTitle())
    }

    @Test
    fun `episode download click validates episode and quality availability`() = runTest(dispatcher) {
        val release = sampleRelease(episodes = listOf(episode("1", sd = "https://cdn/1/sd.m3u8", hd = null)))
        val viewModel = createViewModel(release)
        advanceUntilIdle()
        val item = viewModel.tab("online").episodes.single()

        viewModel.onEpisodeDownloadClick(item, PlayerQuality.SD)
        assertEquals("https://cdn/1/sd.m3u8", enqueued.single().sourceUrl)

        enqueued.clear()
        viewModel.onEpisodeDownloadClick(item, PlayerQuality.HD)
        // HD недоступен — QualityInfo откатывается к SD
        assertEquals("https://cdn/1/sd.m3u8", enqueued.single().sourceUrl)

        enqueued.clear()
        viewModel.onEpisodeDownloadClick(item.copy(id = EpisodeId("missing", releaseId)), PlayerQuality.SD)
        assertTrue(enqueued.isEmpty())
    }

    @Test
    fun `episode download controls delegate resume cancel remove`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("online").episodes.first()

        viewModel.onEpisodeDownloadResume(item)
        verify { downloadManager.resume(item.id) }

        viewModel.onEpisodeDownloadCancel(item)
        verify { downloadManager.cancel(item.id) }

        viewModel.onEpisodeDownloadRemove(item)
        verify { downloadManager.remove(item.id) }
    }

    @Test
    fun `donation flow updates card state`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertNull(viewModel.state.value.donationCardState)

        donationFlow.value = emptyDonation().copy(cardRelease = DonationCard("Сбор", "Текст"))
        advanceUntilIdle()

        assertEquals("Сбор", viewModel.state.value.donationCardState?.title)
        assertEquals("Текст", viewModel.state.value.donationCardState?.subtitle)

        donationFlow.value = emptyDonation()
        advanceUntilIdle()
        assertNull(viewModel.state.value.donationCardState)
    }

    @Test
    fun `actions do nothing when release is not loaded`() = runTest(dispatcher) {
        val extra = ReleaseExtra(id = releaseId, code = releaseCode, release = null)
        every { releaseInteractor.observeFull(any(), any()) } returns emptyFlow()
        val viewModel = ReleaseInfoViewModel(
            argExtra = extra,
            releaseInteractor = releaseInteractor,
            authRepository = authRepository,
            favoriteRepository = favoriteRepository,
            donationRepository = donationRepository,
            navigator = navigator,
            linkHandler = linkHandler,
            errorHandler = errorHandler,
            systemUtils = systemUtils,
            appPreferences = preferences,
            commentsNotifier = commentsNotifier,
            remoteFileRepository = remoteFileRepository,
            kodikRepository = kodikRepository,
            offlineDownloadManager = downloadManager,
            kodikPlaybackStorage = kodikPlaybackStorage,
        )
        advanceUntilIdle()

        val onlineItem = ReleaseEpisodeItemState(
            id = EpisodeId("1", releaseId),
            title = "Серия 1",
            subtitle = null,
            updatedAt = null,
            isViewed = false,
            hasUpdate = false,
            hasSd = true,
            hasHd = false,
            hasFullHd = false,
            type = ReleaseEpisodeItemType.ONLINE,
            tag = "online",
            actionTitle = null,
            actionColorRes = null,
            actionIconRes = null,
            hasActionUrl = true,
        )
        viewModel.onEpisodeClick(onlineItem, null)
        viewModel.onEpisodeDownloadQuickClick(onlineItem)
        viewModel.onEpisodeDownloadClick(onlineItem, PlayerQuality.SD)
        viewModel.onBatchDownloadClick(listOf(onlineItem))
        viewModel.onClickLink("https://link")
        viewModel.onClickFav()
        viewModel.onPlayAllClick(EpisodeControlPlace.TOP)
        viewModel.onClickContinue(EpisodeControlPlace.TOP)
        viewModel.onCheckAllEpisodesHistoryClick()
        viewModel.onClickWatchWeb()
        viewModel.onClickEpisodesMenu()
        viewModel.markEpisodeUnviewed(sampleRelease().episodes.first())
        advanceUntilIdle()

        // шит может открыться, но без загруженного релиза выбор ничего не ставит в очередь
        viewModel.onBatchDownloadSelect(PlayerQuality.SD)
        advanceUntilIdle()
        assertTrue(enqueued.isEmpty())
        assertNull(viewModel.state.value.data)
        assertNull(viewModel.kodikDownloadSheet.value)
        verify(exactly = 0) { navigator.navigate(any()) }
        verify(exactly = 0) { systemUtils.externalLink(any()) }
        verify(exactly = 0) { commentsNotifier.requireOpen() }
    }

    // --- отметки о просмотре Kodik-серий ---

    @Test
    fun `kodik episodes show viewed mark and stopped position from playback storage`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = "https://k/1")))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()

        val item = viewModel.tab("kodik_10").episodes.single()
        assertFalse(item.isViewed)
        assertNull(item.subtitle)

        kodikPositionsFlow.value = mapOf(
            item.id.id to KodikPlaybackPosition(
                positionMs = 65_000L,
                durationMs = 1_440_000L,
                viewed = true,
            )
        )
        advanceUntilIdle()

        val updated = viewModel.tab("kodik_10").episodes.single()
        assertTrue(updated.isViewed)
        assertEquals("Остановлена на 01:05", updated.subtitle)
    }

    @Test
    fun `kodik viewed episode without position shows mark without subtitle`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = "https://k/1")))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        kodikPositionsFlow.value = mapOf(
            item.id.id to KodikPlaybackPosition(positionMs = 0L, durationMs = 1_440_000L, viewed = true)
        )
        advanceUntilIdle()

        val updated = viewModel.tab("kodik_10").episodes.single()
        assertTrue(updated.isViewed)
        assertNull(updated.subtitle)
    }

    @Test
    fun `long click on kodik episode emits kodik context and unmark clears storage`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = "https://k/1")))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        val events = mutableListOf<EpisodeId>()
        backgroundScope.launch(dispatcher) {
            viewModel.showContextKodikEpisodeAction.collect { events += it }
        }
        viewModel.onLongClickEpisode(item)
        assertEquals(item.id, events.single())

        viewModel.markKodikEpisodeUnviewed(item.id)
        verify { kodikPlaybackStorage.remove(item.id) }
    }

    @Test
    fun `history actions also mark and reset kodik episodes`() = runTest(dispatcher) {
        coEvery { kodikRepository.findTranslations(any(), any(), any()) } returns listOf(
            kodikRelease(episodes = listOf(kodikEpisode(number = "1", link = "https://k/1")))
        )
        val viewModel = createViewModel()
        advanceUntilIdle()
        val item = viewModel.tab("kodik_10").episodes.single()

        viewModel.onCheckAllEpisodesHistoryClick()
        advanceUntilIdle()
        verify {
            kodikPlaybackStorage.save(
                item.id,
                KodikPlaybackPosition(positionMs = 0L, durationMs = 0L, viewed = true),
            )
        }

        viewModel.onResetEpisodesHistoryClick()
        advanceUntilIdle()
        verify { kodikPlaybackStorage.remove(item.id) }
    }
}
