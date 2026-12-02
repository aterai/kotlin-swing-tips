package example

import java.awt.*
import java.awt.event.MouseEvent
import java.time.LocalDateTime
import java.time.ZoneId
import javax.swing.*
import javax.swing.plaf.LayerUI

fun createUI(): Component {
  val model = createModel()
  val left = createScrollPane(createList(model))
  val right = JLayer(createScrollPane(createList(model)), RolloverLayerUI())
  val split = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right)
  split.resizeWeight = .5
  return JPanel(BorderLayout()).also {
    it.add(split)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel(): ListModel<String> {
  val model = DefaultListModel<String>()
  for (i in 0..99) {
    val indent = if (i % 10 == 0) "" else "    "
    val now = LocalDateTime.now(ZoneId.systemDefault())
    model.addElement("%s%04d: %s".format(indent, i, now))
  }
  return model
}

private fun <E> createList(m: ListModel<E>): JList<E> {
  val list = object : JList<E>(m) {
    override fun getToolTipText(e: MouseEvent): String? {
      val pt = e.point
      val idx = locationToIndex(pt)
      // locationToIndex(...) returns the nearest cell (or -1 if the list is empty),
      // so make sure the mouse pointer is actually inside that cell
      val r: Rectangle? = getCellBounds(idx, idx)
      return if (r != null && r.contains(pt)) {
        model.getElementAt(idx)?.toString()
      } else {
        super.getToolTipText(e)
      }
    }
  }
  val renderer = list.cellRenderer
  list.setCellRenderer { lst, value, index, isSelected, _ ->
    renderer.getListCellRendererComponent(
      lst,
      value,
      index,
      isSelected,
      false,
    )
  }
  list.componentPopupMenu = createPopupMenu()
  return list
}

private fun createPopupMenu(): JPopupMenu {
  val popup = JPopupMenu()
  popup.add("JMenuItem 1")
  popup.add("JMenuItem 2")
  popup.add("JMenuItem 3")
  popup.addSeparator()
  popup.add(JCheckBoxMenuItem("JCheckBoxMenuItem"))
  popup.add(JRadioButtonMenuItem("JRadioButtonMenuItem"))
  return popup
}

private fun createScrollPane(c: JComponent) = object : JScrollPane(c) {
  override fun updateUI() {
    super.updateUI()
    setVerticalScrollBarPolicy(VERTICAL_SCROLLBAR_ALWAYS)
    setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER)
  }
}

private class RolloverLayerUI : LayerUI<JScrollPane>() {
  private val renderer = JPanel()
  private var rolloverIndex = -1
  private val mousePoint = Point(-100, -100)
  private val button = object : JButton(ThreeDotsIcon()) {
    override fun updateUI() {
      super.updateUI()
      isBorderPainted = false
      isContentAreaFilled = false
      isFocusPainted = false
      isFocusable = false
      isOpaque = false
      border = BorderFactory.createEmptyBorder(2, 4, 2, 4)
    }
  }

  override fun installUI(c: JComponent) {
    super.installUI(c)
    if (c is JLayer<*>) {
      c.layerEventMask =
        AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK
    }
  }

  override fun uninstallUI(c: JComponent) {
    if (c is JLayer<*>) {
      c.layerEventMask = 0
    }
    super.uninstallUI(c)
  }

  override fun processMouseEvent(e: MouseEvent, l: JLayer<out JScrollPane>) {
    super.processMouseEvent(e, l)
    val list = e.component as? JList<*> ?: return
    val id = e.id
    if (id == MouseEvent.MOUSE_CLICKED && SwingUtilities.isLeftMouseButton(e)) {
      showPopup(list, e.point)
    } else if (id == MouseEvent.MOUSE_EXITED && rolloverIndex >= 0) {
      hideButton(list)
    }
  }

  override fun processMouseMotionEvent(e: MouseEvent, l: JLayer<out JScrollPane>) {
    super.processMouseMotionEvent(e, l)
    val c = e.component
    if (e.id == MouseEvent.MOUSE_MOVED && c is JList<*>) {
      showButton(c, e.point)
    }
  }

  override fun paint(g: Graphics, c: JComponent) {
    super.paint(g, c)
    val list = getList(c)
    val cellBounds = list?.let { getHighlightBounds(it) }
    if (list != null && cellBounds != null) {
      val g2 = g.create() as? Graphics2D ?: return
      val rc = getRendererComponent(list, rolloverIndex)
      button.model.isRollover = !cellBounds.contains(mousePoint)
      val rect = SwingUtilities.convertRectangle(list, cellBounds, c)
      SwingUtilities.paintComponent(g2, rc, renderer, rect)
      rect.x += rect.width
      rect.width = button.preferredSize.width
      g2.paint = rc.background
      g2.fill(rect)
      SwingUtilities.paintComponent(g2, button, renderer, rect)
      g2.dispose()
    }
  }

  // Returns the bounds of the highlighted cell excluding the button area,
  // or null if no cell is highlighted
  private fun getHighlightBounds(list: JList<*>): Rectangle? {
    val r: Rectangle? = list.getCellBounds(rolloverIndex, rolloverIndex)
    // The JList can be wider than the viewport when its items are long
    // (HORIZONTAL_SCROLLBAR_NEVER), so use the visible width instead of getWidth()
    r?.width = list.visibleRect.width - button.preferredSize.width
    return r
  }

  private fun showPopup(list: JList<*>, pt: Point) {
    val r = getHighlightBounds(list)
    val popup = list.componentPopupMenu
    // r is null if the mouse was clicked before any cell was highlighted
    if (r != null && popup != null && !r.contains(pt)) {
      popup.show(list, pt.x, pt.y)
    }
  }

  private fun hideButton(list: JList<*>) {
    val r: Rectangle? = list.getCellBounds(rolloverIndex, rolloverIndex)
    if (r != null) {
      list.repaint(r)
    }
    rolloverIndex = -1
    mousePoint.setLocation(-100, -100)
  }

  private fun showButton(list: JList<*>, pt: Point) {
    mousePoint.location = pt
    val prev = rolloverIndex
    rolloverIndex = list.locationToIndex(pt)
    // #30 ThreeDotsMenuButton: If you scroll too fast, multiple layers will be displayed
    val r: Rectangle? = list.getCellBounds(rolloverIndex, rolloverIndex)
    if (r != null) {
      r.width = list.visibleRect.width
      r.grow(0, r.height)
      val prevBounds: Rectangle? = list.getCellBounds(prev, prev)
      list.repaint(if (prevBounds == null) r else r.union(prevBounds))
    }
  }

  companion object {
    private fun getList(c: JComponent): JList<*>? {
      val layer = c as? JLayer<*>
      val scroll = layer?.view as? JScrollPane
      return scroll?.viewport?.view as? JList<*>
    }

    private fun <E> getRendererComponent(list: JList<E>, idx: Int): Component {
      val value = list.model.getElementAt(idx)
      val r = list.cellRenderer
      val isSelected = list.isSelectedIndex(idx)
      val cellHasFocus = list.selectionModel.leadSelectionIndex == idx
      val c = r.getListCellRendererComponent(
        list,
        value,
        idx,
        isSelected,
        cellHasFocus,
      )
      if (!isSelected) {
        c.background = Color.GRAY
        c.foreground = Color.WHITE
      }
      return c
    }
  }
}

private class ThreeDotsIcon : Icon {
  override fun paintIcon(c: Component, g: Graphics, x: Int, y: Int) {
    val g2 = g.create() as? Graphics2D ?: return
    if (c is JButton) {
      g2.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON,
      )
      val r = SwingUtilities.calculateInnerArea(c, null)
      val rollover = c.model.isRollover
      if (rollover) {
        g2.paint = Color.DARK_GRAY
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 2, 2)
      }
      g2.translate(x, y)
      g2.paint = if (rollover) Color.WHITE else Color.LIGHT_GRAY
      val count = 3
      val dotSize = 2
      val gap = 4
      // center the dots within the icon area
      val firstColumn = (iconWidth - (count - 1) * gap - dotSize) / 2
      val firstRow = (iconHeight - dotSize) / 2
      for (i in 0..<count) {
        val column = firstColumn + i * gap
        g2.fillRect(column, firstRow, dotSize, dotSize)
      }
    }
    g2.dispose()
  }

  override fun getIconWidth() = 20

  override fun getIconHeight() = 12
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
