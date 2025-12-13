package com.github.chuckysrb.kodi.services

import kotlinx.serialization.Serializable

/**
 * Sealed class representing different types of developer activity events
 * All events are immutable and include timestamps for chronological tracking
 */
@Serializable
sealed class SessionEvent {
    abstract val timestamp: Long

    /**
     * Recorded when a file is opened or switched to in the editor
     */
    @Serializable
    data class FileOpened(
        val fileName: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : SessionEvent()

    /**
     * Recorded when file content changes (with debouncing to avoid spam)
     * @param fileName Name of the modified file
     * @param diff Human-readable description of the change
     * @param addedLines Number of lines added in this change
     * @param timestamp When the change occurred
     */
    @Serializable
    data class FileChanged(
        val fileName: String,
        val diff: String,
        val addedLines: Int,
        override val timestamp: Long = System.currentTimeMillis()
    ) : SessionEvent()

    /**
     * Recorded when the cursor position changes (with debouncing)
     * @param fileName File where the cursor is located
     * @param line Line number where cursor is
     * @param timestamp When the cursor moved
     */
    @Serializable
    data class CursorMoved(
        val fileName: String,
        val line: Int,
        override val timestamp: Long = System.currentTimeMillis()
    ) : SessionEvent()

    /**
     * Recorded when IDE window focus changes or activity changes
     * @param windowName Name of the window that received focus
     * @param timestamp When the focus changed
     */
    @Serializable
    data class WindowFocusChanged(
        val windowName: String,
        override val timestamp: Long = System.currentTimeMillis()
    ) : SessionEvent()
}
