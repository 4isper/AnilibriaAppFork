package ru.radiationx.anilibria.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewEpisodesDiffTest {

    @Test
    fun `first run without baseline returns nothing`() {
        val result = findUpdatedReleaseIds(
            lastSeen = emptyMap(),
            current = mapOf("1" to 100, "2" to 200),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `release with increased torrentUpdate is reported`() {
        val result = findUpdatedReleaseIds(
            lastSeen = mapOf("1" to 100),
            current = mapOf("1" to 150),
        )
        assertEquals(setOf("1"), result)
    }

    @Test
    fun `unchanged release is not reported`() {
        val result = findUpdatedReleaseIds(
            lastSeen = mapOf("1" to 100),
            current = mapOf("1" to 100),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `decreased torrentUpdate is not reported`() {
        val result = findUpdatedReleaseIds(
            lastSeen = mapOf("1" to 100),
            current = mapOf("1" to 90),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `new favorite without baseline is not reported`() {
        val result = findUpdatedReleaseIds(
            lastSeen = mapOf("1" to 100),
            current = mapOf("1" to 100, "2" to 500),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `only increased releases are reported among many`() {
        val result = findUpdatedReleaseIds(
            lastSeen = mapOf("1" to 100, "2" to 200, "3" to 300, "4" to 400),
            current = mapOf("1" to 101, "2" to 200, "3" to 350, "4" to 400, "5" to 500),
        )
        assertEquals(setOf("1", "3"), result)
    }

    @Test
    fun `zero baseline detects first update`() {
        val result = findUpdatedReleaseIds(
            lastSeen = mapOf("1" to 0),
            current = mapOf("1" to 1),
        )
        assertEquals(setOf("1"), result)
    }
}
