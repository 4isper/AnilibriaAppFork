package ru.radiationx.data.datasource.storage

import android.content.Context
import android.content.res.AssetManager
import com.squareup.moshi.Moshi
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import ru.radiationx.data.entity.response.donation.DonationInfoResponse
import ru.radiationx.data.testutil.FakeSharedPreferences
import java.io.ByteArrayInputStream

class DonationStorageTest {

    private val prefs = FakeSharedPreferences()
    private val moshi = Moshi.Builder().build()
    private val context = mockk<Context>(relaxed = true)
    private val assetManager = mockk<AssetManager>(relaxed = true)

    private val assetJson = """{"cards":{"new_donations":null,"release":{"title":"Сбор","subtitle":"sub"}},"detail":{"content":[],"yoomoney_dialog":null,"content_dialogs":[]}}"""

    private lateinit var storage: DonationStorage

    @Before
    fun setUp() {
        every { context.assets } returns assetManager
        every { assetManager.open("donation_info.json") } answers {
            ByteArrayInputStream(assetJson.toByteArray())
        }
        storage = DonationStorage(moshi, context, prefs)
    }

    private fun response(title: String = "Сохранённый сбор"): DonationInfoResponse =
        requireNotNull(
            moshi.adapter(DonationInfoResponse::class.java).fromJson(
                """{"cards":{"new_donations":{"title":"$title","subtitle":null},"release":null},"detail":{"content":[],"yoomoney_dialog":null,"content_dialogs":[]}}"""
            )
        )

    @Test
    fun `falls back to bundled asset when nothing saved`() = runBlocking {
        val data = storage.get()

        assertEquals("Сбор", data.cards.release?.title)
        assertEquals("sub", data.cards.release?.subtitle)
        assertNull(data.cards.newDonations)
        assertEquals(data, storage.observe().first())
        verify(exactly = 1) { assetManager.open("donation_info.json") }
    }

    @Test
    fun `save persists to preferences and shadows bundled asset`() = runBlocking {
        val saved = response("Сохранённый сбор")
        storage.save(saved)

        assertEquals(saved, storage.get())
        assertEquals(saved, storage.observe().first())
        assertEquals("Сохранённый сбор", saved.cards.newDonations?.title)
        val raw = prefs.getString("donation_detail", null)
        assertEquals(saved, moshi.adapter(DonationInfoResponse::class.java).fromJson(raw!!))

        val strictContext = mockk<Context>(relaxed = true)
        val strictAssets = mockk<AssetManager>(relaxed = true)
        every { strictContext.assets } returns strictAssets
        val restored = DonationStorage(moshi, strictContext, prefs)
        assertEquals(saved, restored.get())
        verify(exactly = 0) { strictAssets.open(any()) }
    }

    @Test
    fun `delete removes preference and returns to bundled asset`() = runBlocking {
        storage.save(response())
        assertEquals("Сохранённый сбор", storage.get().cards.newDonations?.title)

        storage.delete()

        assertNull(prefs.getString("donation_detail", null))
        assertEquals("Сбор", storage.get().cards.release?.title)
        assertEquals("Сбор", storage.observe().first().cards.release?.title)
    }

    @Test
    fun `corrupted preferences fall back to asset and can be overwritten`() = runBlocking {
        prefs.edit().putString("donation_detail", "{broken").apply()

        assertEquals("Сбор", storage.get().cards.release?.title)

        val fixed = response("Исправленный сбор")
        storage.save(fixed)
        assertEquals("Исправленный сбор", storage.get().cards.newDonations?.title)
        assertEquals(fixed, DonationStorage(moshi, context, prefs).get())
    }
}
