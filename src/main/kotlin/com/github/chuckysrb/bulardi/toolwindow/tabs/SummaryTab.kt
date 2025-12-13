package com.github.chuckysrb.bulardi.toolwindow.tabs

import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.github.chuckysrb.bulardi.services.llm.LlmRequest
import com.github.chuckysrb.bulardi.services.llm.OpenAiService
import com.github.chuckysrb.bulardi.toolwindow.store.Store
import java.awt.BorderLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.SwingUtilities

class SummaryTab(
    private val project: Project,
    private val store: Store,
    private val openAi: OpenAiService
) {
    // ✅ Class field, always in scope
    private val summaryArea = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        text = "Press 'Test OpenAI' to verify your key + integration."
    }

    val component: JComponent = JPanel(BorderLayout()).apply {
        add(JBScrollPane(summaryArea), BorderLayout.CENTER)

        val testBtn = JButton("Test OpenAI").apply {
            addActionListener {
                store.set { it.copy(status = "Calling OpenAI...", lastSummary = "") }
                summaryArea.text = "Calling OpenAI..."

                Thread {
                    val resp = openAi.chat(
                        LlmRequest(
                            model = "gpt-4.1-mini",
                            userMessage = "In 2 bullets, describe what this plugin might do: session summary from code diffs."
                        )
                    )

                    SwingUtilities.invokeLater {
                        store.set { it.copy(status = "Ready", lastSummary = resp.text) }
                        summaryArea.text = resp.text
                    }
                }.start()
            }
        }

        add(testBtn, BorderLayout.SOUTH)
    }

    init {
        store.subscribe { state ->
            if (state.lastSummary.isNotBlank()) {
                summaryArea.text = state.lastSummary
            }
        }
    }
}
