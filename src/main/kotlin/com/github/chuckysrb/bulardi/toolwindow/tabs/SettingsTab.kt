package com.github.chuckysrb.bulardi.toolwindow.tabs

import com.intellij.ui.components.JBTextField
import com.github.chuckysrb.bulardi.services.llm.OpenAiService
import com.github.chuckysrb.bulardi.services.settings.ApiKeyStore
import com.github.chuckysrb.bulardi.toolwindow.store.Store
import java.awt.BorderLayout
import javax.swing.*

class SettingsTab(
    private val store: Store,
    private val apiKeyStore: ApiKeyStore,
    private val openAi: OpenAiService
) {
    private val status = JLabel("API key: not set")
    private val field = JBTextField().apply { toolTipText = "Paste OpenAI API key here (stored locally)" }

    val component: JComponent = JPanel(BorderLayout()).apply {
        val top = JPanel(BorderLayout()).apply {
            add(status, BorderLayout.NORTH)
            add(field, BorderLayout.CENTER)
        }
        add(top, BorderLayout.NORTH)

        val save = JButton("Save API Key").apply {
            addActionListener {
                apiKeyStore.set(field.text)
                val ok = openAi.hasKey()
                store.set { it.copy(apiKeyStatus = if (ok) "API key: set ✅" else "API key: not set") }
            }
        }
        add(save, BorderLayout.SOUTH)
    }

    init {
        // Show current status
        store.subscribe { s -> status.text = s.apiKeyStatus }
    }
}
