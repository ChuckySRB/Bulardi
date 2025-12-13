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

    // --- 1. УЧИТАВАЊЕ СЛИКА ---
    private val iconWaveRaw = IconLoader.getIcon("/images/Kodi_wave.png", javaClass)
    private val iconSleepRaw = IconLoader.getIcon("/images/Kodi_sleeping.png", javaClass)
    private val iconGlassesRaw = IconLoader.getIcon("/images/Kodi_glasses.png", javaClass)

    // Скалирање на 80x80 px
    private val iconWave = safeScaleIcon(iconWaveRaw, 80)
    private val iconSleep = safeScaleIcon(iconSleepRaw, 80)
    private val iconGlasses = safeScaleIcon(iconGlassesRaw, 80)

    // --- 2. UI КОМПОНЕНТЕ ---
    private val mascotLabel = JLabel(iconWave).apply {
        toolTipText = "Click to wake up!"
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent?) {
                setMascotMood(KodiMood.GLASSES)
                animateText("Хеј! Спреман сам. 🐨💻\nДај ми секунд да погледам код...")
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
        text = "Click 'Prikaži Istoriju' to see session history...\n\nEvents will appear here as you edit files."
    }

    private val historyScrollPane = JScrollPane(historyTextArea).apply {
        preferredSize = Dimension(400, 300)
        minimumSize = Dimension(300, 150)
    }

    // --- 3. АНИМАЦИЈА ---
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

    val captureButton = JButton("Analiziraj rad").apply {
        addActionListener {
            val project = com.intellij.openapi.project.ProjectManager.getInstance().openProjects.firstOrNull()
            project?.let { proj ->
                val anchorService = proj.getService(com.github.chuckysrb.kodi.features.anchor.AnchorService::class.java)
                anchorService.captureState()
                animateText("Skeniram tvoje izmene... 🕵️‍♂️")
            }
        }
    }

    val showHistoryButton = JButton("📊 Prikaži Istoriju").apply {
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
                val fullText = debugInfo + formatted
                historyTextArea.text = fullText
                
                // Also log to console
                LOG.info("=== SESSION HISTORY (Count: $eventCount) ===\n$fullText")
            }
        }
    }

    val summarizeButton = JButton("✨ AI Sumarizuj").apply {
        addActionListener {
            animateText("Analiziram tvoj rad... 🤖")
            
            val state = store.get()
            if (state.sessionHistory.isEmpty()) {
                animateText("Nema snimljenih aktivnosti! Počni sa radom... 👀")
                return@addActionListener
            }
            
            if (openAiService == null) {
                animateText("⚠️ OpenAI nije konfigurisan.\nProverite API ključ u Settings!")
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
                            animateText(summary)
                            historyTextArea.text = "=== AI SUMMARY ===\n\n$summary"
                            LOG.info("OpenAI Summary: $summary")
                        }
                    } catch (e: Exception) {
                        SwingUtilities.invokeLater {
                            setMascotMood(KodiMood.SLEEP)
                            animateText("❌ Greška pri analizi:\n${e.message}")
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
        animateText("Zdravo! Ja sam Kodi.\nTu sam da pamtim gde smo stali.")
        setMascotMood(KodiMood.WAVE)
    }

    // --- ПОМОЋНЕ ФУНКЦИЈЕ ---

    fun setMascotMood(mood: KodiMood) {
        mascotLabel.icon = when (mood) {
            KodiMood.WAVE -> iconWave
            KodiMood.SLEEP -> iconSleep
            KodiMood.GLASSES -> iconGlasses
        }
        mascotLabel.repaint()
    }

    // ✅ БЕЗБЕДНО СКАЛИРАЊЕ (FIXED)
    private fun safeScaleIcon(icon: Icon, size: Int): Icon {
        // 1. Направимо празну слику
        val image = BufferedImage(icon.iconWidth, icon.iconHeight, BufferedImage.TYPE_INT_ARGB)
        // 2. Нацртамо иконицу на њу (ово ради за било који тип иконице)
        val g = image.createGraphics()
        icon.paintIcon(null, g, 0, 0)
        g.dispose()

        // 3. Скалирамо ту слику
        val newImg = image.getScaledInstance(size, size, Image.SCALE_SMOOTH)

        // 4. Враћамо као ImageIcon
        return ImageIcon(newImg)
    }

    enum class KodiMood { WAVE, SLEEP, GLASSES }
}