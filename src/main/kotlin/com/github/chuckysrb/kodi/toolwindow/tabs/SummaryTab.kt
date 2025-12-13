//package com.github.chuckysrb.kodi.toolwindow.tabs
//
//import com.github.chuckysrb.kodi.services.FileScrapper
//import com.github.chuckysrb.kodi.services.SessionSummarization
//import com.intellij.openapi.project.Project
//import com.intellij.ui.components.JBScrollPane
//import com.intellij.ui.components.JBTextArea
//import com.github.chuckysrb.kodi.services.llm.LlmRequest
//import com.github.chuckysrb.kodi.services.llm.OpenAiService
//import com.github.chuckysrb.kodi.toolwindow.store.Store
//import java.awt.BorderLayout
//import javax.swing.JButton
//import javax.swing.JComponent
//import javax.swing.JPanel
//import javax.swing.SwingUtilities
//import com.intellij.ui.components.JBTextField
//import java.awt.FlowLayout
//import com.github.chuckysrb.kodi.model.SessionChangeNode
//class SummaryTab(
//    private val project: Project,
//    private val store: Store,
//    private val openAi: OpenAiService,
//) {
//    // ✅ Class field, always in scope
//    private val fileScrapper: FileScrapper = FileScrapper()
//    private val sessionSummarization = SessionSummarization(fileScrapper = fileScrapper, openAi = openAi)
//
//    private val summaryArea = JBTextArea().apply {
//        isEditable = false
//        lineWrap = true
//        wrapStyleWord = true
//        text = "Press 'Test OpenAI' to verify your key + integration."
//    }
//
//    private val pathField = JBTextField().apply {
//        toolTipText = "Absolute or relative file path"
//    }
//
//    val component: JComponent = JPanel(BorderLayout()).apply {
//        /* ---------- TOP PANEL (path + button) ---------- */
//        val topPanel = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
//            add(pathField)
//
//            val loadBtn = JButton("Load first 15 lines").apply {
//                addActionListener {
//                    val path = pathField.text.trim()
//                    if (path.isEmpty()) {
//                        summaryArea.text = "Please enter a file path."
//                        return@addActionListener
//                    }
//
//                    summaryArea.text = "Reading file..."
//
//                    Thread {
//                        try {
//                            val fileCode = fileScrapper.extract(path)
//                            val preview = fileCode.lines
//                                .take(15)
//                                .joinToString("\n") {
//                                    "[${it.index}] ${it.text}"
//                                }
//
//                            SwingUtilities.invokeLater {
//                                summaryArea.text =
//                                    if (preview.isBlank()) "File is empty."
//                                    else preview
//                            }
//                        } catch (e: Exception) {
//                            SwingUtilities.invokeLater {
//                                summaryArea.text = "Error: ${e.message}"
//                            }
//                        }
//                    }.start()
//                }
//            }
//
//            add(loadBtn)
//        }
//
//        add(topPanel, BorderLayout.NORTH)
//        add(JBScrollPane(summaryArea), BorderLayout.CENTER)
//
//        /* ---------- EXISTING  BUTTON ---------- */
//        val summarizeBtn = JButton("Summarize session").apply {
//            addActionListener {
//                summaryArea.text = "Summarizing session..."
//
//                val fallbackPath =
//                    pathField.text.trim().ifEmpty {
//                        "C:\\Luka\\HackatonJetBrain2025\\bulardi\\src\\main\\kotlin\\com\\github\\chuckysrb\\kodi\\toolwindow\\tabs\\SummaryTab.kt"
//                    }
//
//                // Dummy data: newest -> oldest
//                val dummyChanges = listOf(
//                    SessionChangeNode(
//                        fileUrl = fallbackPath,
//                        linesChanged = intArrayOf(10, 11, 12)
//                    ),
//                    SessionChangeNode(
//                        fileUrl = fallbackPath,
//                        linesChanged = intArrayOf(20, 21)
//                    )
//                )
//
//                Thread {
//                    try {
//                        val summary = sessionSummarization.summarize(dummyChanges)
//                        SwingUtilities.invokeLater {
//                            summaryArea.text = summary
//                        }
//                    } catch (e: Exception) {
//                        SwingUtilities.invokeLater {
//                            summaryArea.text = "Error: ${e.message}"
//                        }
//                    }
//                }.start()
//            }
//        }
//        add(summarizeBtn, BorderLayout.SOUTH)
//
//    }
//
//    init {
//        store.subscribe { state ->
//            if (state.lastSummary.isNotBlank()) {
//                summaryArea.text = state.lastSummary
//            }
//        }
//    }
//}
