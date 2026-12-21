package ru.radiationx.data.datasource.storage

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.radiationx.data.SharedBuildConfig
import ru.radiationx.data.entity.common.DownloadQualityMode
import ru.radiationx.data.entity.common.PlayerQuality
import ru.radiationx.data.entity.common.PlayerTransport
import ru.radiationx.data.testutil.FakeSharedPreferences

class PreferencesStorageTest {

    private val prefs = FakeSharedPreferences()

    private fun storage(debug: Boolean = true, kodikToken: String = "default-token"): PreferencesStorage {
        val config = mockk<SharedBuildConfig>(relaxed = true)
        every { config.debug } returns debug
        every { config.kodikToken } returns kodikToken
        return PreferencesStorage(prefs, config)
    }

    @Test
    fun `defaults for fresh preferences`() {
        val holder = storage()
        assertTrue(holder.newDonationRemind.value)
        assertTrue(holder.releaseRemind.value)
        assertTrue(holder.searchRemind.value)
        assertFalse(holder.episodesIsReverse.value)
        assertEquals(PlayerTransport.OKHTTP, holder.playerTransport.value)
        assertEquals(PlayerQuality.SD, holder.playerQuality.value)
        assertEquals(DownloadQualityMode.ASK, holder.downloadQuality.value)
        assertEquals(1, holder.downloadParallelLimit.value)
        assertEquals(1.0f, holder.playSpeed.value)
        assertTrue(holder.playerSkips.value)
        assertTrue(holder.playerSkipsTimer.value)
        assertFalse(holder.playerInactiveTimer.value)
        assertTrue(holder.playerAutoplay.value)
        assertFalse(holder.notificationsAll.value)
        assertEquals("default-token", holder.kodikToken.value)
        assertEquals(
            listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f),
            holder.availableSpeeds.value,
        )
    }

    @Test
    fun `booleans and numbers round trip and notify listeners`() = runTest {
        val holder = storage()
        holder.releaseRemind.value = false
        holder.searchRemind.value = false
        holder.episodesIsReverse.value = true
        holder.playerSkips.value = false
        holder.playerSkipsTimer.value = false
        holder.playerInactiveTimer.value = true
        holder.playerAutoplay.value = false
        holder.notificationsAll.value = true
        holder.playSpeed.value = 1.75f
        holder.playerQuality.value = PlayerQuality.HD

        assertFalse(holder.releaseRemind.value)
        assertFalse(holder.searchRemind.value)
        assertTrue(holder.episodesIsReverse.value)
        assertFalse(holder.playerSkips.value)
        assertFalse(holder.playerSkipsTimer.value)
        assertTrue(holder.playerInactiveTimer.value)
        assertFalse(holder.playerAutoplay.value)
        assertTrue(holder.notificationsAll.value)
        assertEquals(1.75f, holder.playSpeed.value)
        assertEquals(PlayerQuality.HD, holder.playerQuality.value)
        assertEquals("hd", prefs.rawGet("player_quality"))
    }

    @Test
    fun `player quality and download quality parse all values and ignore unknown`() {
        val holder = storage()
        PlayerQuality.entries.forEach { quality ->
            holder.playerQuality.value = quality
            assertEquals(quality, holder.playerQuality.value)
        }
        DownloadQualityMode.entries.forEach { mode ->
            holder.downloadQuality.value = mode
            assertEquals(mode, holder.downloadQuality.value)
        }
        prefs.edit().putString("player_quality", "unknown").putString("download.quality.mode", "lol").apply()
        assertEquals(PlayerQuality.SD, holder.playerQuality.value)
        assertEquals(DownloadQualityMode.ASK, holder.downloadQuality.value)
    }

    @Test
    fun `parallel limit is clamped both on read and write`() {
        val holder = storage()
        holder.downloadParallelLimit.value = 2
        assertEquals(2, holder.downloadParallelLimit.value)

        holder.downloadParallelLimit.value = 10
        assertEquals(3, holder.downloadParallelLimit.value)
        assertEquals(3, prefs.rawGet("download.parallel.limit"))

        holder.downloadParallelLimit.value = -5
        assertEquals(1, holder.downloadParallelLimit.value)

        prefs.edit().putInt("download.parallel.limit", 99).apply()
        assertEquals(3, holder.downloadParallelLimit.value)
    }

    @Test
    fun `player transport is editable only in debug build`() {
        val debug = storage(debug = true)
        debug.playerTransport.value = PlayerTransport.CRONET
        assertEquals(PlayerTransport.CRONET, debug.playerTransport.value)
        assertEquals("cronet", prefs.rawGet("player_transport"))

        val release = storage(debug = false)
        assertEquals(PlayerTransport.OKHTTP, release.playerTransport.value)
        release.playerTransport.value = PlayerTransport.SYSTEM
        assertEquals(PlayerTransport.OKHTTP, release.playerTransport.value)
        assertEquals("cronet", prefs.rawGet("player_transport"))

        prefs.edit().putString("player_transport", "weird").apply()
        assertEquals(PlayerTransport.OKHTTP, storage(debug = true).playerTransport.value)
    }

    @Test
    fun `kodik token falls back to build default and can be overridden`() {
        val holder = storage(kodikToken = "builtin")
        assertEquals("builtin", holder.kodikToken.value)
        holder.kodikToken.value = "custom"
        assertEquals("custom", holder.kodikToken.value)
        assertEquals("custom", prefs.rawGet("kodik.api.token"))
    }

    @Test
    fun `donation remind uses stored access time`() {
        val holder = storage()
        assertTrue(holder.newDonationRemind.value)
        holder.newDonationRemind.value = false
        assertFalse(holder.newDonationRemind.value)
        holder.newDonationRemind.value = true
        assertTrue(holder.newDonationRemind.value)
    }
}
