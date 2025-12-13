package com.github.chuckysrb.bulardi.toolwindow.tabs

import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.github.chuckysrb.bulardi.toolwindow.store.Store
import java.awt.BorderLayout
import javax.swing.JComponent
import javax.swing.JPanel

class DiffTab(store: Store) {
    private val text = JBTextArea().apply { isEditable = false; text = "Diff output will appear here…" }
    val component: JComponent = JPanel(BorderLayout()).apply { add(JBScrollPane(text), BorderLayout.CENTER) }

    init {
        store.subscribe { s ->
            text.text = s.lastDiffText.ifBlank { "Diff output will appear here…" }
        }
    }
}
