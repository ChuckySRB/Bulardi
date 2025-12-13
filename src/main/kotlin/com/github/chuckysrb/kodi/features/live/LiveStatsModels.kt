package com.github.chuckysrb.kodi.features.live

import java.time.Instant

data class LiveSessionStats(
    val startedAt: Instant,
    val lastActivityAt: Instant,
    val activeSeconds: Long,
    val idleSeconds: Long,

    val fileSwitches: Int,
    val filesTouched: Set<String>,
    val fileEditCounts: Map<String, Int>,
    val fileEditedLines: Map<String, Int>,
    val lastFilePath: String?,

    val edits: Int,
    val charsInserted: Int,
    val charsDeleted: Int,
    val linesAdded: Int,
    val linesRemoved: Int,

    val undoCount: Int,
    val redoCount: Int
)
