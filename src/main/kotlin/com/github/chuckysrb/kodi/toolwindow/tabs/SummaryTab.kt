package com.github.chuckysrb.kodi.toolwindow.tabs

import com.github.chuckysrb.kodi.services.FileScrapper
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.github.chuckysrb.kodi.services.llm.LlmRequest
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.toolwindow.store.Store
import java.awt.BorderLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.SwingUtilities
import com.intellij.ui.components.JBTextField
import java.awt.FlowLayout
class SummaryTab(
    private val project: Project,
    private val store: Store,
    private val openAi: OpenAiService,
) {
    // ✅ Class field, always in scope
    private val fileScrapper: FileScrapper = FileScrapper()

    private val summaryArea = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        text = "Press 'Test OpenAI' to verify your key + integration."
    }

    private val pathField = JBTextField().apply {
        toolTipText = "Absolute or relative file path"
    }

    val component: JComponent = JPanel(BorderLayout()).apply {
        /* ---------- TOP PANEL (path + button) ---------- */
        val topPanel = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(pathField)

            val loadBtn = JButton("Load first 15 lines").apply {
                addActionListener {
                    val path = pathField.text.trim()
                    if (path.isEmpty()) {
                        summaryArea.text = "Please enter a file path."
                        return@addActionListener
                    }

                    summaryArea.text = "Reading file..."

                    Thread {
                        try {
                            val fileCode = fileScrapper.extract(path)
                            val preview = fileCode.lines
                                .take(15)
                                .joinToString("\n") {
                                    "[${it.index}] ${it.text}"
                                }

                            SwingUtilities.invokeLater {
                                summaryArea.text =
                                    if (preview.isBlank()) "File is empty."
                                    else preview
                            }
                        } catch (e: Exception) {
                            SwingUtilities.invokeLater {
                                summaryArea.text = "Error: ${e.message}"
                            }
                        }
                    }.start()
                }
            }

            add(loadBtn)
        }

        add(topPanel, BorderLayout.NORTH)
        add(JBScrollPane(summaryArea), BorderLayout.CENTER)

        /* ---------- EXISTING  BUTTON ---------- */
        val testBtn = JButton("Give Summary(Currently hardcoded prompt)").apply {
            addActionListener {
                store.set { it.copy(status = "Calling OpenAI...", lastSummary = "") }
                summaryArea.text = "Calling OpenAI..."

                Thread {
                    val resp = openAi.generateText(
                        "In 2 bullets, describe what this plugin might do: session summary from code diffs."
                        )


                    SwingUtilities.invokeLater {
                        store.set { it.copy(status = "Ready", lastSummary = resp) }
                        summaryArea.text = resp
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
