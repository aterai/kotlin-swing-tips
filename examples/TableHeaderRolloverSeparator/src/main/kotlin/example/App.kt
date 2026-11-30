package example

import java.awt.*
import java.awt.event.InputEvent
import java.awt.event.MouseEvent
import java.awt.geom.Line2D
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.table.DefaultTableCellRenderer
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableModel

fun createUI(): Component {
  val scroll0 = JScrollPane(JTable(createModel()))

  val table = JTable(createModel())
  table.setShowGrid(false)
  table.fillsViewportHeight = true
  table.border = BorderFactory.createMatteBorder(0, 1, 1, 1, Color.GRAY)

  val header = table.tableHeader
  header.reorderingAllowed = false
  header.defaultRenderer = FlatHeaderCellRenderer()
  header.background = table.background
  header.border = BorderFactory.createMatteBorder(1, 1, 1, 1, Color.GRAY)

  val scroll1 = JScrollPane(table)
  scroll1.border = BorderFactory.createEmptyBorder()
  scroll1.viewportBorder = BorderFactory.createEmptyBorder()

  val menuBar = JMenuBar()
  menuBar.add(LookAndFeelUtils.createLookAndFeelMenu())
  return JPanel(GridLayout(2, 1, 5, 5)).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = menuBar }
    it.add(JLayer(scroll0, TableHeaderRolloverLayerUI()))
    it.add(JLayer(scroll1, TableHeaderRolloverLayerUI()))
    it.isOpaque = true
    it.background = scroll0.viewport.background
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel(): TableModel {
  val columnNames = arrayOf("String", "Integer", "Boolean")
  val data = arrayOf<Array<Any>>(
    arrayOf("aaa", 12, true),
    arrayOf("bbb", 5, false),
    arrayOf("CCC", 92, true),
    arrayOf("DDD", 0, false),
  )
  return object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
  }
}

private class FlatHeaderCellRenderer : DefaultTableCellRenderer() {
  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    val c = super.getTableCellRendererComponent(
      table,
      value,
      isSelected,
      hasFocus,
      row,
      column,
    )
    (c as? JLabel)?.horizontalAlignment = CENTER
    return c
  }

  override fun getPreferredSize(): Dimension {
    val d = super.getPreferredSize()
    d.height = 24
    return d
  }
}

private class TableHeaderRolloverLayerUI : LayerUI<JScrollPane>() {
  // Each JLayer needs its own instance, because the rollover state is held per LayerUI
  private var rollover = false

  override fun paint(g: Graphics, c: JComponent) {
    super.paint(g, c)
    val header = (c as? JLayer<*>)?.let { getTableHeader(it) }
    if (rollover && header != null) {
      val g2 = g.create() as? Graphics2D ?: return
      // The header rectangles are in JTableHeader coordinates, so convert them to
      // JLayer coordinates and clip to the visible area of the column header viewport
      g2.clip(SwingUtilities.convertRectangle(header, header.visibleRect, c))
      val pt = SwingUtilities.convertPoint(header, 0, 0, c)
      g2.translate(pt.x, pt.y)
      g2.paint = Color.GRAY
      val line: Line2D = Line2D.Double()
      val columnCount = header.columnModel.columnCount
      val gap = 2.0
      for (i in 0..<columnCount) {
        val r = header.getHeaderRect(i)
        val y1 = r.getY() + gap
        val y2 = r.getY() + r.getHeight() - gap - gap
        if (i != 0) {
          line.setLine(r.getX(), y1, r.getX(), y2)
          g2.draw(line)
        }
        if (i < columnCount - 1) {
          val rightX = r.getX() + r.getWidth() - gap
          line.setLine(rightX, y1, rightX, y2)
          g2.draw(line)
        }
      }
      g2.dispose()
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

  override fun processMouseEvent(e: MouseEvent, l: JLayer<out JScrollPane?>) {
    super.processMouseEvent(e, l)
    val c = e.component
    val id = e.id
    if (id == MouseEvent.MOUSE_RELEASED) {
      // e.point is in the source component coordinates, so use contains(...)
      // instead of bounds.contains(...)
      setRollover(l, c is JTableHeader && c.contains(e.point))
    } else if (id == MouseEvent.MOUSE_EXITED && c is JTableHeader) {
      // Keep the separators while dragging (e.g. resizing a TableColumn)
      val dragging = e.modifiersEx and InputEvent.BUTTON1_DOWN_MASK != 0
      if (!dragging) {
        setRollover(l, false)
      }
    }
  }

  override fun processMouseMotionEvent(e: MouseEvent, l: JLayer<out JScrollPane?>) {
    super.processMouseMotionEvent(e, l)
    val id = e.id
    val moved = id == MouseEvent.MOUSE_MOVED || id == MouseEvent.MOUSE_DRAGGED
    setRollover(l, moved && e.component is JTableHeader)
  }

  private fun setRollover(layer: JLayer<*>, newRollover: Boolean) {
    // Repaint only when the rollover state changes
    if (rollover != newRollover) {
      rollover = newRollover
      getTableHeader(layer)?.repaint()
    }
  }

  private fun getTableHeader(layer: JLayer<*>): JTableHeader? {
    val scroll = layer.view as? JScrollPane
    return scroll?.columnHeader?.view as? JTableHeader
  }
}

private object LookAndFeelUtils {
  private var lookAndFeel = UIManager.getLookAndFeel().javaClass.name

  fun createLookAndFeelMenu(): JMenu {
    val menu = JMenu("LookAndFeel")
    val buttonGroup = ButtonGroup()
    for (info in UIManager.getInstalledLookAndFeels()) {
      val b = JRadioButtonMenuItem(info.name, info.className == lookAndFeel)
      initLookAndFeelAction(info, b)
      menu.add(b)
      buttonGroup.add(b)
    }
    return menu
  }

  fun initLookAndFeelAction(
    info: UIManager.LookAndFeelInfo,
    b: AbstractButton,
  ) {
    val cmd = info.className
    b.text = info.name
    b.actionCommand = cmd
    b.hideActionText = true
    b.addActionListener { setLookAndFeel(cmd) }
  }

  @Throws(
    ClassNotFoundException::class,
    InstantiationException::class,
    IllegalAccessException::class,
    UnsupportedLookAndFeelException::class,
  )
  private fun setLookAndFeel(newLookAndFeel: String) {
    val oldLookAndFeel = lookAndFeel
    if (oldLookAndFeel != newLookAndFeel) {
      UIManager.setLookAndFeel(newLookAndFeel)
      lookAndFeel = newLookAndFeel
      updateLookAndFeel()
    }
  }

  private fun updateLookAndFeel() {
    for (window in Window.getWindows()) {
      SwingUtilities.updateComponentTreeUI(window)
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
