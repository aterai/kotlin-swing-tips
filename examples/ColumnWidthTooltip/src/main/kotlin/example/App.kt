package example

import java.awt.*
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.event.MouseInputAdapter
import javax.swing.event.MouseInputListener
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableColumn
import javax.swing.table.TableColumnModel

fun createUI(): Component {
  val columnNames = arrayOf("String", "Integer", "Boolean")
  val data = arrayOf<Array<Any>>(
    arrayOf("aaa", 12, true),
    arrayOf("bbb", 5, false),
    arrayOf("CCC", 92, true),
    arrayOf("DDD", 0, false),
  )
  val model = object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
  }

  val table = object : JTable(model) {
    override fun createDefaultTableHeader() = ColumnWidthTableHeader(getColumnModel())
  }
  table.fillsViewportHeight = true
  table.componentPopupMenu = createPopupMenu(table)
  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createPopupMenu(table: JTable): JPopupMenu {
  val popup = JPopupMenu()
  val group = ButtonGroup()
  for (mode in AutoResizeMode.entries) {
    val item = createMenuItem(table, mode)
    group.add(item)
    popup.add(item)
  }
  return popup
}

private fun createMenuItem(
  table: JTable,
  mode: AutoResizeMode,
): JMenuItem {
  val selected = table.autoResizeMode == mode.autoResizeMode
  val item = JRadioButtonMenuItem(mode.toString(), selected)
  item.addActionListener { table.autoResizeMode = mode.autoResizeMode }
  return item
}

private enum class AutoResizeMode(
  val autoResizeMode: Int,
) {
  OFF(JTable.AUTO_RESIZE_OFF),
  NEXT_COLUMN(JTable.AUTO_RESIZE_NEXT_COLUMN),
  SUBSEQUENT_COLUMNS(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS),
  LAST_COLUMN(JTable.AUTO_RESIZE_LAST_COLUMN),
  ALL_COLUMNS(JTable.AUTO_RESIZE_ALL_COLUMNS),
  ;

  override fun toString() = "AUTO_RESIZE_$name"
}

private class ColumnWidthTableHeader(
  columnModel: TableColumnModel,
) : JTableHeader(columnModel) {
  @Transient private var handler: MouseInputListener? = null

  override fun updateUI() {
    removeMouseListener(handler)
    removeMouseMotionListener(handler)
    super.updateUI()
    // Add the handler after the listeners of the TableHeaderUI so that it is called last.
    handler = ColumnWidthResizeHandler()
    addMouseListener(handler)
    addMouseMotionListener(handler)
  }
}

private class ColumnWidthResizeHandler : MouseInputAdapter() {
  private val window = JWindow()
  private val tip = JToolTip()

  init {
    window.add(tip)
    window.isAlwaysOnTop = true
  }

  private fun getResizingColumn(e: MouseEvent) =
    (e.component as? JTableHeader)?.resizingColumn

  // The rollover column is managed by the TableHeaderUI and follows the mouse cursor,
  // so send a mouse event located at the center of the resizing column to keep it highlighted.
  private fun highlightColumn(
    e: MouseEvent,
    column: TableColumn,
  ) {
    val header = e.component as? JTableHeader ?: return
    val idx = header.table.convertColumnIndexToView(column.modelIndex)
    val r = header.getHeaderRect(idx)
    val center = Point(r.centerX.toInt(), r.centerY.toInt())
    dispatchMouseEvent(e, MouseEvent.MOUSE_ENTERED, center)
  }

  private fun dispatchMouseEvent(
    e: MouseEvent,
    id: Int,
    p: Point,
  ) {
    val c = e.component
    c.dispatchEvent(MouseEvent(c, id, e.getWhen(), e.modifiersEx, p.x, p.y, 0, false))
  }

  private fun getToolTipLocation(e: MouseEvent): Point {
    val p = e.point
    SwingUtilities.convertPointToScreen(p, e.component)
    p.translate(0, -window.height)
    return p
  }

  override fun mouseDragged(e: MouseEvent) {
    getResizingColumn(e)?.also {
      // JTable#doLayout() may shrink the resizing column to fit the table width,
      // so perform the pending layout before reading the column width.
      RepaintManager.currentManager(e.component).validateInvalidComponents()
      tip.tipText = "Width: ${it.width}px"
      window.pack()
      window.location = getToolTipLocation(e)
      if (!window.isVisible) {
        window.isVisible = true
      }
      highlightColumn(e, it)
    }
  }

  override fun mouseExited(e: MouseEvent) {
    getResizingColumn(e)?.also { highlightColumn(e, it) }
  }

  override fun mouseReleased(e: MouseEvent) {
    // Release the native window; it is recreated by pack() on the next drag.
    window.dispose()
    // Clear the highlight when the mouse is released outside the header.
    if (!e.component.contains(e.point)) {
      dispatchMouseEvent(e, MouseEvent.MOUSE_EXITED, e.point)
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
