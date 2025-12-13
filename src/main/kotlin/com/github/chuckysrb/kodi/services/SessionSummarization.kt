package com.github.chuckysrb.kodi.services

import com.github.chuckysrb.kodi.model.SessionChangeNode
import com.github.chuckysrb.kodi.services.llm.OpenAiService

class SessionSummarization(
    private val fileScrapper: FileScrapper = FileScrapper(),
    private val openAi: OpenAiService = OpenAiService(),
) {

    fun summarize(
        changes: List<SessionChangeNode>,
        maxFiles: Int = 10,
        maxChangedLinesPerFile: Int = 40,
        changedLineContext: Int = 1,
        maxFullFileLines: Int = 120
    ): String {
        if (changes.isEmpty()) return "No changes found."

        // Preserve newest->oldest file appearance order
        val fileOrder = LinkedHashSet<String>()
        val changedByFile = LinkedHashMap<String, LinkedHashSet<Int>>() // unique line indexes per file

        for (c in changes) {
            fileOrder.add(c.fileUrl)
            val set = changedByFile.getOrPut(c.fileUrl) { LinkedHashSet() }
            for (idx in c.linesChanged) set.add(idx)
        }

        val files = fileOrder.take(maxFiles)

        val prompt = buildString {
            appendLine("You are summarizing a developer's coding session based on file + line changes.")
            appendLine("Return:")
            appendLine("- 2–5 bullets: overall summary of what changed")
            appendLine("- Per-file bullets: what changed in each file")
            appendLine("- If helpful: likely intent (feature/bugfix/refactor), but don't over-guess")
            appendLine()

            appendLine("Raw change events (newest -> oldest):")
            for ((i, c) in changes.withIndex()) {
                appendLine("${i + 1}. ${c.fileUrl} | linesChanged(0-based)=[${c.linesChanged.joinToString(",")}]")
            }
            appendLine()

            for (fileUrl in files) {
                val fc = fileScrapper.extract(fileUrl)
                val changedIdxs = (changedByFile[fileUrl] ?: emptySet())
                    .toList()
                    .sorted()
                    .take(maxChangedLinesPerFile)

                appendLine("=== FILE: $fileUrl ===")
                appendLine("Changed line indexes (0-based): ${changedIdxs.joinToString(", ")}")
                appendLine()

                appendLine("Changed lines (with context):")
                val toShow = LinkedHashSet<Int>()
                for (i in changedIdxs) {
                    for (d in -changedLineContext..changedLineContext) {
                        toShow.add(i + d)
                    }
                }

                val valid = toShow
                    .filter { it >= 0 && it < fc.lines.size }
                    .sorted()

                for (i in valid) {
                    appendLine(String.format("%4d | %s", i, fc.lines[i].text))
                }

                appendLine()
                appendLine("Full file preview (truncated):")
                for (l in fc.lines.take(maxFullFileLines)) {
                    appendLine(String.format("%4d | %s", l.index, l.text))
                }
                if (fc.lines.size > maxFullFileLines) {
                    appendLine("... (truncated, total lines=${fc.lines.size})")
                }
                appendLine()
            }
        }

        return openAi.generateText(prompt)
    }
}
