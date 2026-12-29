package ru.radiationx.data.entity.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaginatedTest {

    @Test
    fun `end is reached when page equals all pages`() {
        val paginated = Paginated(emptyList<Int>(), page = 3, allPages = 3, perPage = 20, allItems = 50)
        assertTrue(paginated.isEnd())
    }

    @Test
    fun `end is not reached when more pages remain`() {
        val paginated = Paginated(emptyList<Int>(), page = 2, allPages = 3, perPage = 20, allItems = 50)
        assertFalse(paginated.isEnd())
    }

    @Test
    fun `end is not reached when pagination metadata is missing`() {
        val paginated = Paginated<Int>(emptyList(), page = null, allPages = null, perPage = null, allItems = null)
        assertFalse(paginated.isEnd())
    }
}
