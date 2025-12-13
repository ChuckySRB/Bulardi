package com.github.chuckysrb.kodi.toolwindow.store

data class FileHeatEntry(
    val fileName: String,
    val editedLines: Int
)

data class AppState(
    val status: String = "Ready",
    val lastSummary: String = "",
    val lastDiffText: String = "",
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
