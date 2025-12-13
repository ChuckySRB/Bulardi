package com.github.chuckysrb.kodi.toolwindow.store

import com.github.chuckysrb.kodi.services.SessionEvent

data class AppState(
    // Current file being viewed
    val currentFile: String = "",
    val cursorLine: Int = 0,

    // List of all open files (Context)
    val openFiles: List<String> = emptyList(),

    // Legacy: Text changes for AI (kept for backward compatibility)
    val lastDiffText: String = "",

    // Chronological list of all session events
    val sessionHistory: List<SessionEvent> = emptyList()
)