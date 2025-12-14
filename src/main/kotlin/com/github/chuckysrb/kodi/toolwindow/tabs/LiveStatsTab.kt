package com.github.chuckysrb.kodi.toolwindow.tabs

import com.github.chuckysrb.kodi.features.live.LiveStatsController
import com.github.chuckysrb.kodi.toolwindow.store.Store
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.IconLoader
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
import java.awt.image.BufferedImage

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

    // --- Mascot state ---
    private var hasStartedOnce = false
    private var isRunning = false

    private val kodiIdleIcon = safeScaleIcon(
        IconLoader.getIcon("/images/Kodi.png", javaClass),
        64
    )
    private val kodiSleepingIcon = safeScaleIcon(
        IconLoader.getIcon("/images/Kodi_sleeping.png", javaClass),
        64
    )
    private val kodiCodingIcon = safeScaleIcon(
        IconLoader.getIcon("/images/Kodi_koding.png", javaClass),
        64
    )

    private val kodiLabel = JLabel(kodiIdleIcon).apply {
        toolTipText = "Kodi is waiting. Press Start to begin."
        isVisible = true
    }

    private val bottomLeftMascot = JPanel(FlowLayout(FlowLayout.LEFT, 0, 0)).apply {
        isOpaque = false
        border = JBUI.Borders.emptyTop(8)
        isVisible = true
        add(kodiLabel)
    }

    private fun showIdleKodi() {
        kodiLabel.icon = kodiIdleIcon
        kodiLabel.toolTipText = "Kodi is waiting. Press Start to begin."
        kodiLabel.isVisible = true
        bottomLeftMascot.isVisible = true
    }

    private fun hideKodi() {
        kodiLabel.isVisible = false
        bottomLeftMascot.isVisible = false
    }

    private fun updateKodiForFocus(focusPct: Int) {
        if (!isRunning) return
        val sleeping = focusPct < 25
        kodiLabel.icon = if (sleeping) kodiSleepingIcon else kodiCodingIcon
        kodiLabel.toolTipText = if (sleeping) {
            "Focus is under 25% — Kodi is sleeping."
        } else {
            "Focus is above 25% — Kodi is coding."
        }
        kodiLabel.isVisible = true
        bottomLeftMascot.isVisible = true
    }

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
        val startButton = JButton("Start").apply {
            addActionListener {
                controller.start()
                hasStartedOnce = true
                isRunning = true
                updateKodiForFocus(store.get().liveFocusPct)
            }
        }
        val stopButton = JButton("Stop").apply {
            addActionListener {
                controller.stop()
                isRunning = false
                hideKodi()
            }
        }

        val buttons = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(startButton)
            add(stopButton)
        }
        add(buttons, BorderLayout.NORTH)

        // Cards panel
        val cards = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(
                card(
                    "Session", grid(
                        "Started" to lblStarted,
                        "Active" to lblActive,
                        "Idle" to lblIdle,
                        "Focus" to lblFocus
                    ), extra = focusBar
                )
            )

            add(Box.createVerticalStrut(8))

            add(
                card(
                    "Activity", grid(
                        "Edits" to lblEdits,
                        "Chars" to lblChars,
                        "Lines" to lblLines,
                    )
                )
            )
            add(Box.createVerticalStrut(8))
            add(heatmapCard)
        }

        val center = JPanel(BorderLayout()).apply {
            add(cards, BorderLayout.NORTH)
        }

        add(center, BorderLayout.CENTER)

        // Bottom-left corner content
        add(bottomLeftMascot, BorderLayout.SOUTH)
    }

    init {
        // Before Start is pressed for the first time, show Kodi.png
        showIdleKodi()

        store.subscribe { s ->
            SwingUtilities.invokeLater {
                lblStarted.text = s.liveStarted
                lblActive.text = s.liveActive
                lblIdle.text = s.liveIdle

                lblFocus.text = "${s.liveFocusPct}%"
                focusBar.value = s.liveFocusPct
                focusBar.string = "${s.liveFocusPct}%"

                // Mascot behavior:
                // - Before first Start: show idle Kodi.png
                // - While running: show sleeping (<25%) or coding (>=25%)
                // - After Stop: hidden (handled by Stop action), but also keep it hidden on updates
                if (!hasStartedOnce) {
                    showIdleKodi()
                } else if (isRunning) {
                    updateKodiForFocus(s.liveFocusPct)
                } else {
                    hideKodi()
                }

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

    private fun safeScaleIcon(icon: Icon, size: Int): Icon {
        val image = BufferedImage(icon.iconWidth, icon.iconHeight, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        icon.paintIcon(null, g, 0, 0)
        g.dispose()

        val newImg = image.getScaledInstance(size, size, Image.SCALE_SMOOTH)
        return ImageIcon(newImg)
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
