package com.github.chuckysrb.kodi.toolwindow.tabs

import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.services.settings.ApiKeyStore
import com.github.chuckysrb.kodi.toolwindow.store.Store
import java.awt.BorderLayout
import javax.swing.*

class SettingsTab(
    private val store: Store,
    private val apiKeyStore: ApiKeyStore,
    private val openAi: OpenAiService,
) {
    private val status = JLabel("API key: not set")
    private val field = JBTextField().apply { toolTipText = "Paste OpenAI API key here (stored locally)" }
    private val testPromptLabel = JLabel("Enter Test Prompt:")
    private val testPrompt = JBTextField().apply {
        toolTipText = "Enter a test prompt"
    }
    private val outputArea = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        text = "Result will appear here."
    }

    val component: JComponent = JPanel(BorderLayout()).apply {
        val top = JPanel(BorderLayout()).apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(status)
            add(field)
            add(testPromptLabel)
            add(testPrompt)
        }
        add(top, BorderLayout.NORTH)

        add(JScrollPane(outputArea), BorderLayout.CENTER)

        val save = JButton("Save API Key + Test").apply {
            addActionListener {
                val key = field.text.trim()
                apiKeyStore.set(key)

                status.text = "Calling OpenAI..."
                outputArea.text = "Calling OpenAI..."

                Thread {
                    try {
                        val text = openAi.generateText(testPrompt.text.trim())//openAi.generateText("Tell me a few sentences about Abraham Lincoln.")
                        SwingUtilities.invokeLater {
                            status.text = "Ready"
                            outputArea.text = text
                        }
                    } catch (t: Throwable) {
                        SwingUtilities.invokeLater {
                            status.text = "Error"
                            outputArea.text = "OpenAI call failed: ${t.message ?: t.javaClass.simpleName}"
                        }
                    }
                }.start()
            }
        }
        add(save, BorderLayout.SOUTH)
    }

    init {
//        store.subscribe { s -> status.text = s.apiKeyStatus }
    }
}
