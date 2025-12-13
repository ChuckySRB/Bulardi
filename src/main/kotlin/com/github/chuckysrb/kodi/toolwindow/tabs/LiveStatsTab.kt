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
import com.github.chuckysrb.kodi.toolwindow.store.FileHeatEntry
import com.intellij.util.ui.UIUtil
import java.awt.*

class LiveStatsTab(
    project: Project,
    private val store: Store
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
    private val heatModel = DefaultListModel<FileHeatEntry>()
    private val heatList = JList(heatModel).apply {
        visibleRowCount = 6
        cellRenderer = HeatmapRenderer()
    }
    val heatmapCard = card("File heatmap", JBScrollPane(heatList))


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
            )))
            add(Box.createVerticalStrut(8))
            add(heatmapCard)
        }

        val center = JPanel(BorderLayout()).apply {
            add(cards, BorderLayout.NORTH)
        }

        add(center, BorderLayout.CENTER)
    }



    init {
        store.subscribe { s ->
            SwingUtilities.invokeLater {
                lblStarted.text = s.liveStarted
                lblActive.text = s.liveActive
                lblIdle.text = s.liveIdle

                lblFocus.text = "${s.liveFocusPct}%"
                focusBar.value = s.liveFocusPct
                focusBar.string = "${s.liveFocusPct}%"

                lblEdits.text = s.liveEdits.toString()
                lblChars.text = "+${s.liveCharsInserted} / -${s.liveCharsDeleted}"
                lblLines.text = "+${s.liveLinesAdded} / -${s.liveLinesRemoved}"

                // Heatmap refresh
                heatModel.removeAllElements()
                s.liveHeatmap.forEach { heatModel.addElement(it) }

                if (s.liveAiInsight.isNotBlank()) {
                    aiArea.text = s.liveAiInsight
                }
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

    private inner class HeatmapRenderer : ListCellRenderer<FileHeatEntry> {
        override fun getListCellRendererComponent(
            list: JList<out FileHeatEntry>,
            value: FileHeatEntry,
            index: Int,
            isSelected: Boolean,
            cellHasFocus: Boolean
        ): Component {
            val total = (0 until heatModel.size()).sumOf { heatModel.get(it).editedLines }.coerceAtLeast(1)
            val ratio = value.editedLines.toDouble() / total.toDouble()

            val panel = object : JPanel(BorderLayout()) {
                override fun paintComponent(g: Graphics) {
                    super.paintComponent(g)
                    val g2 = g.create() as Graphics2D
                    try {
                        val w = (width * ratio).toInt().coerceIn(0, width)

                        val fill = if (isSelected)
                            UIUtil.getListSelectionBackground(true)
                        else
                            UIUtil.getListSelectionBackground(false) // good accent-ish color even when not selected

                        g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, if (isSelected) 0.35f else 0.22f)
                        g2.color = fill
                        g2.fillRect(0, 0, w, height)
                    } finally {
                        g2.dispose()
                    }
                }
            }

            panel.border = JBUI.Borders.empty(6, 8)
            panel.isOpaque = true
            panel.background = if (isSelected) UIUtil.getListSelectionBackground(true) else UIUtil.getListBackground()
            panel.accessibleContext.accessibleName = "File heatmap row"
            panel.accessibleContext.accessibleDescription = "Shows contribution bar for ${value.fileName}"


            val left = JLabel(value.fileName)

            panel.add(left, BorderLayout.WEST)
            return panel
        }
    }
}
