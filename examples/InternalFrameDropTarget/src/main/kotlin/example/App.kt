package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.DragSource
import javax.swing.*
import javax.swing.table.DefaultTableModel

fun createUI(): Component {
  val dp = JDesktopPane()
  val handler = TableRowTransferHandler()
  val f1 = JInternalFrame("11111111", true, true, true, true)
  f1.add(JScrollPane(createDragAndDropTable(handler)))
  f1.isOpaque = false
  dp.add(f1, 1, 1)
  f1.setBounds(0, 0, 240, 160)

  val f2 = JInternalFrame("22222222", true, true, true, true)
  f2.add(JScrollPane(createDragAndDropTable(handler)))
  dp.add(f2, 1, 0)
  f2.setBounds(50, 50, 240, 160)
  f2.isOpaque = false

  EventQueue.invokeLater { dp.allFrames.forEach { it.isVisible = true } }
  return JPanel(BorderLayout()).also {
    it.add(dp)
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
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
  table.tableHeader.reorderingAllowed = false
  return table
}

private class TableRowTransferHandler : TransferHandler() {
  private var source: JComponent? = null
  private val selectedIndices = mutableListOf<Int>()
  private var addIndex = -1 // Location where items were added
  private var addCount = 0 // Number of items added.

  override fun createTransferable(c: JComponent): Transferable? {
    c.rootPane.glassPane.isVisible = true
    source = c
    selectedIndices.clear()
    val table = c as? JTable
    val model = table?.model as? DefaultTableModel ?: return null
    for (i in table.selectedRows) {
      selectedIndices.add(i)
    }
    val transferredObjects = selectedIndices.map(model.dataVector::get).toList()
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

  private fun getInternalFrame(c: Component?) =
    c?.let {
      SwingUtilities.getAncestorOfClass(JInternalFrame::class.java, it)
    } as? JInternalFrame

  private fun canDropTable(info: TransferSupport): Boolean {
    val c = info.component
    val p = SwingUtilities.getAncestorOfClass(JDesktopPane::class.java, c)
    return c is JTable && p is JDesktopPane && isVisibleAtDropPoint(info, p, c)
  }

  // Even if the drop point is inside the target JTable, it may be hidden behind
  // another JInternalFrame (e.g. the front frame that contains the drag source).
  // Accept the drop only if the topmost JInternalFrame at that point owns the target.
  private fun isVisibleAtDropPoint(
    info: TransferSupport,
    dp: JDesktopPane,
    target: Component,
  ): Boolean {
    val pt = SwingUtilities.convertPoint(target, info.dropLocation.dropPoint, dp)
    val deepest = SwingUtilities.getDeepestComponentAt(dp, pt.x, pt.y)
    val frame = getInternalFrame(target)
    return frame != null && getInternalFrame(deepest) == frame
  }

  override fun canImport(info: TransferSupport): Boolean {
    val isSupported = info.isDataFlavorSupported(FLAVOR) && canDropTable(info)
    val canDrop = info.isDrop && isSupported
    val comp = info.component
    val dp = SwingUtilities.getAncestorOfClass(JDesktopPane::class.java, comp)
    val glassPane = (dp as? JComponent)?.rootPane?.glassPane ?: return false
    glassPane.cursor = if (canDrop) {
      DragSource.DefaultMoveDrop
    } else {
      DragSource.DefaultMoveNoDrop
    }
    return canDrop
  }

  override fun getSourceActions(c: JComponent) = COPY_OR_MOVE

  override fun importData(info: TransferSupport): Boolean {
    val target = info.component as? JTable
    val model = target?.model as? DefaultTableModel ?: return false
    val rowCount = model.rowCount
    var index = if (info.isDrop) {
      (info.dropLocation as? JTable.DropLocation)?.row ?: -1
    } else {
      target.selectedRow
    }
    index = if (index in 0..<rowCount) index else rowCount
    addIndex = index
    val values = runCatching {
      info.transferable.getTransferData(FLAVOR) as? List<*>
    }.getOrNull().orEmpty()
    for (o in values) {
      model.insertRow(index, (o as? List<*>)?.toTypedArray())
      target.selectionModel.addSelectionInterval(index, index)
      index += 1
    }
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
    if (remove && selectedIndices.isNotEmpty()) {
      val selectedList = if (addCount > 0) {
        // Rows moved within the same table: shift the original indices below the inserted rows
        selectedIndices.map { if (it >= addIndex) it + addCount else it }
      } else {
        selectedIndices.toList()
      }
      ((c as? JTable)?.model as? DefaultTableModel)?.also { model ->
        for (i in selectedList.indices.reversed()) {
          model.removeRow(selectedList[i])
        }
      }
    }
    selectedIndices.clear()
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
