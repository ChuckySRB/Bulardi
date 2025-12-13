package com.github.chuckysrb.kodi.toolwindow.store

data class AppState(
    val status: String = "Ready",
    val lastSummary: String = "",
    val lastDiffText: String = "",
    val sessions: List<String> = emptyList(),
    val apiKeyStatus: String = "API key: not set"
)
