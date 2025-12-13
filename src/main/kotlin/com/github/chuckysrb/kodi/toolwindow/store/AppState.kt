package com.github.chuckysrb.kodi.toolwindow.store

import com.github.chuckysrb.kodi.services.SessionEvent
data class FileHeatEntry(
    val fileName: String,
    val editedLines: Int
)

data class AppState(
    // Current file being viewed
    val status: String = "",
    val currentFile: String = "",
    val cursorLine: Int = 0,

    // List of all open files (Context)
    val openFiles: List<String> = emptyList(),

    // Legacy: Text changes for AI (kept for backward compatibility)
    val lastDiffText: String = "",

    // Chronological list of all session events
    val sessionHistory: List<SessionEvent> = emptyList(),

    val sessions: List<String> = emptyList(),
    val apiKeyStatus: String = "API key: not set",

    // Data for live stats
    val liveStarted: String = "—",
    val liveActive: String = "—",
    val liveIdle: String = "—",
    val liveFocusPct: Int = 0,

    val liveEdits: Int = 0,
    val liveUndo: Int = 0,
    val liveRedo: Int = 0,

    val liveCharsInserted: Int = 0,
    val liveCharsDeleted: Int = 0,
    val liveLinesAdded: Int = 0,
    val liveLinesRemoved: Int = 0,

    val liveHeatmap: List<FileHeatEntry> = emptyList(),

    val liveAiInsight: String = ""
)
