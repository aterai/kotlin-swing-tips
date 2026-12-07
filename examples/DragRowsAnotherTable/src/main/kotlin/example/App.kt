package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DragSource
import javax.swing.*
import javax.swing.table.DefaultTableModel

fun createUI() = JPanel(BorderLayout()).also {
  val p = JPanel(GridLayout(2, 1))
  val handler = TableRowTransferHandler()
  p.border = BorderFactory.createTitledBorder("Drag & Drop JTable")
  p.add(JScrollPane(createDragAndDropTable(handler)))
  p.add(JScrollPane(createDragAndDropTable(handler)))
  it.add(p)
  it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  it.preferredSize = Dimension(320, 240)
}

private fun createDragAndDropTable(handler: TransferHandler): JTable {
  val columnNames = arrayOf("String", "Integer", "Boolean")
  val data = arrayOf<Array<Any>>(
    arrayOf("AAA", 12, true),
    arrayOf("aaa", 1, false),
    arrayOf("BBB", 13, true),
    arrayOf("bbb", 2, false),
    arrayOf("CCC", 15, true),
    arrayOf("ccc", 3, false),
    arrayOf("DDD", 17, true),
    arrayOf("ddd", 4, false),
    arrayOf("EEE", 18, true),
    arrayOf("eee", 5, false),
    arrayOf("FFF", 19, true),
    arrayOf("fff", 6, false),
    arrayOf("GGG", 92, true),
    arrayOf("ggg", 0, false),
  )
  val model = object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = when (column) {
      0 -> String::class.java
      1 -> Number::class.java
      2 -> Boolean::class.javaObjectType
      else -> super.getColumnClass(column)
    }
  }
  val table = JTable(model)
  table.selectionModel.selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
  table.transferHandler = handler
  table.dropMode = DropMode.INSERT_ROWS
  table.dragEnabled = true
  table.fillsViewportHeight = true
  return table
}

private class TableRowTransferHandler : TransferHandler() {
  private var source: JComponent? = null // The JTable where the drag started
  private var selectedIndices = IntArray(0)
  private var addIndex = -1 // Location where items were added
  private var addCount = 0 // Number of items added.

  override fun createTransferable(c: JComponent): Transferable? {
    c.rootPane.glassPane.isVisible = true
    source = c
    val table = c as? JTable
    val model = table?.model as? DefaultTableModel ?: return null
    selectedIndices = table.selectedRows
    val transferredObjects = selectedIndices.map(model.dataVector::get)
    return object : Transferable {
      override fun getTransferDataFlavors() = arrayOf(FLAVOR)

      override fun isDataFlavorSupported(flavor: DataFlavor) = FLAVOR == flavor

      @Throws(UnsupportedFlavorException::class)
      override fun getTransferData(
        flavor: DataFlavor,
      ) = if (isDataFlavorSupported(flavor)) {
        transferredObjects
      } else {
        throw UnsupportedFlavorException(flavor)
      }
    }
  }

  override fun canImport(info: TransferSupport): Boolean {
    val canDrop = info.isDrop && info.isDataFlavorSupported(FLAVOR)
    (info.component as? JComponent)?.also {
      it.rootPane.glassPane.cursor = if (canDrop) {
        DragSource.DefaultMoveDrop
      } else {
        DragSource.DefaultMoveNoDrop
      }
    }
    return canDrop
  }

  override fun getSourceActions(c: JComponent) = COPY_OR_MOVE

  override fun importData(info: TransferSupport): Boolean {
    val target = info.component as? JTable
    val model = target?.model as? DefaultTableModel ?: return false
    val max = model.rowCount
    var index = if (info.isDrop) {
      (info.dropLocation as? JTable.DropLocation)?.row ?: -1
    } else {
      target.selectedRow
    }
    index = if (index in 0..<max) index else max
    addIndex = index
    val values = runCatching {
      info.transferable.getTransferData(FLAVOR) as? List<*>
    }.getOrNull().orEmpty()
    for (o in values) {
      model.insertRow(index, (o as? List<*>)?.toTypedArray())
      target.selectionModel.addSelectionInterval(index, index)
      index += 1
    }
    // The original rows need to be shifted only when they were dropped
    // into the same JTable. When dropped into another JTable, addIndex
    // refers to a row of the target, not the source.
    addCount = if (target == source && info.isDrop) values.size else 0
    target.requestFocusInWindow()
    return values.isNotEmpty()
  }

  override fun exportDone(
    c: JComponent,
    data: Transferable,
    action: Int,
  ) {
    cleanup(c, action == MOVE)
  }

  private fun cleanup(
    c: JComponent,
    remove: Boolean,
  ) {
    c.rootPane.glassPane.isVisible = false
    val model = (c as? JTable)?.model as? DefaultTableModel
    if (remove && model != null) {
      // Remove from the bottom so that the remaining indices stay valid.
      // Rows at or after the drop location were shifted down by the inserted rows.
      for (idx in selectedIndices.reversed()) {
        model.removeRow(if (addCount > 0 && idx >= addIndex) idx + addCount else idx)
      }
    }
    selectedIndices = IntArray(0)
    addCount = 0
    addIndex = -1
  }

  companion object {
    private val FLAVOR = DataFlavor(List::class.java, "List of items")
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
