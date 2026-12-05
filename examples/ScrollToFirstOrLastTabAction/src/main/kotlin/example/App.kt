package example

import java.awt.*
import java.awt.event.ActionEvent
import javax.swing.*

fun createUI(): Component {
  val tabs = JTabbedPane(SwingConstants.TOP, JTabbedPane.SCROLL_TAB_LAYOUT)
  val help = "Ctrl + ScrollButton Click: scroll to first/last tabs"
  tabs.addTab("title0", JLabel(help))
  for (i in 1..<100) {
    tabs.addTab("title$i", JLabel("label$i"))
  }

  val am = tabs.actionMap
  val forward = "scrollTabsForwardAction"
  am.put(forward, ScrollTabsAction(tabs, am[forward]))
  val backward = "scrollTabsBackwardAction"
  am.put(backward, ScrollTabsAction(tabs, am[backward]))

  return JPanel(BorderLayout()).also {
    it.add(tabs)
    it.preferredSize = Dimension(320, 240)
  }
}

private class ScrollTabsAction(
  private val tabbedPane: JTabbedPane,
  private val action: Action?,
) : AbstractAction() {
  private val forward = action?.getValue(NAME) == FORWARD

  override fun actionPerformed(e: ActionEvent) {
    if (action?.isEnabled == true) {
      val isCtrlDown = e.modifiers and ActionEvent.CTRL_MASK != 0
      val tabCount = tabbedPane.tabCount
      if (isCtrlDown && tabCount > 0) {
        // Resolve the last index at the time of the action,
        // since tabs may have been added or removed after construction
        scrollTabAt(tabbedPane, if (forward) tabCount - 1 else 0)
      } else {
        // The source of this event is already the JTabbedPane
        // (see BasicTabbedPaneUI.ScrollableTabSupport#actionPerformed)
        action.actionPerformed(e)
      }
    }
  }

  private fun scrollTabAt(
    tabbedPane: JTabbedPane,
    index: Int,
  ) {
    val viewport = tabbedPane.components
      .filterIsInstance<JViewport>()
      .firstOrNull { it.name == "TabbedPane.scrollableViewport" }
      ?: return
    val r = tabbedPane.getBoundsAt(index)
    // Expand the tab bounds horizontally to the width of the JTabbedPane
    // so that the target tab is scrolled as close to the center as possible
    val gw = (tabbedPane.width - r.width) / 2
    r.grow(gw, 0)
    viewport.scrollRectToVisible(r)
  }

  companion object {
    private const val FORWARD = "scrollTabsForwardAction"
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
