package example

import java.awt.*
import java.awt.event.ItemEvent
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableColumn
import javax.swing.table.TableColumnModel

fun createUI(): Component {
  UIManager.put("CheckBoxMenuItem.doNotCloseOnMouseClick", true)
  val table = JTable(DefaultTableModel(12, 8))
  table.tableHeader.componentPopupMenu = TableHeaderPopupMenu(table)
  return JScrollPane(table).also {
    it.preferredSize = Dimension(320, 240)
  }
}

private class TableHeaderPopupMenu(
  table: JTable,
) : JPopupMenu() {
  init {
    val columnModel = table.columnModel
    for (tableColumn in columnModel.columns) {
      val name = tableColumn.headerValue?.toString() ?: ""
      val item = JCheckBoxMenuItem(name, true)
      item.addItemListener { e ->
        if (e.stateChange == ItemEvent.SELECTED) {
          addColumn(columnModel, tableColumn)
        } else {
          columnModel.removeColumn(tableColumn)
        }
        updateMenuItems(columnModel)
      }
      add(item)
    }
  }

  override fun show(
    c: Component?,
    x: Int,
    y: Int,
  ) {
    (c as? JTableHeader)?.also {
      // Clear the dragged column to avoid ArrayIndexOutOfBoundsException
      // when a column is removed while the popup stays open (Java 9+)
      it.draggedColumn = null
      it.repaint()
      it.table.repaint()
      updateMenuItems(it.columnModel)
      super.show(c, x, y)
    }
  }

  // Prevent all columns from being hidden by disabling the last selected item
  private fun updateMenuItems(columnModel: TableColumnModel) {
    val isOnlyOne = columnModel.columnCount == 1
    descendants(this)
      .map { it.component }
      .forEach { it.isEnabled = !isOnlyOne || !isSelected(it) }
  }

  private fun isSelected(c: Component) = c is AbstractButton && c.isSelected

  // Restore the column near its original position instead of appending it to the end
  private fun addColumn(
    model: TableColumnModel,
    column: TableColumn,
  ) {
    val modelIndex = column.modelIndex
    val count = model.columnCount
    val target = (0 until count)
      .firstOrNull { model.getColumn(it).modelIndex > modelIndex }
      ?: count
    model.addColumn(column)
    model.moveColumn(count, target)
  }

  private fun descendants(me: MenuElement): List<MenuElement> =
    me.subElements.flatMap { listOf(it) + descendants(it) }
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
