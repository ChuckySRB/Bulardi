package com.github.chuckysrb.kodi.features.anchor

import com.github.chuckysrb.kodi.toolwindow.store.AppState
import com.github.chuckysrb.kodi.toolwindow.store.InMemoryStore
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.ChangeListManager
import com.intellij.openapi.vfs.VirtualFile

@Service(Service.Level.PROJECT)
class AnchorService(private val project: Project) {
    private val store: InMemoryStore = project.service()

    /**
     * Ова функција се позива када желимо да "усликамо" тренутно стање.
     * Она купи све податке и шаље их у Store.
     */
    fun captureState() {
        // IntelliJ захтева да се читање података ради у "Read Action" блоку
        ApplicationManager.getApplication().runReadAction {

            // 1. Ухвати отворене фајлове
            val fileEditorManager = FileEditorManager.getInstance(project)
            val openFiles = fileEditorManager.openFiles.map { it.name }

            // 2. Ухвати тренутни фајл и линију
            val currentEditor = fileEditorManager.selectedTextEditor
            val currentFile = fileEditorManager.selectedFiles.firstOrNull()?.name ?: "No file"
            val currentLine = currentEditor?.caretModel?.logicalPosition?.line ?: 0

            // 3. Ухвати Diff (шта је промењено од последњег Git commita)
            val diffText = getGitDiff()

            // 4. Save all to Store (so that Kodi can see it)
            store.set { currentState ->
                currentState.copy(
                    currentFile = currentFile,
                    cursorLine = currentLine + 1, // Humans count from 1
                    openFiles = openFiles,
                    lastDiffText = diffText
                )
            }
        }
    }

    /**
     * Вади промене користећи Git (ChangeListManager).
     * Ово је оно што ћемо слати AI-у.
     */
    private fun getGitDiff(): String {
        val changeListManager = ChangeListManager.getInstance(project)
        val changes = changeListManager.allChanges

        if (changes.isEmpty()) return "No pending changes."

        val sb = StringBuilder()
        sb.append("Developer is working on ${changes.size} files:\n")

        for (change in changes) {
            val virtualFile = change.virtualFile
            if (virtualFile != null) {
                sb.append("\n--- File: ${virtualFile.name} ---\n")
                // Овде узимамо садржај "AFTER" ревизије (тренутно стање)
                // За хакатон је довољно да пошаљемо цео нови садржај измењеног фајла (ако није превелик)
                // Или још боље: само diff. Али IntelliJ diff API је компликован.
                // За MVP узимамо content.
                try {
                    val content = change.afterRevision?.content ?: "File deleted"
                    // Скраћујемо да не поједемо све токене ако је фајл огроман
                    sb.append(content.take(2000))
                    if (content.length > 2000) sb.append("\n...(truncated)...")
                } catch (e: Exception) {
                    sb.append("(Cannot read content)")
                }
            }
        }
        return sb.toString()
    }
}