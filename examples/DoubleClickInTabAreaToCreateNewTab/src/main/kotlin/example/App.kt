package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*

fun createUI(): Component {
  val tabbedPane = JTabbedPane()
  tabbedPane.tabLayoutPolicy = JTabbedPane.SCROLL_TAB_LAYOUT
  val addAction = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      (e.source as? JTabbedPane)?.also {
        val count = it.tabCount
        it.addTab("Untitled-$count", JScrollPane(JTextArea()))
        it.selectedIndex = count
      }
    }
  }
  val im = tabbedPane.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
  val am = tabbedPane.actionMap
  val addKey = "AddTab"
  addAction.putValue(Action.ACTION_COMMAND_KEY, addKey)
  im.put(KeyStroke.getKeyStroke("ctrl N"), addKey)
  am.put(addKey, addAction)

  val removeKey = "RemoveTab"
  val removeAction = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      (e.source as? JTabbedPane)?.also {
        val idx = it.selectedIndex
        // The selected index is -1 when all tabs have already been closed
        if (idx >= 0) {
          it.removeTabAt(idx)
        }
      }
    }
  }
  removeAction.putValue(Action.ACTION_COMMAND_KEY, removeKey)
  im.put(KeyStroke.getKeyStroke("ctrl W"), removeKey)
  am.put(removeKey, removeAction)
  tabbedPane.componentPopupMenu = TabbedPanePopupMenu()
  val help = "Double-click in tab area to quickly create a new tab."
  tabbedPane.addTab("Title", JScrollPane(JTextArea(help)))
  tabbedPane.addMouseListener(object : MouseAdapter() {
    override fun mouseClicked(e: MouseEvent) {
      val leftButton = SwingUtilities.isLeftMouseButton(e)
      val doubleClick = e.clickCount >= 2
      val tabs = e.component as? JTabbedPane
      if (leftButton && doubleClick && tabs != null) {
        val onTab = tabs.indexAtLocation(e.x, e.y) >= 0
        if (!onTab && getTabAreaBounds(tabs).contains(e.point)) {
          performTabAction(tabs, addKey)
        }
      }
    }
  })
  return JPanel(BorderLayout()).also {
    it.add(tabbedPane)
    it.preferredSize = Dimension(320, 240)
  }
}

fun performTabAction(
  tabs: JTabbedPane,
  key: String,
) {
  tabs.actionMap[key]?.also {
    it.actionPerformed(ActionEvent(tabs, ActionEvent.ACTION_PERFORMED, key))
  }
}

private fun getTabAreaBounds(tabbedPane: JTabbedPane): Rectangle {
  val r = SwingUtilities.calculateInnerArea(tabbedPane, null)
  // If there are no tabs, the entire area is treated as the tab area
  val cr = tabbedPane.selectedComponent?.bounds ?: return r
  // tabAreaInsets is defined for the TOP placement and is rotated by the UI,
  // so its top is always the outer edge and its bottom the content side
  val tabInsets = getUiInsets("TabbedPane.tabAreaInsets")
  val contentInsets = getUiInsets("TabbedPane.contentBorderInsets")
  val tabMargin = tabInsets.top + tabInsets.bottom
  when (tabbedPane.tabPlacement) {
    SwingConstants.TOP -> {
      r.height -= cr.height + tabMargin + contentInsets.top + contentInsets.bottom
      r.y += tabInsets.top
    }

    SwingConstants.BOTTOM -> {
      r.height -= cr.height + tabMargin + contentInsets.top + contentInsets.bottom
      r.y = cr.y + cr.height + contentInsets.bottom + tabInsets.bottom
    }

    SwingConstants.LEFT -> {
      r.width -= cr.width + tabMargin + contentInsets.left + contentInsets.right
      r.x += tabInsets.top
    }

    SwingConstants.RIGHT -> {
      r.width -= cr.width + tabMargin + contentInsets.left + contentInsets.right
      r.x = cr.x + cr.width + contentInsets.right + tabInsets.bottom
    }
  }
  return r
}

// Synth-based LookAndFeels such as Nimbus may not define these insets
private fun getUiInsets(key: String): Insets =
  UIManager.getInsets(key) ?: Insets(0, 0, 0, 0)

private class TabbedPanePopupMenu : JPopupMenu() {
  private val removeTab: JMenuItem
  private val closeAll: JMenuItem
  private val closeAllButActive: JMenuItem

  init {
    val addTab = add("New tab")
    addTab.actionCommand = "AddTab"
    addTab.addActionListener { performTabAction(it) }
    addSeparator()

    removeTab = add("Close")
    removeTab.actionCommand = "RemoveTab"
    removeTab.addActionListener { performTabAction(it) }
    addSeparator()

    closeAll = add("Close all")
    closeAll.addActionListener {
      (invoker as? JTabbedPane)?.removeAll()
    }

    closeAllButActive = add("Close all but active")
    closeAllButActive.addActionListener {
      (invoker as? JTabbedPane)?.also {
        val idx = it.selectedIndex
        val title = it.getTitleAt(idx)
        val content = it.getComponentAt(idx)
        it.removeAll()
        it.addTab(title, content)
      }
    }
  }

  private fun performTabAction(e: ActionEvent) {
    (invoker as? JTabbedPane)?.also { performTabAction(it, e.actionCommand) }
  }

  override fun show(
    c: Component,
    x: Int,
    y: Int,
  ) {
    if (c is JTabbedPane) {
      removeTab.isEnabled = c.indexAtLocation(x, y) >= 0
      closeAll.isEnabled = c.tabCount > 0
      closeAllButActive.isEnabled = c.tabCount > 0
      super.show(c, x, y)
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
