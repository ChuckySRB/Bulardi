package com.github.chuckysrb.kodi.toolwindow.tabs

import com.github.chuckysrb.kodi.features.live.LiveStatsController
import com.github.chuckysrb.kodi.services.llm.LlmRequest
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.toolwindow.store.Store
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.FlowLayout
import javax.swing.*
import javax.swing.border.CompoundBorder
import javax.swing.border.EmptyBorder
import com.intellij.openapi.application.ApplicationManager

class LiveStatsTab(
    project: Project,
    private val store: Store,
    private val openAi: OpenAiService
) {
    private val controller = LiveStatsController(project, store)

    // “Card” labels
    private val lblStarted = JLabel("—")
    private val lblActive = JLabel("—")
    private val lblIdle = JLabel("—")
    private val lblFocus = JLabel("—")
    private val focusBar = JProgressBar(0, 100).apply { value = 0; isStringPainted = true }

    private val lblEdits = JLabel("—")
    private val lblChars = JLabel("—")
    private val lblLines = JLabel("—")
    private val lblFiles = JLabel("—")
    private val lblTopFile = JLabel("—")
    private val lblLastFile = JLabel("—")

    private val detailsArea = JBTextArea().apply {
        isEditable = false
        lineWrap = false
        border = JBUI.Borders.empty(8)
        text = "Live stats not started."
        font = JBUI.Fonts.create("JetBrains Mono", 12)
    }

    private val aiArea = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        border = JBUI.Borders.empty(8)
        text = ""
    }

    val component: JComponent = JPanel(BorderLayout()).apply {
        border = JBUI.Borders.empty(8)

        // Top buttons
        val buttons = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(JButton("Start").apply { addActionListener { controller.start() } })
            add(JButton("Stop").apply { addActionListener { controller.stop() } })
            add(JButton("AI Insight").apply {
                addActionListener {
                    val snap = controller.currentSnapshot()
                    if (snap == null) {
                        aiArea.text = "Start Live Stats first."
                        return@addActionListener
                    }
                    aiArea.text = "Calling OpenAI…"
                    store.set { it.copy(status = "Calling OpenAI…", liveAiInsight = "") }

                    Thread {
                        val prompt = buildString {
                            appendLine("You are a coding session coach. Interpret these stats in a helpful, non-judgmental way.")
                            appendLine("Return:")
                            appendLine("- Session type (one phrase)")
                            appendLine("- 3 bullets of insights")
                            appendLine("- 2 suggested next steps")
                            appendLine()
                            appendLine("STATS:")
                            appendLine(store.get().liveStatsText)
                        }

                        val resp = openAi.chat(LlmRequest(model = "gpt-4.1-mini", userMessage = prompt))

                        SwingUtilities.invokeLater {
                            store.set { it.copy(status = "Ready", liveAiInsight = resp.text) }
                            aiArea.text = resp.text
                        }
                    }.start()
                }
            })
        }
        add(buttons, BorderLayout.NORTH)

        // Cards panel
        val cards = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(card("Session", grid(
                "Started" to lblStarted,
                "Active" to lblActive,
                "Idle" to lblIdle,
                "Focus" to lblFocus
            ), extra = focusBar))

            add(Box.createVerticalStrut(8))

            add(card("Activity", grid(
                "Edits" to lblEdits,
                "Chars" to lblChars,
                "Lines" to lblLines,
                "Files" to lblFiles,
                "Top file" to lblTopFile,
                "Last file" to lblLastFile
            )))
        }

        val details = card("Details", JBScrollPane(detailsArea))
        val ai = card("AI Interpretation", JBScrollPane(aiArea))

        val center = JPanel(BorderLayout()).apply {
            add(cards, BorderLayout.NORTH)
            add(details, BorderLayout.CENTER)
            add(ai, BorderLayout.SOUTH)
        }

        add(center, BorderLayout.CENTER)
    }

    init {
        store.subscribe { s ->
            ApplicationManager.getApplication().invokeLater {
                if (!detailsArea.isDisplayable) return@invokeLater

                if (detailsArea.text != s.liveStatsText) {
                    detailsArea.text = s.liveStatsText
                }

                if (s.liveAiInsight.isNotBlank() && aiArea.text != s.liveAiInsight) {
                    aiArea.text = s.liveAiInsight
                }

                updateCardsFromText(s.liveStatsText)
            }
        }
    }

    private fun card(title: String, content: JComponent, extra: JComponent? = null): JComponent {
        val panel = JPanel(BorderLayout()).apply {
            border = CompoundBorder(
                JBUI.Borders.customLine(JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground(), 1),
                EmptyBorder(8, 8, 8, 8)
            )
            add(JLabel(title).apply { font = font.deriveFont(font.style or java.awt.Font.BOLD) }, BorderLayout.NORTH)
            add(content, BorderLayout.CENTER)
            if (extra != null) add(extra, BorderLayout.SOUTH)
        }
        panel.alignmentX = 0f
        return panel
    }

    private fun grid(vararg rows: Pair<String, JLabel>): JComponent {
        val p = JPanel(java.awt.GridLayout(rows.size, 2, 8, 4))
        rows.forEach { (k, v) ->
            p.add(JLabel("$k:"))
            p.add(v)
        }
        return p
    }

    private fun updateCardsFromText(text: String) {
        // Very simple extraction from the formatted lines.
        fun find(prefix: String): String? =
            text.lineSequence().firstOrNull { it.startsWith(prefix) }?.substringAfter(prefix)?.trim()

        lblStarted.text = find("Session started:") ?: "—"

        val activeLine = text.lineSequence().firstOrNull { it.startsWith("Active:") }
        if (activeLine != null) {
            // Active: 00:53   Idle: 00:00   Focus: 100%
            val parts = activeLine.split(Regex("\\s+")).filter { it.isNotBlank() }
            lblActive.text = parts.getOrNull(1) ?: "—"
            lblIdle.text = parts.getOrNull(3) ?: "—"
            lblFocus.text = parts.getOrNull(5) ?: "—"

            val pct = parts.getOrNull(5)?.replace("%", "")?.toIntOrNull()
            if (pct != null) {
                focusBar.value = pct
                focusBar.string = "$pct%"
            }
        }

        lblEdits.text = find("Edits:")?.substringBefore("Undo:")?.trim() ?: "—"
        lblChars.text = find("Chars") ?: "—"
        lblLines.text = find("Lines") ?: "—"
        val filesLine = text.lineSequence().firstOrNull { it.startsWith("Files touched:") }
        lblFiles.text = filesLine ?: "—"

        lblTopFile.text = find("Top file:") ?: "—"
        lblLastFile.text = find("Last file:") ?: "—"
    }
}
