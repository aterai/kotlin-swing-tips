package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableCellRenderer

fun createUI(): Component {
  val table = JTable(makeModel())
  table.setSelectionMode(ListSelectionModel.SINGLE_INTERVAL_SELECTION)
  table.rowSelectionAllowed = true
  table.componentPopupMenu = TablePopupMenu(table)

  val header = table.tableHeader
  header.reorderingAllowed = false

  val headerRenderer = SortButtonRenderer()
  header.defaultRenderer = headerRenderer
  header.addMouseListener(HeaderMouseListener())

  table.columnModel.getColumn(0).also {
    it.minWidth = 80
    it.maxWidth = 80
  }

  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(table))
    it.add(makeToolBar(table), BorderLayout.NORTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeModel() = RowDataModel().also {
  it.addRowData(RowData("Name 1", "comment..."))
  it.addRowData(RowData("Name 2", "Test"))
  it.addRowData(RowData("Name d", "ee"))
  it.addRowData(RowData("Name c", "Test cc"))
  it.addRowData(RowData("Name b", "Test bb"))
  it.addRowData(RowData("Name a", "ff"))
  it.addRowData(RowData("Name 0", "Test aa"))
}

private fun makeToolBar(table: JTable) = JToolBar().also {
  it.isFloatable = true
  it.add(makeToolButton(UpAction("▲", table)))
  it.add(makeToolButton(DownAction("▼", table)))
  it.add(Box.createHorizontalGlue())
  it.add(makeToolButton(InitAction("OK", table)))
}

private fun makeToolButton(action: Action) = JButton(action).also {
  it.isFocusable = false
}

private class TablePopupMenu(
  private val table: JTable,
) : JPopupMenu() {
  private val createAction = RowDataCreateAction("add", table)
  private val deleteAction = DeleteAction("delete", table)
  private val upAction = UpAction("up", table)
  private val downAction = DownAction("down", table)

  init {
    add(createAction)
    addSeparator()
    add(deleteAction)
    addSeparator()
    add(upAction)
    add(downAction)
  }

  override fun show(
    c: Component?,
    x: Int,
    y: Int,
  ) {
    val row = table.rowAtPoint(Point(x, y))
    if (row >= 0 && !table.isRowSelected(row)) {
      table.setRowSelectionInterval(row, row)
    }
    // Count the selected rows after the selection has been updated above
    val count = table.selectedRowCount
    createAction.isEnabled = count <= 1
    deleteAction.isEnabled = row >= 0
    upAction.isEnabled = count > 0
    downAction.isEnabled = count > 0
    super.show(c, x, y)
  }
}

private class RowDataCreateAction(
  str: String,
  private val table: JTable,
) : AbstractAction(str) {
  override fun actionPerformed(e: ActionEvent) {
    if (table.isEditing) {
      table.cellEditor.stopCellEditing()
    }
    (table.model as? RowDataModel)?.also {
      it.addRowData(RowData("New row", ""))
      val r = table.getCellRect(it.rowCount - 1, 0, true)
      table.scrollRectToVisible(r)
    }
  }
}

private class DeleteAction(
  str: String,
  private val table: JTable,
) : AbstractAction(str) {
  override fun actionPerformed(e: ActionEvent) {
    if (table.isEditing) {
      table.cellEditor.stopCellEditing()
    }
    val selection = table.selectedRows
    (table.model as? RowDataModel)?.also {
      for (i in selection.indices.reversed()) {
        it.removeRow(selection[i])
      }
    }
  }
}

private class UpAction(
  str: String,
  private val table: JTable,
) : AbstractAction(str) {
  override fun actionPerformed(e: ActionEvent) {
    val model = table.model
    val selectedRows = table.selectedRows
    if (selectedRows.isEmpty() || model !is RowDataModel) {
      return
    }
    if (table.isEditing) {
      table.cellEditor.stopCellEditing()
    }
    val isShiftDown = e.modifiers and ActionEvent.SHIFT_MASK != 0
    moveUp(model, selectedRows, isShiftDown)
  }

  private fun moveUp(
    model: RowDataModel,
    selectedRows: IntArray,
    jumpToTop: Boolean,
  ) {
    val firstRow = selectedRows.first()
    val lastRow = selectedRows.last()
    if (firstRow > 0) {
      val selectionStart = if (jumpToTop) 0 else firstRow - 1
      val selectionEnd = if (jumpToTop) selectedRows.size - 1 else lastRow - 1
      model.moveRow(firstRow, lastRow, selectionStart)
      table.setRowSelectionInterval(selectionStart, selectionEnd)
      table.scrollRectToVisible(table.getCellRect(selectionStart, 0, true))
    }
  }
}

private class DownAction(
  str: String,
  private val table: JTable,
) : AbstractAction(str) {
  override fun actionPerformed(e: ActionEvent) {
    val model = table.model
    val selectedRows = table.selectedRows
    if (selectedRows.isEmpty() || model !is RowDataModel) {
      return
    }
    if (table.isEditing) {
      table.cellEditor.stopCellEditing()
    }
    val isShiftDown = e.modifiers and ActionEvent.SHIFT_MASK != 0
    moveDown(model, selectedRows, isShiftDown)
  }

  private fun moveDown(
    model: RowDataModel,
    selectedRows: IntArray,
    jumpToEnd: Boolean,
  ) {
    val firstRow = selectedRows.first()
    val lastRow = selectedRows.last()
    val rowCount = model.rowCount
    if (lastRow < rowCount - 1) {
      val selectionStart = if (jumpToEnd) rowCount - selectedRows.size else firstRow + 1
      val selectionEnd = if (jumpToEnd) rowCount - 1 else lastRow + 1
      model.moveRow(firstRow, lastRow, selectionStart)
      table.setRowSelectionInterval(selectionStart, selectionEnd)
      // Scroll to the last selected row, since the rows are moving down.
      table.scrollRectToVisible(table.getCellRect(selectionEnd, 0, true))
    }
  }
}

private class InitAction(
  str: String,
  private val table: JTable,
) : AbstractAction(str) {
  override fun actionPerformed(e: ActionEvent) {
    val model = table.model
    val rowCount = table.rowCount
    if (rowCount <= 0 || model !is RowDataModel) {
      return
    }
    if (table.isEditing) {
      table.cellEditor.stopCellEditing()
    }
    val newModel = RowDataModel()
    val dv = model.dataVector
    for (i in 0..<rowCount) {
      val v = dv[i] as? List<*> ?: continue
      newModel.addRowData(makeRowData(v))
    }
    val h = table.tableHeader
    val tcr = h.defaultRenderer
    if (tcr is SortButtonRenderer) {
      tcr.pressedColumn = -1
      tcr.clearSortOrder()
    }
    table.autoCreateColumnsFromModel = false
    table.model = newModel
    table.clearSelection()
    // JTable#setModel(...) does not repaint the header when the columns are kept,
    // so the old sort icon would remain.
    h.repaint()
  }

  private fun makeRowData(list: List<*>) = RowData(
    list[1]?.toString() ?: "",
    list[2]?.toString() ?: "",
  )
}

private class RowDataModel : SortableTableModel() {
  private var number = 0

  fun addRowData(rowData: RowData) {
    val row = arrayOf<Any>(number, rowData.name, rowData.comment)
    super.addRow(row)
    number++
  }

  override fun isCellEditable(
    row: Int,
    col: Int,
  ) = COLUMN_ARRAY[col].isEditable

  override fun getColumnClass(column: Int) = COLUMN_ARRAY[column].columnClass

  override fun getColumnCount() = COLUMN_ARRAY.size

  override fun getColumnName(column: Int) = COLUMN_ARRAY[column].columnName

  private data class ColumnContext(
    val columnName: String,
    val columnClass: Class<*>,
    val isEditable: Boolean,
  )

  companion object {
    private val COLUMN_ARRAY = arrayOf(
      ColumnContext("No.", Number::class.java, false),
      ColumnContext("Name", String::class.java, true),
      ColumnContext("Comment", String::class.java, true),
    )
  }
}

private data class RowData(
  val name: String,
  val comment: String,
)

private open class SortableTableModel : DefaultTableModel() {
  fun sortByColumn(
    column: Int,
    ascending: Boolean,
  ) {
    getDataVector().sortWith(ColumnComparator(column, ascending))
    fireTableDataChanged()
  }
}

private class ColumnComparator(
  val index: Int,
  val ascending: Boolean,
) : Comparator<Any> {
  override fun compare(
    one: Any,
    two: Any,
  ): Int {
    val one1 = (one as? List<*>)?.filterIsInstance<Comparable<Any>>()
    val two1 = (two as? List<*>)?.filterIsInstance<Comparable<Any>>()
    if (one1?.isNotEmpty() == true && two1?.isNotEmpty() == true) {
      // val cp = Comparator.nullsFirst(Comparator.naturalOrder<Comparable<Any>>())
      // val c = Objects.compare(one1[index], two1[index], cp)
      val c = compareValuesBy(one1, two1) { it[index] }
      return if (ascending) c else -c
    }
    return 0
  }
}

private class SortButtonRenderer :
  JButton(),
  TableCellRenderer {
  private var iconSize: Dimension? = null
  var pressedColumn = -1

  // Only one column is sorted at a time, so keep its model index and order
  // instead of a Map of all column states.
  private var sortedColumn = -1
  private var sortOrder = NONE

  override fun updateUI() {
    super.updateUI()
    val i = UIManager.getIcon("Table.ascendingSortIcon")
    iconSize = Dimension(i.iconWidth, i.iconHeight).also {
      icon = EmptyIcon(it)
    }
    horizontalTextPosition = LEFT
  }

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    text = value?.toString() ?: ""
    val modelColumn = table.convertColumnIndexToModel(column)
    icon = getSortIcon(getSortOrder(modelColumn))
    val isPressed = modelColumn == pressedColumn
    getModel().isPressed = isPressed
    getModel().isArmed = isPressed
    return this
  }

  private fun getSortIcon(order: Int): Icon? = when (order) {
    ASCENDING -> UIManager.getIcon("Table.ascendingSortIcon")
    DESCENDING -> UIManager.getIcon("Table.descendingSortIcon")
    else -> iconSize?.let { EmptyIcon(it) }
  }

  fun toggleSortOrder(column: Int) {
    // Clicking a new column sorts it in ascending order,
    // clicking the sorted column again toggles its order.
    val toDescending = column == sortedColumn && sortOrder == ASCENDING
    sortOrder = if (toDescending) DESCENDING else ASCENDING
    sortedColumn = column
  }

  fun clearSortOrder() {
    sortOrder = NONE
    sortedColumn = -1
  }

  fun getSortOrder(column: Int) = if (column == sortedColumn) sortOrder else NONE

  companion object {
    const val NONE = 0
    const val ASCENDING = 1
    const val DESCENDING = 2
  }
}

private class HeaderMouseListener : MouseAdapter() {
  override fun mousePressed(e: MouseEvent) {
    val header = e.component as? JTableHeader ?: return
    val table = header.table
    if (table.isEditing) {
      table.cellEditor.stopCellEditing()
    }
    val renderer = header.defaultRenderer
    val viewColumn = table.columnAtPoint(e.point)
    if (viewColumn >= 0 && renderer is SortButtonRenderer) {
      val column = table.convertColumnIndexToModel(viewColumn)
      renderer.pressedColumn = column
      renderer.toggleSortOrder(column)
      header.repaint()
      val ascending = renderer.getSortOrder(column) == SortButtonRenderer.ASCENDING
      (table.model as? SortableTableModel)?.sortByColumn(column, ascending)
    }
  }

  override fun mouseReleased(e: MouseEvent) {
    val header = e.component as? JTableHeader ?: return
    // Release the pressed look of the header button,
    // otherwise the clicked header stays pressed forever.
    (header.defaultRenderer as? SortButtonRenderer)?.pressedColumn = -1
    header.repaint()
  }
}

private class EmptyIcon(
  private val size: Dimension,
) : Icon {
  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    // Empty icon
  }

  override fun getIconWidth() = size.width

  override fun getIconHeight() = size.height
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
