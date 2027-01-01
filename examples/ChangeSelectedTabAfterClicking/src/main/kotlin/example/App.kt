package example

import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.plaf.LayerUI

fun createUI(): Component {
  val tabs0 = JTabbedPane()
  initTabbedPane(tabs0)

  val tabs1 = TabLabelTabbedPane()
  initTabbedPane(tabs1)

  val tabs2 = JTabbedPane()
  initTabbedPane(tabs2)

  return JPanel(GridLayout(0, 1)).also {
    it.add(tabs0)
    it.add(tabs1)
    it.add(JLayer(tabs2, TabClickLayerUI()))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun initTabbedPane(tabs: JTabbedPane) {
  tabs.tabLayoutPolicy = JTabbedPane.SCROLL_TAB_LAYOUT
  tabs.addTab("Tab: 1", JScrollPane(JTextArea("1")))
  tabs.addTab("Tab: 2", JScrollPane(JTextArea("2")))
  tabs.addTab("Tab: 3", JScrollPane(JTextArea("3")))
  tabs.componentPopupMenu = createTabPopupMenu()
}

private fun createTabPopupMenu(): JPopupMenu {
  val popup = JPopupMenu()
  popup.add("New tab").addActionListener {
    (popup.invoker as? JTabbedPane)?.also {
      val title = "Title: " + it.tabCount
      it.addTab(title, JScrollPane(JTextArea()))
      it.selectedIndex = it.tabCount - 1
    }
  }
  popup.addSeparator()
  val close = popup.add("Close")
  close.addActionListener {
    (popup.invoker as? JTabbedPane)?.also {
      val index = it.selectedIndex
      // getSelectedIndex() returns -1 when there are no tabs
      if (index >= 0) {
        it.removeTabAt(index)
      }
    }
  }
  val closeAll = popup.add("Close all")
  closeAll.addActionListener {
    (popup.invoker as? JTabbedPane)?.removeAll()
  }
  val closeAllButActive = popup.add("Close all but active")
  closeAllButActive.addActionListener {
    (popup.invoker as? JTabbedPane)?.also { closeAllButActiveTab(it) }
  }
  return popup
}

private fun closeAllButActiveTab(tabs: JTabbedPane) {
  val selected = tabs.selectedIndex
  // Remove the other tabs in reverse order instead of removeAll() and addTab(...),
  // so that the active tab keeps its tab component, icon, tooltip, etc.
  // Nothing is removed when there are no tabs (selected == -1).
  if (selected >= 0) {
    for (i in tabs.tabCount - 1 downTo 0) {
      if (i != selected) {
        tabs.removeTabAt(i)
      }
    }
  }
}

private class TabLabelTabbedPane : JTabbedPane() {
  override fun insertTab(
    title: String?,
    icon: Icon?,
    c: Component?,
    tip: String?,
    index: Int,
  ) {
    super.insertTab(title, icon, c, tip, index)
    val button = JButton(title, icon)
    button.isContentAreaFilled = false
    button.isFocusPainted = false
    button.isOpaque = false
    button.inheritsPopupMenu = true
    button.border = BorderFactory.createEmptyBorder()
    button.addActionListener { updateSelectedTab(button) }
    button.addMouseMotionListener(object : MouseAdapter() {
      override fun mouseMoved(e: MouseEvent) {
        updateRolloverTab(e)
      }
    })
    // The index may shift if the component has already been added
    setTabComponentAt(indexOfComponent(c), button)
  }

  private fun updateSelectedTab(button: Component) {
    val index = indexOfTabComponent(button)
    if (index >= 0 && isEnabledAt(index)) {
      selectedIndex = index
      if (isRequestFocusEnabled) {
        requestFocus()
      }
    }
  }

  private fun updateRolloverTab(e: MouseEvent) {
    dispatchEvent(SwingUtilities.convertMouseEvent(e.component, e, this))
  }
}

private class TabClickLayerUI : LayerUI<JTabbedPane>() {
  override fun installUI(c: JComponent) {
    super.installUI(c)
    (c as? JLayer<*>)?.layerEventMask = AWTEvent.MOUSE_EVENT_MASK
  }

  override fun uninstallUI(c: JComponent) {
    (c as? JLayer<*>)?.layerEventMask = 0
    super.uninstallUI(c)
  }

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JTabbedPane>,
  ) {
    val tabs = l.view
    if (tabs == e.component) {
      if (e.id == MouseEvent.MOUSE_CLICKED) {
        updateSelectedTab(tabs, e)
      } else if (e.id == MouseEvent.MOUSE_PRESSED) {
        e.consume()
      }
    }
  }

  private fun updateSelectedTab(
    tabs: JTabbedPane,
    e: MouseEvent,
  ) {
    val index = if (SwingUtilities.isLeftMouseButton(e)) {
      tabs.indexAtLocation(e.x, e.y)
    } else {
      -1
    }
    if (index >= 0 && tabs.isEnabledAt(index)) {
      tabs.selectedIndex = index
      if (tabs.isRequestFocusEnabled) {
        tabs.requestFocus()
      }
    }
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    }.onFailure {
      it.printStackTrace()
      Toolkit.getDefaultToolkit().beep()
    }
    JFrame().apply {
      defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
      contentPane.add(createUI())
      pack()
      setLocationRelativeTo(null)
      isVisible = true
    }
  }
}
