package com.patbaumgartner.android.roomwatchdog.service

import com.patbaumgartner.android.roomwatchdog.data.gotify.GotifyMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagePaginationTest {

    @Test
    fun `empty response returns null cursor`() {
        val result = nextCursor(emptyList(), 100L, 200)
        assertNull("empty page should have no next cursor", result)
    }

    @Test
    fun `partial page returns null cursor indicating last page`() {
        val messages = listOf(
            GotifyMessage(id = 101),
            GotifyMessage(id = 102),
        )
        val result = nextCursor(messages, 100L, 200)
        assertNull("partial page (101-102, less than 200) should have no next cursor", result)
    }

    @Test
    fun `full page advances cursor to newest message`() {
        val messages = (101..300).map { GotifyMessage(id = it.toLong()) }
        val result = nextCursor(messages, 100L, 200)
        assertEquals("cursor should advance to newest ID", 300L, result)
    }

    @Test
    fun `filter excludes messages at or before cursor`() {
        val messages = listOf(
            GotifyMessage(id = 99),
            GotifyMessage(id = 100),
            GotifyMessage(id = 101),
            GotifyMessage(id = 102),
        )
        val filtered = filterNewer(messages, 100L)
        assertEquals(2, filtered.size)
        assertEquals(101L, filtered[0].id)
        assertEquals(102L, filtered[1].id)
    }

    @Test
    fun `filter excludes single cursor match`() {
        val messages = listOf(GotifyMessage(id = 100))
        val filtered = filterNewer(messages, 100L)
        assertEquals("message at cursor should be excluded", 0, filtered.size)
    }

    @Test
    fun `cursor is monotonic after nextCursor`() {
        // Simulate first page
        val page1 = (101..300).map { GotifyMessage(id = it.toLong()) }
        val cursor1 = nextCursor(page1, 100L, 200)!!
        assertEquals(300L, cursor1)

        // Simulate second page
        val page2 = (301..500).map { GotifyMessage(id = it.toLong()) }
        val cursor2 = nextCursor(page2, cursor1, 200)!!
        assertEquals(500L, cursor2)

        // Cursor should always increase
        assertEquals(true, cursor2 > cursor1)
    }

    @Test
    fun `page exhaustion terminates correctly`() {
        // First page is full (200 messages)
        val page1 = (101..300).map { GotifyMessage(id = it.toLong()) }
        val cursor1 = nextCursor(page1, 100L, 200)!!
        assertEquals(200, page1.size)
        assertEquals(300L, cursor1)

        // Second page is partial (50 messages) - pagination should stop
        val page2 = (301..350).map { GotifyMessage(id = it.toLong()) }
        val cursor2 = nextCursor(page2, cursor1, 200)
        assertNull("partial second page should trigger termination", cursor2)
    }

    @Test
    fun `oldest messages are reachable with proper cursor progression`() {
        var cursor: Long? = 0L
        val allFetched = mutableListOf<Long>()
        var iterations = 0
        val maxIterations = 10

        // Simulate fetching pages until exhausted (with iteration limit to prevent infinite loop)
        while (cursor != null && iterations < maxIterations) {
            val fakePage = generateSequence((cursor + 1).toLong()) { it + 1 }
                .take(200)
                .map { GotifyMessage(id = it) }
                .toList()

            allFetched.addAll(fakePage.map { it.id })

            val next = nextCursor(fakePage, cursor, 200)
            cursor = if (fakePage.size < 200) null else next
            iterations++
        }

        // Verify no gaps - oldest (1) should be reachable
        assertTrue("oldest message (1) should be in fetched set", allFetched.contains(1L))
        assertTrue("first fetched message should be >= 1", allFetched.firstOrNull()!! >= 1L)
    }

    @Test
    fun `zero cursor starts from beginning`() {
        val messages = (1..200).map { GotifyMessage(id = it.toLong()) }
        val filtered = filterNewer(messages, 0L)
        assertEquals(200, filtered.size)
    }
}