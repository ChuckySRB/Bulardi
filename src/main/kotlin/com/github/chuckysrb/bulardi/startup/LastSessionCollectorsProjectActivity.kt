package com.github.chuckysrb.bulardi.startup

import com.github.chuckysrb.bulardi.services.LastSessionStateService
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.Alarm

class LastSessionCollectorsProjectActivity : ProjectActivity {

    override suspend fun execute(project: Project) {
        val state = project.service<LastSessionStateService>()

        // Debounce caret updates to avoid spamming on every arrow-key press.
        val caretAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, project)

        // 1) Active editor/tab changes (your "active window" for MVP)
        project.messageBus.connect(project).subscribe(
            FileEditorManagerListener.FILE_EDITOR_MANAGER,
            object : FileEditorManagerListener {
                override fun selectionChanged(event: FileEditorManagerEvent) {
                    val file = event.newFile ?: return
                    val editor = FileEditorManager.getInstance(project).selectedTextEditor ?: return

                    recordLastActive(project, state, file, editor.caretModel.offset)
                }
            }
        )

        val multicaster = EditorFactory.getInstance().eventMulticaster

        // 2) Caret movement (debounced)
        multicaster.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) {
                val editor = event.editor
                val file = FileDocumentManager.getInstance().getFile(editor.document) ?: return

                caretAlarm.cancelAllRequests()
                caretAlarm.addRequest({
                    recordLastActive(project, state, file, editor.caretModel.offset)
                }, 600)
            }
        }, project)

        // 3) Document edits (what text changed)
        multicaster.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                val document = event.document
                val file = FileDocumentManager.getInstance().getFile(document) ?: return

                val insertedPreview = event.newFragment
                    .toString()
                    .take(200)
                    .ifBlank { null }

                // Context preview around edit (bounded)
                val start = (event.offset - 200).coerceAtLeast(0)
                val end = (event.offset + event.newLength + 200).coerceAtMost(document.textLength)
                val contextPreview = document.charsSequence
                    .subSequence(start, end)
                    .toString()
                    .take(400)
                    .ifBlank { null }

                state.addChange(
                    LastSessionStateService.TextChange(
                        fileUrl = file.url,
                        offset = event.offset,
                        oldLength = event.oldLength,
                        newLength = event.newLength,
                        insertedPreview = insertedPreview,
                        contextPreview = contextPreview,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }
        }, project)
    }

    private fun recordLastActive(
        project: Project,
        state: LastSessionStateService,
        file: VirtualFile,
        offset: Int
    ) {
        val editor = FileEditorManager.getInstance(project).selectedTextEditor ?: return
        val logical = editor.offsetToLogicalPosition(offset)

        state.setLastActive(
            LastSessionStateService.ActiveLocation(
                fileUrl = file.url,
                caretOffset = offset,
                line = logical.line,
                column = logical.column,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }
}
