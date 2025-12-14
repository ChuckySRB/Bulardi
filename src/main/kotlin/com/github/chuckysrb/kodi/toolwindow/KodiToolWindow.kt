package com.github.chuckysrb.kodi.toolwindow

import com.intellij.openapi.project.Project
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.services.settings.ApiKeyStore
import com.github.chuckysrb.kodi.toolwindow.tabs.LiveStatsTab
import com.github.chuckysrb.kodi.toolwindow.store.Store
import com.github.chuckysrb.kodi.toolwindow.tabs.*
import java.awt.BorderLayout
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JTabbedPane

class KodiToolWindow(
    project: Project,
    store: Store,
    apiKeyStore: ApiKeyStore,
    openAi: OpenAiService
) {
    val component: JComponent = JPanel(BorderLayout()).apply {
        val tabs = JTabbedPane()
//        tabs.addTab("Summary", SummaryTab(project, store, openAi).component)
//        tabs.addTab("Diff", DiffTab(store).component)
////        tabs.addTab("Timeline", TimelineTab(store).component)
        tabs.addTab("Kodi's Home", DashboardTab(store, openAi).component)
        tabs.addTab("Live Stats", LiveStatsTab(project, store, openAi).component)
        tabs.addTab("Settings", SettingsTab(store, apiKeyStore, openAi).component)
        add(tabs, BorderLayout.CENTER)
    }
}
