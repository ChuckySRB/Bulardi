package com.github.chuckysrb.kodi.toolwindow

import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory
import com.github.chuckysrb.kodi.services.SessionRecorderService
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.services.settings.ApiKeyStore
import com.github.chuckysrb.kodi.toolwindow.store.InMemoryStore

class KodiToolWindowFactory : ToolWindowFactory {
    
    private val LOG = Logger.getInstance(KodiToolWindowFactory::class.java)
    
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        // Get the shared project-level store
        val store = project.service<InMemoryStore>()
        val apiKeyStore = ApiKeyStore()
        val openAi = OpenAiService()

        // IMPORTANT: Initialize SessionRecorderService early so it starts capturing events
        try {
            val sessionRecorder = project.service<SessionRecorderService>()
            LOG.info("SessionRecorderService initialized in KodiToolWindowFactory")
        } catch (e: Exception) {
            LOG.error("Failed to initialize SessionRecorderService", e)
        }

        val ui = KodiToolWindow(project, store, apiKeyStore, openAi)
        val content = ContentFactory.getInstance().createContent(ui.component, null, false)
        toolWindow.contentManager.addContent(content)

        // Update initial API key status
        //store.set { it.copy(apiKeyStatus = if (openAi.hasKey()) "API key: set ✅" else "API key: not set") }
    }

    override fun shouldBeAvailable(project: Project) = true
}
