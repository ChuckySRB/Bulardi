package com.github.chuckysrb.bulardi.toolwindow.tabs

import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.github.chuckysrb.bulardi.toolwindow.store.Store
import java.awt.BorderLayout
import javax.swing.DefaultListModel
import javax.swing.JComponent
import javax.swing.JPanel

class TimelineTab(store: Store) {
    private val model = DefaultListModel<String>()
    private val list = JBList(model)
    val component: JComponent = JPanel(BorderLayout()).apply { add(JBScrollPane(list), BorderLayout.CENTER) }

    init {
        store.subscribe { s ->
            model.removeAllElements()
            if (s.sessions.isEmpty()) model.addElement("No sessions yet.")
            else s.sessions.forEach { model.addElement(it) }
        }
    }
}
