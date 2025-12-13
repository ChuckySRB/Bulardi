package com.github.chuckysrb.kodi.toolwindow.tabs

import com.github.chuckysrb.kodi.toolwindow.store.Store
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

class DashboardTab(private val store: Store) {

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

    // --- 4. LAYOUT ---
    val component: JComponent = JPanel(GridBagLayout()).apply {
        background = UIUtil.getPanelBackground()
        border = JBUI.Borders.empty(15)

        val gbc = GridBagConstraints()

        // Коди лево
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0
        gbc.anchor = GridBagConstraints.NORTHWEST
        gbc.insets = JBUI.insetsRight(15)
        add(mascotLabel, gbc)

        // Текст десно
        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 1.0
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.anchor = GridBagConstraints.CENTER
        add(bubblePanel, gbc)
    }

    init {
        animateText("Здраво! Ја сам Коди.\nТу сам да памтим где смо стали.")

        store.subscribe { state ->
            if (state.lastDiffText.isNotBlank()) {
                setMascotMood(KodiMood.GLASSES)
                animateText("Опа! Видим промене:\n" + state.lastDiffText)
            } else {
                setMascotMood(KodiMood.WAVE)
            }
        }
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