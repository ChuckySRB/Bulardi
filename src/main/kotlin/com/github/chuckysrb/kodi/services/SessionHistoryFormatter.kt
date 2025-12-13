package com.github.chuckysrb.kodi.services

import java.text.SimpleDateFormat
import java.util.*

/**
 * Helper functions for formatting session history into readable narratives for the AI/LLM
 */
object SessionHistoryFormatter {

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    /**
     * Converts a chronological list of SessionEvents into a human-readable story
     * for the language model to understand what the developer was working on.
     *
     * Example output:
     * ```
     * === DEVELOPMENT SESSION SUMMARY ===
     * 10:05:23 - Opened Main.kt
     * 10:05:45 - Added 5 lines: class MainController
     * 10:06:12 - Moved cursor to line 42
     * 10:07:30 - Modified login() function: Added validation check
     * ...
     * ```
     */
    fun formatHistoryForAI(events: List<SessionEvent>): String {
        if (events.isEmpty()) {
            return "No activity recorded in this session."
        }

        val sb = StringBuilder()
        sb.append("=== DEVELOPMENT SESSION SUMMARY ===\n\n")

        // Group events by file for better context
        val eventsByFile = events.groupBy { event ->
            when (event) {
                is SessionEvent.FileOpened -> event.fileName
                is SessionEvent.FileChanged -> event.fileName
                is SessionEvent.CursorMoved -> event.fileName
                is SessionEvent.WindowFocusChanged -> "IDE"
            }
        }

        var lastFileContext = ""

        // Process events chronologically
        events.forEach { event ->
            val timeStr = timeFormat.format(Date(event.timestamp))
            val currentFile = when (event) {
                is SessionEvent.FileOpened -> event.fileName
                is SessionEvent.FileChanged -> event.fileName
                is SessionEvent.CursorMoved -> event.fileName
                is SessionEvent.WindowFocusChanged -> "IDE"
            }

            // Add file context header when switching files
            if (currentFile != lastFileContext) {
                if (lastFileContext.isNotEmpty()) {
                    sb.append("\n")
                }
                sb.append("📄 File: $currentFile\n")
                lastFileContext = currentFile
            }

            when (event) {
                is SessionEvent.FileOpened -> {
                    sb.append("  $timeStr - Opened file\n")
                }
                is SessionEvent.FileChanged -> {
                    sb.append("  $timeStr - Changed: ${event.diff}")
                    if (event.addedLines > 0) {
                        sb.append(" (+${event.addedLines} lines)")
                    }
                    sb.append("\n")
                }
                is SessionEvent.CursorMoved -> {
                    sb.append("  $timeStr - Cursor at line ${event.line}\n")
                }
                is SessionEvent.WindowFocusChanged -> {
                    sb.append("$timeStr - Window focus: ${event.windowName}\n")
                }
            }
        }

        // Add summary statistics
        sb.append("\n=== SESSION STATISTICS ===\n")
        val fileChanges = events.filterIsInstance<SessionEvent.FileChanged>()
        val filesEdited = fileChanges.map { it.fileName }.distinct().size
        val totalLinesAdded = fileChanges.sumOf { it.addedLines }
        val sessionDuration = if (events.isNotEmpty()) {
            val start = events.first().timestamp
            val end = events.last().timestamp
            formatDuration(end - start)
        } else {
            "0 minutes"
        }

        sb.append("Duration: $sessionDuration\n")
        sb.append("Files edited: $filesEdited\n")
        sb.append("Total lines added: $totalLinesAdded\n")
        sb.append("Total events recorded: ${events.size}\n")

        return sb.toString()
    }

    /**
     * Converts milliseconds to a human-readable duration string
     */
    private fun formatDuration(millis: Long): String {
        val seconds = millis / 1000
        return when {
            seconds < 60 -> "$seconds seconds"
            seconds < 3600 -> "${seconds / 60} minutes ${seconds % 60} seconds"
            else -> {
                val hours = seconds / 3600
                val minutes = (seconds % 3600) / 60
                "$hours hour${if (hours > 1) "s" else ""} $minutes minutes"
            }
        }
    }

    /**
     * Formats events into a concise JSON-like structure for API consumption
     * Useful for sending to OpenAI with structured data
     */
    fun formatHistoryAsStructuredData(events: List<SessionEvent>): String {
        val sb = StringBuilder()
        sb.append("[\n")

        events.forEachIndexed { index, event ->
            sb.append("  {\n")
            sb.append("    \"timestamp\": ${event.timestamp},\n")
            sb.append("    \"type\": \"${event::class.simpleName}\",\n")

            when (event) {
                is SessionEvent.FileOpened -> {
                    sb.append("    \"fileName\": \"${event.fileName}\"\n")
                }
                is SessionEvent.FileChanged -> {
                    sb.append("    \"fileName\": \"${event.fileName}\",\n")
                    sb.append("    \"diff\": \"${event.diff.replace("\"", "\\\"")}\",\n")
                    sb.append("    \"addedLines\": ${event.addedLines}\n")
                }
                is SessionEvent.CursorMoved -> {
                    sb.append("    \"fileName\": \"${event.fileName}\",\n")
                    sb.append("    \"line\": ${event.line}\n")
                }
                is SessionEvent.WindowFocusChanged -> {
                    sb.append("    \"windowName\": \"${event.windowName}\"\n")
                }
            }

            sb.append("  }")
            if (index < events.size - 1) {
                sb.append(",")
            }
            sb.append("\n")
        }

        sb.append("]\n")
        return sb.toString()
    }
}
