package ru.radiationx.data.repository

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.datasource.holders.AuthHolder
import ru.radiationx.data.datasource.holders.CookieHolder
import ru.radiationx.data.datasource.holders.SocialAuthHolder
import ru.radiationx.data.datasource.holders.UserHolder
import ru.radiationx.data.datasource.remote.address.ApiConfig
import ru.radiationx.data.datasource.remote.api.AuthApi
import ru.radiationx.data.entity.common.AuthState
import ru.radiationx.data.entity.domain.auth.OtpInfo
import ru.radiationx.data.entity.domain.auth.SocialAuth
import ru.radiationx.data.entity.domain.other.ProfileItem
import ru.radiationx.data.entity.response.auth.OtpInfoResponse
import ru.radiationx.data.entity.response.auth.SocialAuthResponse
import ru.radiationx.data.entity.response.other.ProfileResponse
import java.io.IOException
import java.util.Date

class AuthRepositoryTest {

    private val authApi = mockk<AuthApi>(relaxed = true)
    private val userHolder = mockk<UserHolder>(relaxed = true)
    private val authHolder = mockk<AuthHolder>(relaxed = true)
    private val socialAuthHolder = mockk<SocialAuthHolder>(relaxed = true)
    private val apiConfig = mockk<ApiConfig>(relaxed = true)
    private val cookieHolder = mockk<CookieHolder>(relaxed = true)

    private val cookiesFlow = MutableStateFlow<Map<String, Cookie>>(emptyMap())
    private val skippedFlow = MutableStateFlow(false)
    private val userFlow = MutableStateFlow<ProfileItem?>(null)
    private val socialFlow = MutableStateFlow<List<SocialAuth>>(emptyList())

    private val authCookie = Cookie.Builder()
        .name(CookieHolder.PHPSESSID)
        .value("session")
        .domain("aniliberty.top")
        .build()

    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        every { apiConfig.baseImagesUrl } returns "https://img"
        every { cookieHolder.observeCookies() } returns cookiesFlow
        every { authHolder.observeAuthSkipped() } returns skippedFlow
        every { userHolder.observeUser() } returns userFlow
        every { socialAuthHolder.observe() } returns socialFlow
        repository = AuthRepository(
            authApi = authApi,
            userHolder = userHolder,
            authHolder = authHolder,
            socialAuthHolder = socialAuthHolder,
            apiConfig = apiConfig,
            cookieHolder = cookieHolder,
        )
    }

    @Test
    fun `observeAuthState computes state from cookie and skipped flag`() = runBlocking {
        assertEquals(AuthState.NO_AUTH, repository.observeAuthState().first())

        cookiesFlow.value = mapOf(CookieHolder.PHPSESSID to authCookie)
        assertEquals(AuthState.AUTH, repository.observeAuthState().first())

        // кука приоритетнее флага пропуска
        skippedFlow.value = true
        assertEquals(AuthState.AUTH, repository.observeAuthState().first())

        cookiesFlow.value = emptyMap()
        assertEquals(AuthState.AUTH_SKIPPED, repository.observeAuthState().first())

        skippedFlow.value = false
        assertEquals(AuthState.NO_AUTH, repository.observeAuthState().first())
    }

    @Test
    fun `getAuthState reads cookie holder and skipped flag`() = runBlocking {
        coEvery { authHolder.getAuthSkipped() } returns false
        coEvery { cookieHolder.getCookies() } returns emptyMap()
        assertEquals(AuthState.NO_AUTH, repository.getAuthState())

        coEvery { authHolder.getAuthSkipped() } returns true
        assertEquals(AuthState.AUTH_SKIPPED, repository.getAuthState())

        coEvery { cookieHolder.getCookies() } returns mapOf(CookieHolder.PHPSESSID to authCookie)
        assertEquals(AuthState.AUTH, repository.getAuthState())
    }

    @Test
    fun `observeUser emits profile only when authenticated`() = runBlocking {
        val profile = ProfileItem(1, "Nick", "//avatar")
        userFlow.value = profile
        assertEquals(null, repository.observeUser().first())

        skippedFlow.value = true
        assertEquals(null, repository.observeUser().first())

        cookiesFlow.value = mapOf(CookieHolder.PHPSESSID to authCookie)
        assertEquals(profile, repository.observeUser().first())

        cookiesFlow.value = emptyMap()
        assertEquals(null, repository.observeUser().first())
    }

    @Test
    fun `getUser returns profile only when authenticated`() = runBlocking {
        val profile = ProfileItem(2, "User", "//avatar/2")
        coEvery { userHolder.getUser() } returns profile
        coEvery { cookieHolder.getCookies() } returns mapOf(CookieHolder.PHPSESSID to authCookie)
        coEvery { authHolder.getAuthSkipped() } returns false
        assertEquals(profile, repository.getUser())

        coEvery { cookieHolder.getCookies() } returns emptyMap()
        assertNull("NO_AUTH", repository.getUser())

        coEvery { authHolder.getAuthSkipped() } returns true
        assertNull("AUTH_SKIPPED", repository.getUser())
    }

    @Test
    fun `setAuthSkipped delegates to auth holder`() = runBlocking {
        repository.setAuthSkipped(true)
        coVerify { authHolder.setAuthSkipped(true) }
    }

    @Test
    fun `loadUser maps response, appends image base and saves user`() = runBlocking {
        val response = ProfileResponse(id = 5, nick = "Nick", avatarUrl = "/avatar.png")
        coEvery { authApi.loadUser() } returns response

        val user = repository.loadUser()

        val expected = ProfileItem(5, "Nick", "https://img/avatar.png")
        assertEquals(expected, user)
        coVerify { userHolder.saveUser(expected) }
    }

    @Test
    fun `getOtpInfo maps response and acceptOtp delegates`() = runBlocking {
        coEvery { authHolder.getDeviceId() } returns "device-1"
        coEvery { authApi.loadOtpInfo("device-1") } returns OtpInfoResponse(
            code = "1234",
            description = "Код подтверждения",
            expiredAt = 1_700_000_000,
            remainingTime = 300,
        )

        val info = repository.getOtpInfo()
        assertEquals(
            OtpInfo(
                code = "1234",
                description = "Код подтверждения",
                expiresAt = Date(1_700_000_000_000L),
                remainingTime = 300_000L,
            ),
            info
        )
        coVerify { authApi.loadOtpInfo("device-1") }

        repository.acceptOtp("1234")
        coVerify { authApi.acceptOtp("1234") }
    }

    @Test
    fun `sign in methods map response and save user`() = runBlocking {
        coEvery { authHolder.getDeviceId() } returns "device-2"
        val otpResponse = ProfileResponse(10, "OtpUser", null)
        coEvery { authApi.signInOtp("7777", "device-2") } returns otpResponse
        val otpUser = repository.signInOtp("7777")
        assertEquals(ProfileItem(10, "OtpUser", null), otpUser)
        coVerify { userHolder.saveUser(otpUser) }

        val passwordResponse = ProfileResponse(11, "PassUser", "/a.png")
        coEvery { authApi.signIn("login", "password", "2fa") } returns passwordResponse
        val passwordUser = repository.signIn("login", "password", "2fa")
        assertEquals(ProfileItem(11, "PassUser", "https://img/a.png"), passwordUser)
        coVerify { userHolder.saveUser(passwordUser) }
    }

    @Test
    fun `signOut removes auth cookie and user even when api call fails`() = runBlocking {
        coEvery { authApi.signOut() } throws IOException("offline")

        repository.signOut()

        coVerify { authApi.signOut() }
        coVerify { cookieHolder.removeAuthCookie() }
        coVerify { userHolder.delete() }
    }

    @Test
    fun `social auth load, observe and lookup use holder`(): Unit = runBlocking {
        val vk = SocialAuth(
            key = "vk",
            title = "VK",
            socialUrl = "https://vk.com",
            resultPattern = "result",
            errorUrlPattern = "error",
        )
        val response = SocialAuthResponse(
            key = "vk",
            title = "VK",
            socialUrl = "https://vk.com",
            resultPattern = "result",
            errorUrlPattern = "error",
        )
        coEvery { authApi.loadSocialAuth() } returns listOf(response)

        val loaded = repository.loadSocialAuth()
        assertEquals(listOf(vk), loaded)
        coVerify { socialAuthHolder.save(listOf(vk)) }

        socialFlow.value = listOf(vk)
        assertEquals(listOf(vk), repository.observeSocialAuth().first())

        coEvery { socialAuthHolder.get() } returns listOf(vk)
        assertEquals(vk, repository.getSocialAuth("vk"))
        assertThrows(NoSuchElementException::class.java) {
            runBlocking { repository.getSocialAuth("missing") }
        }
    }
}
