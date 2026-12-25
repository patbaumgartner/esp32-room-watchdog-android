package com.patbaumgartner.android.roomwatchdog.service

import com.patbaumgartner.android.roomwatchdog.data.gotify.GotifyClient.Companion.MAX_MESSAGES
import com.patbaumgartner.android.roomwatchdog.data.gotify.GotifyMessage

/**
 * Helper for paginating through Gotify messages.
 * Returns the next cursor position and all messages to process from each page.
 */
data class PageResult(
    val messages: List<GotifyMessage>,
    val nextCursor: Long?,
    val hasMore: Boolean,
)

/**
 * Calculates the next cursor position after a page of messages.
 * Returns null if pagination should stop.
 */
internal fun nextCursor(messages: List<GotifyMessage>, currentCursor: Long, pageSize: Int): Long? {
    if (messages.isEmpty()) return null
    // If we got fewer messages than the max, this is the last page
    if (messages.size < pageSize) return null
    // Advance to the newest (last) message ID
    return messages.last().id
}

/**
 * Filters messages to those after the cursor.
 */
internal fun filterNewer(messages: List<GotifyMessage>, cursor: Long): List<GotifyMessage> =
    messages.filter { it.id > cursor }