package example

import java.awt.*
import java.awt.event.MouseEvent
import java.time.LocalTime
import java.time.ZoneId
import javax.swing.*
import javax.swing.plaf.LayerUI

fun createUI(): Component {
  val tabs1 = CloseableTabbedPane()
  val tabs2 = JTabbedPane()
  listOf(tabs1, tabs2).forEach {
    it.addTab("1111111111111111111111111", JLabel("111"))
    it.addTab("22222222222222222", JLabel("222"))
    it.addTab("333", JLabel("333"))
    it.addTab("4", JLabel("444"))
  }

  val addTabButton = JButton("add tab")
  addTabButton.addActionListener {
    val title = LocalTime.now(ZoneId.systemDefault()).toString()
    listOf(tabs1, tabs2)
      .forEach { it.addTab(title, JLabel(title)) }
  }

  val sp = JSplitPane(JSplitPane.VERTICAL_SPLIT)
  sp.topComponent = tabs1
  sp.bottomComponent = JLayer(tabs2, CloseableTabbedPaneLayerUI())

  return JPanel(BorderLayout()).also {
    it.add(sp)
    it.add(addTabButton, BorderLayout.SOUTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private class CloseTabIcon : Icon {
  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(x, y)
    if (c is AbstractButton && c.model.isRollover) {
      g2.paint = Color.ORANGE
    } else {
      g2.paint = Color.BLACK
    }
    g2.drawLine(4, 4, 11, 11)
    g2.drawLine(4, 5, 10, 11)
    g2.drawLine(5, 4, 11, 10)
    g2.drawLine(11, 4, 4, 11)
    g2.drawLine(11, 5, 5, 11)
    g2.drawLine(10, 4, 4, 10)
    g2.dispose()
  }

  override fun getIconWidth() = 16

  override fun getIconHeight() = 16
}

private class CloseableTabbedPane : JTabbedPane() {
  override fun insertTab(
    title: String?,
    icon: Icon?,
    c: Component?,
    tip: String?,
    index: Int,
  ) {
    super.insertTab(title, icon, c, tip, index)
    val tab = JPanel(BorderLayout())
    tab.isOpaque = false
    val label = JLabel(title, icon, LEADING)
    label.border = BorderFactory.createEmptyBorder(0, 0, 0, 4)
    val button = JButton(CLOSE_ICON)
    button.border = BorderFactory.createEmptyBorder()
    button.isContentAreaFilled = false
    button.addActionListener { removeTabAt(indexOfTabComponent(tab)) }
    tab.add(label, BorderLayout.WEST)
    tab.add(button, BorderLayout.EAST)
    tab.border = BorderFactory.createEmptyBorder(2, 1, 1, 1)
    // The index may shift if the component has already been added
    setTabComponentAt(indexOfComponent(c), tab)
  }

  companion object {
    private val CLOSE_ICON = CloseTabIcon()
  }
}

private class CloseableTabbedPaneLayerUI : LayerUI<JTabbedPane>() {
  private val rubberStamp = JPanel()
  private val button = object : JButton(CloseTabIcon()) {
    override fun updateUI() {
      super.updateUI()
      border = BorderFactory.createEmptyBorder()
      isFocusPainted = false
      isBorderPainted = false
      isContentAreaFilled = false
      isRolloverEnabled = false
    }
  }
  private val dim = button.preferredSize
  private var rolloverIndex = -1

  private fun getTabButtonRect(
    tabbedPane: JTabbedPane,
    index: Int,
  ): Rectangle {
    val r = tabbedPane.getBoundsAt(index)
    r.translate(r.width - dim.width - GAP, (r.height - dim.height) / 2)
    r.size = dim
    return r
  }

  override fun updateUI(l: JLayer<out JTabbedPane>) {
    super.updateUI(l)
    SwingUtilities.updateComponentTreeUI(button)
  }

  override fun paint(
    g: Graphics,
    c: JComponent,
  ) {
    super.paint(g, c)
    val tabbedPane = (c as? JLayer<*>)?.view as? JTabbedPane ?: return
    for (i in 0..<tabbedPane.tabCount) {
      val r = getTabButtonRect(tabbedPane, i)
      button.model.isRollover = i == rolloverIndex
      SwingUtilities.paintComponent(g, button, rubberStamp, r)
    }
  }

  override fun installUI(c: JComponent) {
    super.installUI(c)
    (c as? JLayer<*>)?.layerEventMask =
      AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK
  }

  override fun uninstallUI(c: JComponent) {
    (c as? JLayer<*>)?.layerEventMask = 0
    super.uninstallUI(c)
  }

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JTabbedPane>,
  ) {
    var index = getCloseButtonIndex(e, l.view)
    if (e.id == MouseEvent.MOUSE_CLICKED && index >= 0) {
      l.view.removeTabAt(index)
      // Another tab may have moved under the mouse cursor
      index = getCloseButtonIndex(e, l.view)
    }
    updateRollover(index, l)
  }

  override fun processMouseMotionEvent(
    e: MouseEvent,
    l: JLayer<out JTabbedPane>,
  ) {
    updateRollover(getCloseButtonIndex(e, l.view), l)
  }

  private fun getCloseButtonIndex(
    e: MouseEvent,
    tabbedPane: JTabbedPane,
  ): Int {
    // The event source may be a child component of the JTabbedPane
    val pt = SwingUtilities.convertPoint(e.component, e.point, tabbedPane)
    val index = tabbedPane.indexAtLocation(pt.x, pt.y)
    val hit = index >= 0 && getTabButtonRect(tabbedPane, index).contains(pt)
    return if (hit) index else -1
  }

  private fun updateRollover(
    index: Int,
    l: JLayer<out JTabbedPane>,
  ) {
    if (index != rolloverIndex) {
      rolloverIndex = index
      l.repaint()
    }
  }

  companion object {
    const val GAP = 2
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
      val g = CloseableTabbedPaneLayerUI.GAP
      UIManager.put("TabbedPane.tabInsets", Insets(g, 16 + g, g, 16 + g))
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
