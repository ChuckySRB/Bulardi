package com.github.chuckysrb.kodi.features.live

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.Disposable
import com.intellij.openapi.command.CommandEvent
import com.intellij.openapi.command.CommandListener
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

class LiveStatsCollector(
    private val project: Project,
    private val idleThresholdSeconds: Long = 20
) : Disposable {

    private val startedAt = Instant.now()

    @Volatile private var lastActivityAt = Instant.now()
    @Volatile private var lastFile: VirtualFile? = null
    @Volatile private var lastTickAt: Instant = Instant.now()

    @Volatile private var activeAccumSeconds: Long = 0
    @Volatile private var idleAccumSeconds: Long = 0


    private val fileSwitches = AtomicInteger(0)
    private val edits = AtomicInteger(0)
    private val charsInserted = AtomicInteger(0)
    private val charsDeleted = AtomicInteger(0)
    private val linesAdded = AtomicInteger(0)
    private val linesRemoved = AtomicInteger(0)

    private val undoCount = AtomicInteger(0)
    private val redoCount = AtomicInteger(0)

    private val filesTouched = ConcurrentHashMap.newKeySet<String>()
    private val fileEditCounts = ConcurrentHashMap<String, AtomicInteger>()
    private val fileEditedLines = ConcurrentHashMap<String, AtomicInteger>()



    private val messageBusConnection = project.messageBus.connect(this)

    private val docListener = object : DocumentListener {
        override fun documentChanged(event: DocumentEvent) {
            // Ignore non-user-ish large updates (formatting, template generation, etc.)
            if (event.document.isInBulkUpdate) return

            val vf = projectFileFor(event.document) ?: return  // ✅ filters out noise

            touch("doc-change")
            markFileTouched(vf)

            edits.incrementAndGet()

            val delta = event.newLength - event.oldLength
            if (delta > 0) charsInserted.addAndGet(delta)
            if (delta < 0) charsDeleted.addAndGet(-delta)

            val added = countNewlines(event.newFragment.toString())
            val removed = countNewlines(event.oldFragment.toString())
            if (added > 0) linesAdded.addAndGet(added)
            if (removed > 0) linesRemoved.addAndGet(removed)

            val deltaChars = event.newLength - event.oldLength
            val editedLinesNow = when {
                (added + removed) > 0 -> (added + removed)
                deltaChars != 0 -> 1
                else -> 0
            }

            if (editedLinesNow > 0) {
                val path = vf.path
                fileEditedLines.computeIfAbsent(path) { AtomicInteger(0) }.addAndGet(editedLinesNow)
            }
        }

    }

    init {
        // Document changes for all editors
        EditorFactory.getInstance().eventMulticaster.addDocumentListener(docListener, this)

        // File switches
        messageBusConnection.subscribe(FileEditorManagerListener.FILE_EDITOR_MANAGER, object : FileEditorManagerListener {
            override fun selectionChanged(event: FileEditorManagerEvent) {
                touch("file-switch")
                fileSwitches.incrementAndGet()
                event.newFile?.let { vf ->
                    lastFile = vf
                    markFileTouched(vf)
                }
            }
        })

        // Undo/Redo approximation: Command names often contain "Undo"/"Redo"
        messageBusConnection.subscribe(CommandListener.TOPIC, object : CommandListener {
            override fun commandFinished(event: CommandEvent) {
                val name = event.commandName ?: return
                when {
                    name.contains("Undo", ignoreCase = true) -> {
                        touch("undo")
                        undoCount.incrementAndGet()
                    }
                    name.contains("Redo", ignoreCase = true) -> {
                        touch("redo")
                        redoCount.incrementAndGet()
                    }
                }
            }
        })

        // Seed last file if one is already open
        currentFile()?.let { vf ->
            lastFile = vf
            markFileTouched(vf)
        }
    }

    fun snapshot(now: Instant = Instant.now()): LiveSessionStats {
        accumulateUntil(now)

        val fileEdits = fileEditCounts.mapValues { it.value.get() }
        val fileLines = fileEditedLines.mapValues { it.value.get() }

        return LiveSessionStats(
            startedAt = startedAt,
            lastActivityAt = lastActivityAt,
            activeSeconds = activeAccumSeconds,
            idleSeconds = idleAccumSeconds,
            fileSwitches = fileSwitches.get(),
            filesTouched = filesTouched.toSet(),
            fileEditCounts = fileEdits,
            fileEditedLines = fileLines,
            lastFilePath = lastFile?.path,
            edits = edits.get(),
            charsInserted = charsInserted.get(),
            charsDeleted = charsDeleted.get(),
            linesAdded = linesAdded.get(),
            linesRemoved = linesRemoved.get(),
            undoCount = undoCount.get(),
            redoCount = redoCount.get()
        )
    }

    fun isIdle(now: Instant = Instant.now()): Boolean {
        val delta = now.epochSecond - lastActivityAt.epochSecond
        return delta >= idleThresholdSeconds
    }

    private fun currentFile(): VirtualFile? {
        return FileEditorManager.getInstance(project).selectedFiles.firstOrNull()
    }

    private fun markFileTouched(vf: VirtualFile) {
        val path = vf.path
        filesTouched.add(path)
        fileEditCounts.computeIfAbsent(path) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun touch(reason: String) {
        // Update lastFile if possible
        val now = Instant.now()
        accumulateUntil(now)
        lastActivityAt = now
        currentFile()?.let { lastFile = it }
    }

    private fun countNewlines(s: String): Int = s.count { it == '\n' }

    override fun dispose() {
        // listeners are tied to this via Disposable connection
    }

    private fun projectFileFor(document: com.intellij.openapi.editor.Document): VirtualFile? {
        val vf = FileDocumentManager.getInstance().getFile(document) ?: return null
        // Only count files that are part of the project content
        if (!ProjectFileIndex.getInstance(project).isInContent(vf)) return null
        return vf
    }

    @Synchronized
    private fun accumulateUntil(now: Instant) {
        val prev = lastTickAt
        if (now.isBefore(prev)) {
            lastTickAt = now
            return
        }

        val delta = (now.epochSecond - prev.epochSecond).coerceAtLeast(0)
        if (delta == 0L) return

        // Decide whether that interval counts as active or idle
        if (isIdle(now)) idleAccumSeconds += delta else activeAccumSeconds += delta

        lastTickAt = now
    }
}
