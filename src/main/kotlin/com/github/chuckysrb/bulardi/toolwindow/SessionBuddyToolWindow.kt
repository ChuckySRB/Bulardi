package com.github.chuckysrb.bulardi.toolwindow

import com.intellij.openapi.project.Project
import com.github.chuckysrb.bulardi.services.llm.OpenAiService
import com.github.chuckysrb.bulardi.services.settings.ApiKeyStore
import com.github.chuckysrb.bulardi.toolwindow.store.Store
import com.github.chuckysrb.bulardi.toolwindow.tabs.*
import java.awt.BorderLayout
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JTabbedPane

class SessionBuddyToolWindow(
    project: Project,
    store: Store,
    apiKeyStore: ApiKeyStore,
    openAi: OpenAiService
) {
    val component: JComponent = JPanel(BorderLayout()).apply {
        val tabs = JTabbedPane()
        tabs.addTab("Summary", SummaryTab(project, store, openAi).component)
        tabs.addTab("Diff", DiffTab(store).component)
        tabs.addTab("Timeline", TimelineTab(store).component)
        tabs.addTab("Settings", SettingsTab(store, apiKeyStore, openAi).component)
        add(tabs, BorderLayout.CENTER)
    }
}
