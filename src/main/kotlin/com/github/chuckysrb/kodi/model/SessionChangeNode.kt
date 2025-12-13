package com.github.chuckysrb.kodi.model

/**
 * One change entry from a coding session.
 * Sessions are stored newest -> oldest (linked list via `prev`).
 */
data class SessionChangeNode(
    val fileUrl: String,                 // same file can appear multiple times across nodes
    val linesChanged: IntArray,           // indexes of changed lines (0-based)
    val prev: SessionChangeNode? = null   // next node when traversing newest -> oldest
)
