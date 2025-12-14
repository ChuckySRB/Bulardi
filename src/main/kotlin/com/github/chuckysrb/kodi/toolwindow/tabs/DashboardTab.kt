package com.github.chuckysrb.kodi.toolwindow.tabs

import com.github.chuckysrb.kodi.toolwindow.store.Store
import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.util.IconLoader
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import javax.swing.*

class DashboardTab(private val store: Store, private val openAiService: OpenAiService? = null) {
    
    private val LOG = Logger.getInstance(DashboardTab::class.java)

    // --- 1. LOAD IMAGES ---
    private val iconWaveRaw = IconLoader.getIcon("/images/Kodi_wave.png", javaClass)
    private val iconSleepRaw = IconLoader.getIcon("/images/Kodi_sleeping.png", javaClass)
    private val iconGlassesRaw = IconLoader.getIcon("/images/Kodi_glasses.png", javaClass)

    // Scale to 80x80 px
    private val iconWave = safeScaleIcon(iconWaveRaw, 80)
    private val iconSleep = safeScaleIcon(iconSleepRaw, 80)
    private val iconGlasses = safeScaleIcon(iconGlassesRaw, 80)

    // --- 2. UI COMPONENTS ---
    private val mascotLabel = JLabel(iconWave).apply {
        toolTipText = "Click to wake up!"
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent?) {
                setMascotMood(KodiMood.GLASSES)
                animateText("Hey! I'm ready. 🐨💻\nGive me a second to look at the code...")
            }
        })
    }

    private val speechTextArea = JBTextArea().apply {
        isEditable = false
        isOpaque = false
        wrapStyleWord = true
        lineWrap = true
        font = JBFont.h3()
        foreground = JBColor.foreground()
        border = JBUI.Borders.empty(5)
    }

    private val bubblePanel = JPanel(BorderLayout()).apply {
        background = JBColor.namedColor("ToolTip.background", JBColor.WHITE)
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(JBColor.GRAY, 1, true),
            JBUI.Borders.empty(10)
        )
        add(speechTextArea, BorderLayout.CENTER)
    }

    // History display for development
    private val historyTextArea = JBTextArea().apply {
        isEditable = false
        font = Font("Courier New", Font.PLAIN, 10)
        foreground = JBColor.foreground()
        background = JBColor.namedColor("EditorPane.background", JBColor.WHITE)
        lineWrap = true
        wrapStyleWord = true
        text = "Click 'Show History' to see session history...\n\nEvents will appear here as you edit files."
    }

    private val historyScrollPane = JScrollPane(historyTextArea).apply {
        preferredSize = Dimension(400, 300)
        minimumSize = Dimension(300, 150)
    }

    // --- 3. ANIMATION ---
    private var typeTimer: Timer? = null

    fun animateText(fullText: String) {
        typeTimer?.stop()
        speechTextArea.text = ""
        var charIndex = 0
        typeTimer = Timer(30) {
            if (charIndex < fullText.length) {
                speechTextArea.append(fullText[charIndex].toString())
                charIndex++
            } else {
                (it.source as Timer).stop()
            }
        }
        typeTimer?.start()
    }

    val captureButton = JButton("Analyze Work").apply {
        addActionListener {
            val project = com.intellij.openapi.project.ProjectManager.getInstance().openProjects.firstOrNull()
            project?.let { proj ->
                val anchorService = proj.getService(com.github.chuckysrb.kodi.features.anchor.AnchorService::class.java)
                anchorService.captureState()
                animateText("Scanning your changes... 🕵️‍♂️")
            }
        }
    }

    val showHistoryButton = JButton("📊 Show History").apply {
        addActionListener {
            val project = com.intellij.openapi.project.ProjectManager.getInstance().openProjects.firstOrNull()
            project?.let { proj ->
                // Explicitly initialize SessionRecorderService if not already initialized
                try {
                    val sessionRecorder = proj.getService(com.github.chuckysrb.kodi.services.SessionRecorderService::class.java)
                    LOG.info("SessionRecorderService obtained: $sessionRecorder")
                } catch (e: Exception) {
                    LOG.error("Failed to get SessionRecorderService", e)
                }
                
                val state = store.get()
                val eventCount = state.sessionHistory.size
                
                val debugInfo = """
                    === DEBUG INFO ===
                    Events recorded: $eventCount
                    
                """.trimIndent()
                
                val formatted = com.github.chuckysrb.kodi.services.SessionHistoryFormatter.formatHistoryForAI(state.sessionHistory)
                val cleanFormatted = sanitizeContent(formatted)
                val fullText = debugInfo + cleanFormatted
                historyTextArea.text = fullText
                
                // Also log to console
                LOG.info("=== SESSION HISTORY (Count: $eventCount) ===\n$fullText")
            }
        }
    }

    val summarizeButton = JButton("✨ AI Summarize").apply {
        addActionListener {
            animateText("Analyzing your work... 🤖")
            
            val state = store.get()
            if (state.sessionHistory.isEmpty()) {
                animateText("No recorded activities! Start working... 👀")
                return@addActionListener
            }
            
            if (openAiService == null) {
                animateText("⚠️ OpenAI is not configured.\nCheck API key in Settings!")
                return@addActionListener
            }
            
            try {
                // Run in background thread to avoid blocking UI
                Thread {
                    try {
                        val prompt = openAiService.generatePrompt(
                            userName = System.getProperty("user.name") ?: "Developer",
                            timeAwayMinutes = 0L,
                            sessionHistory = state.sessionHistory,
                            gitDiff = state.lastDiffText
                        )
                        
                        val summary = openAiService.generateText(prompt)
                        
                        SwingUtilities.invokeLater {
                            setMascotMood(KodiMood.GLASSES)
                            val cleanSummary = sanitizeContent(summary)
                            animateText(cleanSummary)
                            historyTextArea.text = "=== AI SUMMARY ===\n\n$cleanSummary"
                            LOG.info("OpenAI Summary: $cleanSummary")
                        }
                    } catch (e: Exception) {
                        SwingUtilities.invokeLater {
                            setMascotMood(KodiMood.SLEEP)
                            animateText("❌ Analysis error:\n${e.message}")
                            LOG.error("OpenAI Error", e)
                        }
                    }
                }.start()
            } catch (e: Exception) {
                LOG.error("Summarize button error", e)
            }
        }
    }

    // --- 4. LAYOUT ---
    val component: JComponent = JPanel(GridBagLayout()).apply {
        background = UIUtil.getPanelBackground()
        border = JBUI.Borders.empty(15)

        val gbc = GridBagConstraints()

        // Коди лево + Текст десно (top section)
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0
        gbc.anchor = GridBagConstraints.NORTHWEST
        gbc.insets = JBUI.insetsRight(15)
        add(mascotLabel, gbc)

        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 1.0
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.anchor = GridBagConstraints.CENTER
        add(bubblePanel, gbc)

        // Buttons
        gbc.gridx = 1; gbc.gridy = 1; gbc.weightx = 1.0
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.insets = JBUI.insetsTop(10)
        val buttonPanel = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            background = UIUtil.getPanelBackground()
//            add(captureButton)
//            add(showHistoryButton)
            add(summarizeButton)
        }
        add(buttonPanel, gbc)

        // History display (bottom section)
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2
        gbc.weightx = 1.0; gbc.weighty = 1.0
        gbc.fill = GridBagConstraints.BOTH
        gbc.insets = JBUI.insetsTop(15)
        add(historyScrollPane, gbc)
    }

    init {
        animateText("Hello! I'm Kodi.\nI'm here to remember where we left off.")
        setMascotMood(KodiMood.WAVE)
    }

    // --- HELPER FUNCTIONS ---

    /**
     * Removes internal IntelliJ artifacts from code.
     */
    private fun sanitizeContent(content: String): String {
        return content
            .replace("IntellijIdeaRulezzz", "")
            .replace("IntellijIdeaRulezzz ", "")
            .replace(Regex("IntellijIdeaRulezzz\\w*"), "")
    }

    fun setMascotMood(mood: KodiMood) {
        mascotLabel.icon = when (mood) {
            KodiMood.WAVE -> iconWave
            KodiMood.SLEEP -> iconSleep
            KodiMood.GLASSES -> iconGlasses
        }
        mascotLabel.repaint()
    }

    // ✅ SAFE ICON SCALING
    private fun safeScaleIcon(icon: Icon, size: Int): Icon {
        // 1. Create empty image
        val image = BufferedImage(icon.iconWidth, icon.iconHeight, BufferedImage.TYPE_INT_ARGB)
        // 2. Draw icon on it (works for any icon type)
        val g = image.createGraphics()
        icon.paintIcon(null, g, 0, 0)
        g.dispose()

        // 3. Scale the image
        val newImg = image.getScaledInstance(size, size, Image.SCALE_SMOOTH)

        // 4. Return as ImageIcon
        return ImageIcon(newImg)
    }

    enum class KodiMood { WAVE, SLEEP, GLASSES }
}