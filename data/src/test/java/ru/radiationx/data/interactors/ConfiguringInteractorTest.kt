package ru.radiationx.data.interactors

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.remote.Api
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.address.ApiConfigChanger
import ru.radiationx.data.datasource.remote.address.ApiConfigData
import ru.radiationx.data.datasource.storage.ApiConfigStorage
import ru.radiationx.data.repository.ConfigurationRepository
import ru.radiationx.data.system.NetworkStatus
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ConfiguringInteractorTest {

    private val testDispatcher = StandardTestDispatcher()

    private var online: Boolean = true
    private val networkStatus = object : NetworkStatus {
        override fun isOnline(): Boolean = online
    }

    private lateinit var apiConfig: ApiConfig
    private lateinit var configurationRepository: ConfigurationRepository
    private lateinit var interactor: ConfiguringInteractor

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val storage = mockk<ApiConfigStorage>(relaxed = true)
        coEvery { storage.getActive() } returns null
        coEvery { storage.get() } returns null
        apiConfig = ApiConfig(
            configChanger = mockk<ApiConfigChanger>(relaxed = true),
            apiConfigStorage = storage,
        )
        configurationRepository = mockk(relaxed = true)
        interactor = ConfiguringInteractor(apiConfig, configurationRepository, networkStatus)
    }

    @After
    fun tearDown() {
        interactor.finishCheck()
        Dispatchers.resetMain()
    }

    @Test
    fun `offline initCheck skips configuration without network calls`() = runTest(testDispatcher) {
        online = false
        interactor.initCheck()
        advanceUntilIdle()

        assertFalse(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.status.contains("Нет сети"))
        assertFalse(state.needRefresh)
        coVerify(exactly = 0) { configurationRepository.getConfiguration() }
    }

    @Test
    fun `network loss during config load auto-skips instead of error`() = runTest(testDispatcher) {
        online = true
        coEvery { configurationRepository.getConfiguration() } throws IOException("no network")

        interactor.initCheck()
        // сеть пропала после старта загрузки конфигурации
        online = false
        advanceUntilIdle()

        assertFalse(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.status.contains("Нет сети"))
        assertFalse(state.needRefresh)
    }

    @Test
    fun `online config failure keeps retry error and does not skip`() = runTest(testDispatcher) {
        online = true
        coEvery { configurationRepository.getConfiguration() } throws IOException("boom")

        interactor.initCheck()
        advanceUntilIdle()

        assertTrue(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.needRefresh)
        assertTrue(state.status.contains("Ошибка загрузки списка адресов"))
    }

    @Test
    fun `network loss during availability check auto-skips`() = runTest(testDispatcher) {
        online = true
        coEvery { configurationRepository.getConfiguration() } returns
            ApiConfigData(listOf(Api.DEFAULT_ADDRESS))
        coEvery { configurationRepository.checkAvailable(any()) } coAnswers {
            online = false
            false
        }

        interactor.initCheck()
        advanceUntilIdle()

        assertFalse(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.status.contains("Нет сети"))
        assertFalse(state.needRefresh)
    }

    @Test
    fun `repeatCheck offline also skips`() = runTest(testDispatcher) {
        online = false
        interactor.repeatCheck()
        advanceUntilIdle()

        assertFalse(apiConfig.needConfig)
        coVerify(exactly = 0) { configurationRepository.getConfiguration() }
    }
}
