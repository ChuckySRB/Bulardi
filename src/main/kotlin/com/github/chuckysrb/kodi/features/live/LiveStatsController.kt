package com.github.chuckysrb.kodi.features.live

import com.github.chuckysrb.kodi.toolwindow.store.Store
import com.intellij.openapi.Disposable
import com.intellij.openapi.project.Project
import java.time.Instant
import com.intellij.util.Alarm
import com.github.chuckysrb.kodi.toolwindow.store.FileHeatEntry
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter


class LiveStatsController(
    private val project: Project,
    private val store: Store
) : Disposable {

    private var collector: LiveStatsCollector? = null
    private val alarm = Alarm(Alarm.ThreadToUse.POOLED_THREAD, this)

    fun start() {
        if (collector != null) return

        collector = LiveStatsCollector(project)

        scheduleTick()

        store.set { it.copy(status = "Live stats running…") }
    }

    private fun scheduleTick() {
        alarm.addRequest({
            val c = collector ?: return@addRequest
            val snap = c.snapshot(Instant.now())

            val zone = ZoneId.systemDefault()
            val dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

            fun fmtTime(sec: Long): String {
                val h = sec / 3600
                val m = (sec % 3600) / 60
                val ss = sec % 60
                return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
            }

            val focusDen = (snap.activeSeconds + snap.idleSeconds).coerceAtLeast(1)
            val focusPct = (100.0 * snap.activeSeconds / focusDen).toInt()

            // Build heatmap: only edited files (editedLines > 0), sorted desc
            val heat = snap.fileEditedLines
                .filterValues { it > 0 }
                .entries
                .sortedByDescending { it.value }
                .map { (path, lines) ->
                    FileHeatEntry(fileName = File(path).name, editedLines = lines)
                }

            store.set { s ->
                s.copy(
                    liveStarted = dtf.format(snap.startedAt.atZone(zone)),
                    liveActive = fmtTime(snap.activeSeconds),
                    liveIdle = fmtTime(snap.idleSeconds),
                    liveFocusPct = focusPct,

                    liveEdits = snap.edits,
                    liveUndo = snap.undoCount,
                    liveRedo = snap.redoCount,

                    liveCharsInserted = snap.charsInserted,
                    liveCharsDeleted = snap.charsDeleted,
                    liveLinesAdded = snap.linesAdded,
                    liveLinesRemoved = snap.linesRemoved,

                    liveHeatmap = heat
                )
            }

            scheduleTick()
        }, 1500) // ⏱ update every 1.5s (lighter on UI)
    }

    fun stop() {
        alarm.cancelAllRequests()
        collector?.dispose()
        collector = null
        store.set { it.copy(status = "Live stats stopped.") }
    }

    fun currentSnapshot(): LiveSessionStats? = collector?.snapshot()

    private fun format(s: LiveSessionStats): String {
        val zone = ZoneId.systemDefault()
        val dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

        fun fmtTime(sec: Long): String {
            val h = sec / 3600
            val m = (sec % 3600) / 60
            val ss = sec % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
        }

        fun fileName(path: String?): String =
            path?.let { File(it).name } ?: "—"

        val topFilePath = s.fileEditCounts.entries.maxByOrNull { it.value }?.key
        val focusDen = (s.activeSeconds + s.idleSeconds).coerceAtLeast(1)
        val focusRatio = (100.0 * s.activeSeconds / focusDen).toInt()

        return buildString {
            appendLine("Session started: ${dtf.format(s.startedAt.atZone(zone))}")
            appendLine("Active: ${fmtTime(s.activeSeconds)}   Idle: ${fmtTime(s.idleSeconds)}   Focus: $focusRatio%")
            appendLine()
            appendLine("Edits: ${s.edits}   Undo: ${s.undoCount}   Redo: ${s.redoCount}")
            appendLine("Chars +${s.charsInserted} / -${s.charsDeleted}")
            appendLine("Lines +${s.linesAdded} / -${s.linesRemoved}")
            appendLine()
            appendLine("Files touched: ${s.filesTouched.size}   File switches: ${s.fileSwitches}")
            appendLine("Top file: ${fileName(topFilePath)}")
            appendLine("Last file: ${fileName(s.lastFilePath)}")
        }
    }


    override fun dispose() {
        stop()
    }


}
