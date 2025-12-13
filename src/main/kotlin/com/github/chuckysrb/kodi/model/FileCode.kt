package com.github.chuckysrb.kodi.model

import java.io.File

data class FileCode(
    val path: String,
    val absolutePath: String,
    val lines: List<LineCode>
) {
    val lineCount: Int
        get() = lines.size
}
