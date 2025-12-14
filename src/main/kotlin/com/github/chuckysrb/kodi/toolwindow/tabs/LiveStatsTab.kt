package com.github.chuckysrb.kodi.toolwindow.tabs

import com.github.chuckysrb.kodi.features.live.LiveStatsController
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.toolwindow.store.FileHeatEntry
import com.github.chuckysrb.kodi.toolwindow.store.Store
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.IconLoader
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.*
import java.awt.image.BufferedImage
import javax.swing.*
import javax.swing.border.CompoundBorder
import javax.swing.border.EmptyBorder

class LiveStatsTab(
    project: Project,
    private val store: Store,
    private val openAi: OpenAiService
) {
    private val controller = LiveStatsController(project, store)

    /* ---------- State ---------- */

    // Running mascot (visible while running)
    private var hasStartedOnce = false
    private var isRunning = false

    // AI Kodi (visible ONLY after Stop)
    private var aiShown = false

    /* ---------- Labels ---------- */

    private val lblStarted = JLabel("—")
    private val lblActive = JLabel("—")
    private val lblIdle = JLabel("—")
    private val lblFocus = JLabel("—")
    private val focusBar = JProgressBar(0, 100).apply { isStringPainted = true }

    private val lblEdits = JLabel("—")
    private val lblChars = JLabel("—")
    private val lblLines = JLabel("—")

    /* ---------- Running Kodi (Mascot while running) ---------- */

    private val kodiIdleIcon = safeScaleIcon(IconLoader.getIcon("/images/Kodi.png", javaClass), 64)
    private val kodiSleepingIcon = safeScaleIcon(IconLoader.getIcon("/images/Kodi_sleeping.png", javaClass), 64)
    private val kodiCodingIcon = safeScaleIcon(IconLoader.getIcon("/images/Kodi_koding.png", javaClass), 64)

    private val kodiRunLabel = JLabel(kodiIdleIcon).apply {
        toolTipText = "Kodi is waiting. Press Start to begin."
    }

    private val runningKodiPanel = JPanel(FlowLayout(FlowLayout.LEFT, 0, 0)).apply {
        isOpaque = false
        border = JBUI.Borders.emptyTop(8)
        add(kodiRunLabel)
    }

    private fun showIdleRunKodi() {
        kodiRunLabel.icon = kodiIdleIcon
        kodiRunLabel.toolTipText = "Kodi is waiting. Press Start to begin."
        runningKodiPanel.isVisible = true
    }

    private fun hideRunKodi() {
        runningKodiPanel.isVisible = false
    }

    private fun updateRunKodiForFocus(focusPct: Int) {
        if (!isRunning) return
        val sleeping = focusPct < 25
        kodiRunLabel.icon = if (sleeping) kodiSleepingIcon else kodiCodingIcon
        kodiRunLabel.toolTipText = if (sleeping) {
            "Focus is under 25% — Kodi is sleeping."
        } else {
            "Focus is above 25% — Kodi is coding."
        }
        runningKodiPanel.isVisible = true
    }

    /* ---------- Heatmap ---------- */

    private val heatModel = DefaultListModel<FileHeatEntry>()
    private val heatList = JList(heatModel).apply {
        visibleRowCount = 6
        cellRenderer = HeatmapRenderer()
    }
    private val heatmapCard = card("File heatmap", JBScrollPane(heatList))

    /* ---------- AI Kodi (after Stop) ---------- */

    private val aiArea = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        border = JBUI.Borders.empty(8)
        text = ""
    }

    private val kodiAiImage = JLabel().apply {
        val raw = ImageIcon(LiveStatsTab::class.java.getResource("/images/Kodi_glasses.png"))
        icon = ImageIcon(raw.image.getScaledInstance(64, 64, Image.SCALE_SMOOTH))
        verticalAlignment = SwingConstants.TOP
        border = JBUI.Borders.empty(8)
        toolTipText = "Kodi"
    }

    private val aiContent = JPanel(BorderLayout(8, 0)).apply {
        add(kodiAiImage, BorderLayout.WEST)
        add(JBScrollPane(aiArea), BorderLayout.CENTER)
    }

    private val aiCard = JPanel(BorderLayout()).apply {
        border = CompoundBorder(
            JBUI.Borders.customLine(
                JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground(),
                1
            ),
            EmptyBorder(8, 8, 8, 8)
        )
        add(aiContent, BorderLayout.CENTER)
        alignmentX = 0f
    }

    private val aiEmpty = JPanel().apply {
        isOpaque = false
        preferredSize = Dimension(0, 0)
        minimumSize = Dimension(0, 0)
        maximumSize = Dimension(Int.MAX_VALUE, 0)
    }

    private val aiSlot = JPanel(CardLayout()).apply {
        isOpaque = false
        alignmentX = 0f
        add(aiEmpty, "EMPTY")
        add(aiCard, "AI")
    }

    private val aiGap = Box.createVerticalStrut(8).apply { isVisible = false }

    private fun hideAiKodi() {
        if (!aiShown) return
        aiShown = false
        (aiSlot.layout as CardLayout).show(aiSlot, "EMPTY")
        aiGap.isVisible = false
        aiSlot.revalidate()
        aiSlot.repaint()
    }

    private fun showAiKodi() {
        if (aiShown) return
        aiShown = true
        (aiSlot.layout as CardLayout).show(aiSlot, "AI")
        aiGap.isVisible = true
        aiSlot.revalidate()
        aiSlot.repaint()
    }

    /* ---------- Scroll ---------- */

    private lateinit var scroll: JBScrollPane

    private fun scrollToBottom() {
        SwingUtilities.invokeLater {
            if (!::scroll.isInitialized) return@invokeLater
            scroll.verticalScrollBar.value = scroll.verticalScrollBar.maximum
        }
    }

    /* ---------- Main component ---------- */

    val component: JComponent = JPanel(BorderLayout()).apply {
        border = JBUI.Borders.empty(8)

        // Top buttons (FIXED: they now set state + toggle UI)
        val buttons = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(JButton("Start").apply {
                addActionListener {
                    hasStartedOnce = true
                    isRunning = true

                    // Running Kodi ON, AI Kodi OFF
                    showIdleRunKodi()
                    hideAiKodi()

                    // Clear AI insight from previous session
                    store.set { it.copy(liveAiInsight = "") }
                    aiArea.text = ""

                    heatmapCard.isVisible = true

                    controller.start()
                }
            })

            add(JButton("Stop").apply {
                addActionListener {
                    controller.stop()
                    isRunning = false

                    // Running Kodi OFF, AI Kodi ON
                    hideRunKodi()
                    showAiKodi()
                    aiArea.text = "Kodi is thinking… 🐨"

                    // keep heatmap visible (you can change to false if you want)
                    heatmapCard.isVisible = true

                    scrollToBottom()

                    val s = store.get()

                    Thread {
                        try {
                            val prompt = buildString {
                                appendLine("You are Kodi — a clever, warm, and heartfelt koala who helps developers build a healthy relationship with coding.")
                                appendLine("Write a short, supportive message with at most 3–4 gentle tips. Be concise, calming, and encouraging.")
                                appendLine("Do NOT overwhelm the user.")
                                appendLine()
                                appendLine("Session context:")
                                appendLine("- Active time: ${s.liveActive}")
                                appendLine("- Idle time: ${s.liveIdle}")
                                appendLine("- Focus: ${s.liveFocusPct}%")
                                appendLine("- Edits: ${s.liveEdits}")
                                appendLine("- Lines changed: +${s.liveLinesAdded} / -${s.liveLinesRemoved}")
                            }

                            val resp = openAi.generateText(prompt)

                            SwingUtilities.invokeLater {
                                store.set { it.copy(liveAiInsight = resp) }
                                aiArea.text = resp
                            }
                        } catch (e: Exception) {
                            SwingUtilities.invokeLater {
                                aiArea.text = "Kodi had trouble thinking: ${e.message}"
                            }
                        }
                    }.start()
                }
            })
        }
        add(buttons, BorderLayout.NORTH)

        // Scrollable cards
        val cards = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)

            // Session ALWAYS at top
            add(
                card(
                    "Session",
                    grid(
                        "Started" to lblStarted,
                        "Active" to lblActive,
                        "Idle" to lblIdle,
                        "Focus" to lblFocus
                    ),
                    extra = focusBar
                )
            )

            add(Box.createVerticalStrut(8))

            add(
                card(
                    "Activity",
                    grid(
                        "Edits" to lblEdits,
                        "Chars" to lblChars,
                        "Lines" to lblLines
                    )
                )
            )

            add(Box.createVerticalStrut(8))
            add(heatmapCard)

            // Bottom area: running Kodi (when running) + AI Kodi (after stop)
            add(Box.createVerticalStrut(12))
            add(runningKodiPanel)
            add(aiSlot)
            add(aiGap)
        }

        scroll = JBScrollPane(cards).apply {
            verticalScrollBarPolicy = ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED
            horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
            border = null
        }

        add(scroll, BorderLayout.CENTER)
    }

    init {
        // Initial visibility
        runningKodiPanel.isVisible = true
        showIdleRunKodi()

        (aiSlot.layout as CardLayout).show(aiSlot, "EMPTY")
        aiGap.isVisible = false
        aiShown = false

        store.subscribe { s ->
            SwingUtilities.invokeLater {
                // Labels
                lblStarted.text = s.liveStarted
                lblActive.text = s.liveActive
                lblIdle.text = s.liveIdle

                lblFocus.text = "${s.liveFocusPct}%"
                focusBar.value = s.liveFocusPct
                focusBar.string = "${s.liveFocusPct}%"

                lblEdits.text = s.liveEdits.toString()
                lblChars.text = "+${s.liveCharsInserted} / -${s.liveCharsDeleted}"
                lblLines.text = "+${s.liveLinesAdded} / -${s.liveLinesRemoved}"

                // Heatmap
                heatModel.removeAllElements()
                s.liveHeatmap.forEach { heatModel.addElement(it) }

                // Running Kodi behavior
                if (!hasStartedOnce) {
                    showIdleRunKodi()
                } else if (isRunning) {
                    updateRunKodiForFocus(s.liveFocusPct)
                } else {
                    hideRunKodi()
                }

                // AI Kodi text updates only when shown (after Stop)
                if (!isRunning && s.liveAiInsight.isNotBlank() && aiShown) {
                    aiArea.text = s.liveAiInsight
                }
            }
        }
    }

    /* ---------- UI helpers ---------- */

    private fun card(title: String, content: JComponent, extra: JComponent? = null): JComponent =
        JPanel(BorderLayout()).apply {
            border = CompoundBorder(
                JBUI.Borders.customLine(
                    JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground(),
                    1
                ),
                EmptyBorder(8, 8, 8, 8)
            )
            add(JLabel(title).apply { font = font.deriveFont(Font.BOLD) }, BorderLayout.NORTH)
            add(content, BorderLayout.CENTER)
            if (extra != null) add(extra, BorderLayout.SOUTH)
            alignmentX = 0f
        }

    private fun grid(vararg rows: Pair<String, JLabel>): JComponent =
        JPanel(GridLayout(rows.size, 2, 8, 4)).apply {
            rows.forEach { (k, v) ->
                add(JLabel("$k:"))
                add(v)
            }
        }

    private fun safeScaleIcon(icon: Icon, size: Int): Icon {
        val w = icon.iconWidth.coerceAtLeast(1)
        val h = icon.iconHeight.coerceAtLeast(1)
        val image = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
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
            val total = (0 until heatModel.size()).sumOf { heatModel[it].editedLines }.coerceAtLeast(1)
            val ratio = value.editedLines.toDouble() / total

            val panel = object : JPanel(BorderLayout()) {
                override fun paintComponent(g: Graphics) {
                    super.paintComponent(g)
                    (g as Graphics2D).apply {
                        composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.22f)
                        color = UIUtil.getListSelectionBackground(false)
                        fillRect(0, 0, (width * ratio).toInt(), height)
                    }
                }
            }

            panel.border = JBUI.Borders.empty(6, 8)
            panel.background = UIUtil.getListBackground()
            panel.add(JLabel(value.fileName), BorderLayout.WEST)
            return panel
        }
    }
}
