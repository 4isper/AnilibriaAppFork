package ru.radiationx.data.datasource.address

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.datasource.remote.Api
import ru.radiationx.data.datasource.remote.address.ApiAddress
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.address.ApiConfigChanger
import ru.radiationx.data.datasource.remote.address.ApiConfigData
import ru.radiationx.data.datasource.remote.address.ApiProxy
import ru.radiationx.data.datasource.storage.ApiConfigStorage
import ru.radiationx.data.entity.response.config.ApiConfigAddressResponse
import ru.radiationx.data.entity.response.config.ApiConfigProxyResponse
import ru.radiationx.data.entity.response.config.ApiConfigResponse

class ApiConfigTest {

    private fun configResponse(): ApiConfigResponse = ApiConfigResponse(
        addresses = listOf(
            ApiConfigAddressResponse(
                tag = "api2",
                name = "Api2",
                desc = "desc",
                widgetsSite = "https://widgets",
                site = "https://site",
                baseImages = "https://images",
                base = "https://base",
                api = "https://api2",
                ips = listOf("10.0.0.2"),
                proxies = listOf(
                    ApiConfigProxyResponse(
                        tag = "proxy",
                        name = "Proxy",
                        desc = null,
                        ip = "5.5.5.5",
                        port = 8000,
                        user = null,
                        password = null,
                    )
                ),
            )
        )
    )

    private suspend fun createConfig(storedActive: String? = "api2"): Pair<ApiConfig, ApiConfigStorage> {
        val storage = mockk<ApiConfigStorage>(relaxed = true)
        coEvery { storage.getActive() } returns storedActive
        coEvery { storage.get() } returns configResponse()
        val changer = mockk<ApiConfigChanger>(relaxed = true)
        return ApiConfig(changer, storage) to storage
    }

    @Test
    fun `exposes stored active address fields and possible ips`() = runTest {
        val (config, _) = createConfig()
        assertEquals("api2", config.tag)
        assertEquals("Api2", config.name)
        assertEquals("desc", config.desc)
        assertEquals("https://widgets", config.widgetsSiteUrl)
        assertEquals("https://site", config.siteUrl)
        assertEquals("https://images", config.baseImagesUrl)
        assertEquals("https://base", config.baseUrl)
        assertEquals("https://api2", config.apiUrl)
        assertEquals(listOf("10.0.0.2"), config.ips)
        assertEquals(listOf("5.5.5.5"), config.proxies.map { it.ip })
        assertEquals(listOf("10.0.0.2", "5.5.5.5"), config.getPossibleIps())
    }

    @Test
    fun `unknown active tag falls back to built-in default address`() = runTest {
        val (config, _) = createConfig(storedActive = "unknown")
        assertEquals(Api.DEFAULT_ADDRESS.tag, config.tag)
        assertEquals(Api.DEFAULT_ADDRESS.api, config.apiUrl)
    }

    @Test
    fun `updateActiveAddress saves tag and notifies config changer`() = runTest {
        val changer = mockk<ApiConfigChanger>(relaxed = true)
        val storage = mockk<ApiConfigStorage>(relaxed = true)
        coEvery { storage.getActive() } returns "api2"
        coEvery { storage.get() } returns configResponse()
        val config = ApiConfig(changer, storage)
        config.updateActiveAddress(config.getAddresses().single())

        coVerify { storage.setActive("api2") }
        coVerify { changer.onChange() }
        assertEquals("api2", config.tag)
    }

    @Test
    fun `updateNeedConfig updates state and emits observation`() = runTest {
        val (config, _) = createConfig()
        assertTrue(config.needConfig)
        val observed = mutableListOf<Boolean>()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val job = launch(dispatcher) { config.observeNeedConfig().collect { observed += it } }
        config.updateNeedConfig(false)
        job.cancel()
        assertFalse(config.needConfig)
        assertEquals(listOf(false), observed)
    }

    @Test
    fun `setConfig updates addresses and applies saved proxy pings`() = runTest {
        val (config, _) = createConfig()
        val proxy = ApiProxy("proxy", "Proxy", null, "5.5.5.5", 8000, null, null)
        config.setProxyPing(proxy, 42f)
        assertEquals(42f, proxy.ping)
        config.setConfig(
            ApiConfigData(
                listOf(
                    ApiAddress(
                        tag = "api2",
                        name = "Api2",
                        desc = null,
                        widgetsSite = "",
                        site = "",
                        baseImages = "",
                        base = "https://base",
                        api = "https://api2",
                        ips = listOf("10.0.0.2"),
                        proxies = listOf(proxy.copy(ping = 0f)),
                    )
                )
            )
        )
        assertEquals(42f, config.getAddresses().single().proxies.single().ping)
    }
}
