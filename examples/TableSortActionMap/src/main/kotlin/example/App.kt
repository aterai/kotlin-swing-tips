package example

import java.awt.*
import java.awt.event.ActionEvent
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel

private val help = """
JTableHeader, toggleSortOrder, SPACE(default)
JTableHeader, selectColumnToLeft, LEFT(default)
JTableHeader, selectColumnToRight, RIGHT(default)
JTableHeader, focusTable, ESCAPE(default)
JTableHeader, ascending, ctrl UP
JTableHeader, descending, ctrl DOWN
JTableHeader, unsorted, F9
JTable, focusHeader, F8(default)
JTable, ascending, ctrl UP
JTable, descending, ctrl DOWN
JTable, unsorted, F9
""".trimIndent()

fun createUI(): Component {
  val table = JTable(createModel())
  table.cellSelectionEnabled = true
  table.autoCreateRowSorter = true
  initHeaderRenderer(table.tableHeader)
  addSortAction(table, "ascending", "ctrl UP", SortOrder.ASCENDING)
  addSortAction(table, "descending", "ctrl DOWN", SortOrder.DESCENDING)
  addSortAction(table, "unsorted", "F9", SortOrder.UNSORTED)
  return JPanel(GridLayout(2, 1)).also {
    it.add(JScrollPane(table))
    it.add(JScrollPane(JTextArea(help)))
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
    override fun getColumnClass(column: Int) =
      getValueAt(0, column).javaClass
  }
}

private fun initHeaderRenderer(header: JTableHeader) {
  val cm = header.columnModel
  // All columns share one renderer, so it always holds the last focused column
  val r = ColumnHeaderRenderer()
  for (i in 0..<cm.columnCount) {
    cm.getColumn(i).headerRenderer = r
  }
  cm.selectionModel.addListSelectionListener { header.repaint() }
}

private fun addSortAction(table: JTable, key: String, ks: String, order: SortOrder) {
  val action = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      sortSelectedColumn(e, order)
    }
  }
  val keyStroke = KeyStroke.getKeyStroke(ks)
  for (c in listOf<JComponent>(table, table.tableHeader)) {
    c.actionMap.put(key, action)
    c.getInputMap(JComponent.WHEN_FOCUSED).put(keyStroke, key)
  }
}

private fun sortSelectedColumn(e: ActionEvent, order: SortOrder) {
  val src = e.source
  if (src is JTable) {
    src.tableHeader?.also {
      // Synchronize the selected column of the header with the table
      src.actionMap["focusHeader"].actionPerformed(e)
      sort(src, src.selectedColumn, order)
      val cmd = "focusTable"
      val id = ActionEvent.ACTION_PERFORMED
      it.actionMap[cmd].actionPerformed(ActionEvent(it, id, cmd))
    }
  } else if (src is JTableHeader) {
    sort(src.table, getSelectedColumnIndex(src), order)
  }
}

private fun sort(table: JTable, viewColumn: Int, order: SortOrder) {
  val rowSorter = table.rowSorter
  if (rowSorter != null && viewColumn >= 0) {
    // SortKey requires a model index, which differs from the view index
    // after the columns have been reordered
    val modelColumn = table.convertColumnIndexToModel(viewColumn)
    rowSorter.sortKeys = listOf(RowSorter.SortKey(modelColumn, order))
  }
}

private fun getSelectedColumnIndex(header: JTableHeader): Int {
  var col = -1
  val cm = header.columnModel
  for (i in 0..<cm.columnCount) {
    val r = cm.getColumn(i).headerRenderer
    if (r is ColumnHeaderRenderer) {
      col = r.selectedColumnIndex
      if (col >= 0) {
        break
      }
    }
  }
  return col
}

private class ColumnHeaderRenderer : TableCellRenderer {
  var selectedColumnIndex = -1
    private set

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    if (hasFocus) {
      selectedColumnIndex = column
    }
    val r = table.tableHeader.defaultRenderer
    return r.getTableCellRendererComponent(
      table,
      value,
      isSelected,
      hasFocus,
      row,
      column,
    )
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
