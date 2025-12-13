package com.github.chuckysrb.kodi.services

import com.github.chuckysrb.kodi.model.FileCode
import com.github.chuckysrb.kodi.model.LineCode
import java.io.File
import java.nio.charset.Charset

class FileScrapper {

    fun extract(
        path: String,
        charset: Charset = Charsets.UTF_8
    ): FileCode {
        val file = File(path).absoluteFile

        require(file.exists()) { "File does not exist: ${file.path}" }
        require(file.isFile) { "Path is not a file: ${file.path}" }

        val lines = file.readLines(charset)
            .mapIndexed { index, text ->
                LineCode(index, text)
            }

        return FileCode(
            path = path,
            absolutePath = file.path,
            lines = lines
        )
    }
}
