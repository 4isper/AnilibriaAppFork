package ru.radiationx.data.interactors

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.remote.Api
import com.stealthcopter.networktools.ping.PingResult
import java.net.InetAddress
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.address.ApiConfigChanger
import ru.radiationx.data.datasource.remote.address.ApiConfigData
import ru.radiationx.data.datasource.storage.ApiConfigStorage
import ru.radiationx.data.entity.response.config.ApiConfigAddressResponse
import ru.radiationx.data.entity.response.config.ApiConfigProxyResponse
import ru.radiationx.data.entity.response.config.ApiConfigResponse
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
    private lateinit var storage: ApiConfigStorage

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        configurationRepository = mockk(relaxed = true)
        createInteractor(config = null)
    }

    private fun createInteractor(config: ApiConfigResponse?) {
        storage = mockk<ApiConfigStorage>(relaxed = true)
        coEvery { storage.getActive() } returns null
        coEvery { storage.get() } returns config
        apiConfig = ApiConfig(
            configChanger = mockk<ApiConfigChanger>(relaxed = true),
            apiConfigStorage = storage,
        )
        interactor = ConfiguringInteractor(apiConfig, configurationRepository, networkStatus)
    }

    private fun configWithProxies(proxyIps: List<String>): ApiConfigResponse = ApiConfigResponse(
        addresses = listOf(
            ApiConfigAddressResponse(
                tag = "api1",
                name = "Api1",
                desc = null,
                widgetsSite = "https://site",
                site = "https://site",
                baseImages = "https://img",
                base = "https://base",
                api = "https://api",
                ips = listOf("10.0.0.1"),
                proxies = proxyIps.mapIndexed { index, ip ->
                    ApiConfigProxyResponse(
                        tag = "proxy-$index",
                        name = "Proxy $index",
                        desc = null,
                        ip = ip,
                        port = 8080 + index,
                        user = null,
                        password = null,
                    )
                },
            )
        )
    )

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

    @Test
    fun `checkProxies picks best proxy address and finishes config`() = runTest(testDispatcher) {
        online = true
        createInteractor(configWithProxies(listOf("1.1.1.1", "2.2.2.2")))
        val address = apiConfig.getAddresses().single()
        coEvery { configurationRepository.getConfiguration() } returns ApiConfigData(listOf(address))
        coEvery { configurationRepository.checkAvailable(any()) } returns false
        val slowPing = PingResult(InetAddress.getLoopbackAddress()).apply { timeTaken = 300f }
        val fastPing = PingResult(InetAddress.getLoopbackAddress()).apply { timeTaken = 20f }
        coEvery { configurationRepository.getPingHost("1.1.1.1") } returns slowPing
        coEvery { configurationRepository.getPingHost("2.2.2.2") } returns fastPing

        interactor.initCheck()
        advanceUntilIdle()

        assertFalse(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.status.contains("Доступнные прокси: 2"))
        assertTrue(state.status.contains("proxy-1"))
        assertEquals(20f, address.proxies.first { it.ip == "2.2.2.2" }.ping)
        coVerify { storage.setActive("api1") }
    }

    @Test
    fun `checkProxies without proxies shows error and keeps needConfig`() = runTest(testDispatcher) {
        online = true
        createInteractor(configWithProxies(emptyList()))
        coEvery { configurationRepository.getConfiguration() } returns
            ApiConfigData(listOf(apiConfig.getAddresses().single()))
        coEvery { configurationRepository.checkAvailable(any()) } returns false

        interactor.initCheck()
        advanceUntilIdle()

        assertTrue(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.status.contains("Ошибка проверки доступности прокси-серверов"))
        assertTrue(state.needRefresh)
    }

    @Test
    fun `checkProxies with all failed pings reports no available proxies`() = runTest(testDispatcher) {
        online = true
        createInteractor(configWithProxies(listOf("1.1.1.1")))
        coEvery { configurationRepository.getConfiguration() } returns
            ApiConfigData(listOf(apiConfig.getAddresses().single()))
        coEvery { configurationRepository.checkAvailable(any()) } returns false
        val failedPing = PingResult(InetAddress.getLoopbackAddress()).apply { error = "timeout" }
        coEvery { configurationRepository.getPingHost("1.1.1.1") } returns failedPing

        interactor.initCheck()
        advanceUntilIdle()

        assertTrue(apiConfig.needConfig)
        val state = interactor.observeScreenState().first()
        assertTrue(state.status.contains("Не найдены доступные прокси"))
        assertTrue(state.needRefresh)
    }
}
