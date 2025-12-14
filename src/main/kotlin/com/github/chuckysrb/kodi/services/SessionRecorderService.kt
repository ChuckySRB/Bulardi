package com.github.chuckysrb.kodi.services

import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.github.chuckysrb.kodi.toolwindow.store.InMemoryStore
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Service that records all developer activity events in a chronological order.
 * Implements IntelliJ SDK best practices:
 * - Uses Disposable listeners to prevent memory leaks
 * - Thread-safe operations using coroutines and ConcurrentHashMap
 * - Debounces document changes (1-2 seconds) to avoid event spam
 */
@Service(Service.Level.PROJECT)
class SessionRecorderService(private val project: Project) : Disposable {

    private companion object {
        private const val DEBOUNCE_DELAY_MS = 1500L  // 1.5 seconds
        private val LOG = Logger.getInstance(SessionRecorderService::class.java)
    }

    // Get store from project
    private val store: InMemoryStore = project.service()

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val documentDebounceJobs = ConcurrentHashMap<Document, Job>()
    private val caretDebounceJobs = ConcurrentHashMap<String, Job>()
    private val documentListeners = mutableMapOf<Document, DocumentListener>()

    init {
        LOG.info("SessionRecorderService initializing for project: ${project.name}")
        registerListeners()
        LOG.info("SessionRecorderService initialized successfully")
    }

    /**
     * Register all necessary listeners with the IntelliJ project
     */
    private fun registerListeners() {
        LOG.info("Registering FileEditorManager listener...")
        
        // Listen for file switching/opening via FileEditorManager
        project.messageBus.connect(this).subscribe(
            FileEditorManagerListener.FILE_EDITOR_MANAGER,
            object : FileEditorManagerListener {
                override fun fileOpened(source: FileEditorManager, file: VirtualFile) {
                    LOG.info("FileOpened event: ${file.name}")
                    recordEvent(SessionEvent.FileOpened(file.name))
                }

                override fun selectionChanged(event: FileEditorManagerEvent) {
                    val selectedFile = event.newFile
                    if (selectedFile != null) {
                        LOG.info("SelectionChanged event: ${selectedFile.name}")
                        recordEvent(SessionEvent.FileOpened(selectedFile.name))
                    }
                }

                override fun fileClosed(source: FileEditorManager, file: VirtualFile) {
                    LOG.info("FileClosed event: ${file.name}")
                }
            }
        )

        LOG.info("Registering global document listener...")
        
        // Listen for document changes globally (across ALL editors in the project)
        val eventMulticaster = EditorFactory.getInstance().eventMulticaster
        eventMulticaster.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                val document = event.document
                val file = FileDocumentManager.getInstance().getFile(document)
                val fileName = file?.name ?: "unknown"
                
                LOG.info("DocumentChanged event in: $fileName, changes: ${event.newFragment.length} chars")
                
                // Cancel previous debounce job for this document
                documentDebounceJobs[document]?.cancel()

                // Schedule new debounced recording
                val job = scope.launch {
                    delay(DEBOUNCE_DELAY_MS)
                    val diff = buildDiffDescription(event)
                    val addedLines = calculateAddedLines(event)
                    LOG.info("Recording FileChanged event: $fileName, +$addedLines lines")
                    recordEvent(
                        SessionEvent.FileChanged(
                            fileName = fileName,
                            diff = diff,
                            addedLines = addedLines
                        )
                    )
                    documentDebounceJobs.remove(document)
                }
                documentDebounceJobs[document] = job
            }
        }, this)
        
        LOG.info("Listeners registered successfully")
    }

    /**
     * Removes internal IntelliJ artifacts from code.
     */
    private fun sanitizeContent(content: String): String {
        return content
            .replace("IntellijIdeaRulezzz", "")
            .replace("IntellijIdeaRulezzz ", "")
            .replace(Regex("IntellijIdeaRulezzz\\w*"), "")
    }

    /**
     * Build a human-readable diff description
     */
    private fun buildDiffDescription(event: DocumentEvent): String {
        var newFragment = event.newFragment.toString()
        var oldFragment = event.oldFragment.toString()

        // Sanitize the content to remove IntelliJ artifacts
        newFragment = sanitizeContent(newFragment)
        oldFragment = sanitizeContent(oldFragment)

        return when {
            newFragment.isEmpty() && oldFragment.isNotEmpty() -> {
                "Deleted: ${oldFragment.take(50)}${if (oldFragment.length > 50) "..." else ""}"
            }
            newFragment.isNotEmpty() && oldFragment.isEmpty() -> {
                "Added: ${newFragment.take(50)}${if (newFragment.length > 50) "..." else ""}"
            }
            else -> {
                "Modified: ${oldFragment.take(25)} → ${newFragment.take(25)}"
            }
        }
    }

    /**
     * Calculate the number of lines added in a document change
     */
    private fun calculateAddedLines(event: DocumentEvent): Int {
        return event.newFragment.toString().count { it == '\n' }
    }

    /**
     * Record an event in the store's session history
     * Thread-safe operation
     */
    private fun recordEvent(event: SessionEvent) {
        LOG.info("Recording event: ${event::class.simpleName} - $event")
        store.set { currentState ->
            currentState.copy(
                sessionHistory = currentState.sessionHistory + event
            )
        }
    }

    override fun dispose() {
        scope.cancel()
        documentDebounceJobs.values.forEach { it.cancel() }
        caretDebounceJobs.values.forEach { it.cancel() }
        documentListeners.clear()
    }
}

/**
 * Helper extension function to retrieve or create the SessionRecorderService for a project
 */
fun Project.getSessionRecorderService(): SessionRecorderService =
    this.getService(SessionRecorderService::class.java)
