package ru.radiationx.data.interactors

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.holders.EpisodesCheckerHolder
import ru.radiationx.data.datasource.holders.PreferencesHolder
import ru.radiationx.data.entity.domain.release.Episode
import ru.radiationx.data.entity.domain.release.EpisodeAccess
import ru.radiationx.data.entity.domain.release.QualityInfo
import ru.radiationx.data.entity.domain.release.Release
import ru.radiationx.data.entity.domain.release.RandomRelease
import ru.radiationx.data.entity.domain.types.EpisodeId
import ru.radiationx.data.entity.domain.types.ReleaseCode
import ru.radiationx.data.entity.domain.types.ReleaseId
import ru.radiationx.data.repository.ReleaseRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseInteractorTest {

    private val mainDispatcher = UnconfinedTestDispatcher()
    private val releaseRepository = mockk<ReleaseRepository>(relaxed = true)
    private val checker = mockk<EpisodesCheckerHolder>(relaxed = true)
    private val preferences = mockk<PreferencesHolder>(relaxed = true)
    private lateinit var interactor: ReleaseInteractor

    private val releaseId = ReleaseId(10289)

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        interactor = ReleaseInteractor(releaseRepository, checker, preferences)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun episode(id: String, releaseId: ReleaseId = this.releaseId) = Episode(
        id = EpisodeId(id, releaseId),
        title = "Серия $id",
        qualityInfo = QualityInfo(null, null, null),
        updatedAt = null,
        skips = null,
    )

    private fun release(
        id: ReleaseId = releaseId,
        code: String = "code-$id",
        episodes: List<Episode> = emptyList(),
        franchiseIds: List<ReleaseId> = emptyList(),
    ): Release {
        val mock = mockk<Release>(relaxed = true)
        every { mock.id } returns id
        every { mock.code } returns ReleaseCode(code)
        every { mock.names } returns listOf("Тайтл $id")
        every { mock.episodes } returns episodes
        every { mock.getFranchisesIds() } returns franchiseIds
        return mock
    }

    @Test
    fun `loadRelease by id and code updates full cache and exposes through observe`() = runTest(mainDispatcher) {
        val first = release()
        coEvery { releaseRepository.getRelease(releaseId) } coAnswers { kotlinx.coroutines.delay(1); first }
        val loaded = interactor.loadRelease(releaseId = releaseId)
        assertEquals(first, loaded)
        assertEquals(first, interactor.getCachedFull(releaseId))
        interactor.updateItemsCache(listOf(first))
        assertEquals(first, interactor.observeItem(releaseId).first())
        assertEquals(first, interactor.getFull(releaseId = releaseId))
        assertEquals(first, interactor.getItem(releaseId))

        val code = ReleaseCode("other-code")
        val otherId = ReleaseId(555)
        val second = release(id = otherId, code = "other-code")
        coEvery { releaseRepository.getRelease(code) } coAnswers { kotlinx.coroutines.delay(1); second }
        assertEquals(second, interactor.loadRelease(releaseCode = code))
        assertEquals(second, interactor.getCachedFull(otherId))
        assertEquals(second, interactor.observeFull(releaseCode = code).first())
    }

    @Test
    fun `loadWithFranchises returns root only when no franchises`() = runTest(mainDispatcher) {
        val root = release(episodes = listOf(episode("1")))
        interactor.updateFullCache(root)
        assertEquals(listOf(root), interactor.loadWithFranchises(releaseId))
        coVerify(exactly = 0) { releaseRepository.getFullReleasesById(any()) }
    }

    @Test
    fun `loadWithFranchises loads other releases and keeps franchise order`() = runTest(mainDispatcher) {
        val otherId = ReleaseId(20289)
        val thirdId = ReleaseId(30289)
        val root = release(franchiseIds = listOf(thirdId, releaseId, otherId))
        val other = release(id = otherId)
        val third = release(id = thirdId)
        interactor.updateFullCache(root)
        coEvery { releaseRepository.getFullReleasesById(listOf(thirdId, otherId)) } returns listOf(other, third)

        val result = interactor.loadWithFranchises(releaseId)
        assertEquals(listOf(third, root, other), result)
    }

    @Test
    fun `markAllViewed updates every episode access of cached release`() = runTest(mainDispatcher) {
        val ep1 = episode("1")
        val ep2 = episode("2")
        val root = release(episodes = listOf(ep1, ep2))
        interactor.updateFullCache(root)
        coEvery { checker.getEpisode(ep1.id) } returns EpisodeAccess.createDefault(ep1.id)
        coEvery { checker.getEpisode(ep2.id) } returns EpisodeAccess(ep2.id, 10L, false, 0L)
        val saved = mutableListOf<EpisodeAccess>()
        coEvery { checker.putEpisode(capture(saved)) } returns Unit

        interactor.markAllViewed(releaseId)

        assertEquals(2, saved.size)
        assertTrue(saved.all { it.isViewed })
        assertEquals(setOf(ep1.id, ep2.id), saved.map { it.id }.toSet())
    }

    @Test
    fun `markUnViewed writes default access`() = runTest(mainDispatcher) {
        val epId = EpisodeId("1", releaseId)
        val existing = EpisodeAccess(epId, 500L, true, 123L)
        coEvery { checker.getEpisode(epId) } returns existing
        val savedSlot = slot<EpisodeAccess>()
        coEvery { checker.putEpisode(capture(savedSlot)) } returns Unit

        interactor.markUnViewed(epId)

        assertEquals(EpisodeAccess.createDefault(epId), savedSlot.captured)
    }

    @Test
    fun `setAccessSeek creates or updates access with viewed flag`() = runTest(mainDispatcher) {
        val epId = EpisodeId("1", releaseId)
        coEvery { checker.getEpisode(epId) } returns null
        val savedSlot = slot<EpisodeAccess>()
        coEvery { checker.putEpisode(capture(savedSlot)) } returns Unit

        interactor.setAccessSeek(epId, 777L)
        assertEquals(777L, savedSlot.captured.seek)
        assertTrue(savedSlot.captured.isViewed)
        assertNotNull(savedSlot.captured.lastValidAccess)

        val old = EpisodeAccess(epId, 10L, false, 0L)
        coEvery { checker.getEpisode(epId) } returns old
        interactor.setAccessSeek(epId, 900L)
        assertEquals(900L, savedSlot.captured.seek)
        assertTrue(savedSlot.captured.isViewed)
    }

    @Test
    fun `access getters and observe filter by release id`() = runTest(mainDispatcher) {
        val access1 = EpisodeAccess(EpisodeId("1", releaseId), 5L, true, 1L)
        val access2 = EpisodeAccess(EpisodeId("1", ReleaseId(999)), 7L, false, 2L)
        coEvery { checker.getEpisodes(releaseId) } returns listOf(access1)
        coEvery { checker.getEpisode(access1.id) } returns access1
        every { checker.observeEpisodes() } returns MutableStateFlow(listOf(access1, access2))

        assertEquals(listOf(access1), interactor.getAccesses(releaseId))
        assertEquals(access1, interactor.getAccess(access1.id))
        assertEquals(listOf(access1), interactor.observeAccesses(releaseId).first())
    }

    @Test
    fun `resetAccessHistory and getRandomRelease delegate`() = runTest(mainDispatcher) {
        val random = mockk<RandomRelease>(relaxed = true)
        coEvery { releaseRepository.getRandomRelease() } returns random

        interactor.resetAccessHistory(releaseId)
        assertEquals(random, interactor.getRandomRelease())
        coVerify(exactly = 1) { checker.remove(releaseId) }
        coVerify(exactly = 1) { releaseRepository.getRandomRelease() }
    }

    @Test
    fun `updateItemsCache keeps items from other releases`() = runTest(mainDispatcher) {
        val otherId = ReleaseId(777)
        val first = release(id = otherId)
        val second = release()
        interactor.updateItemsCache(listOf(first))
        interactor.updateItemsCache(listOf(second))

        assertEquals(first, interactor.getItem(otherId))
        assertEquals(second, interactor.getItem(releaseId))
        assertEquals(first, interactor.observeItem(releaseId = otherId).first())
        assertEquals(second, interactor.observeItem(releaseId = releaseId).first())
    }
}
