package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableModel
import javax.swing.table.TableRowSorter

fun createUI(): Component {
  val handler = CellIconTransferHandler()
  val columnNames = arrayOf("String", "Icon", "Boolean")
  val data = arrayOf(
    arrayOf("aaa", ColorIcon(Color.RED), true),
    arrayOf("bbb", ColorIcon(Color.GREEN), false),
    arrayOf("ccc", ColorIcon(Color.BLUE), true),
    arrayOf("ddd", ColorIcon(Color.ORANGE), true),
    arrayOf("eee", ColorIcon(Color.PINK), false),
    arrayOf("fff", ColorIcon(Color.CYAN), true),
  )
  val tableModel = object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = when (column) {
      0 -> String::class.java
      1 -> Icon::class.java
      2 -> Boolean::class.javaObjectType
      else -> super.getColumnClass(column)
    }
  }
  val table = JTable(tableModel)
  table.cellSelectionEnabled = true
  // Restrict both the row and column selection so that only one cell can be dragged
  table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
  table.transferHandler = handler
  table.dragEnabled = true
  table.fillsViewportHeight = true
  val sorter = TableRowSorter(table.model)
  table.rowSorter = sorter

  val model = DefaultListModel<Icon>()
  val list = JList(model)
  list.layoutOrientation = JList.HORIZONTAL_WRAP
  list.visibleRowCount = 0
  list.fixedCellWidth = 16
  list.fixedCellHeight = 16
  list.cellRenderer = IconListCellRenderer()
  list.transferHandler = handler

  val clearButton = JButton("clear")
  clearButton.addActionListener {
    model.clear()
    sorter.setRowFilter(null)
  }

  val filterButton = JButton("filter")
  filterButton.addActionListener {
    val filter = object : RowFilter<TableModel, Int>() {
      override fun include(entry: Entry<out TableModel, out Int>) =
        model.isEmpty || contains(entry)

      private fun contains(entry: Entry<out TableModel, out Int>): Boolean {
        val i = entry.identifier
        return i >= 0 && model.contains(entry.model.getValueAt(i, 1))
      }
    }
    sorter.setRowFilter(filter)
  }
  val box = Box.createHorizontalBox()
  box.add(clearButton)
  box.add(filterButton)

  val p = JPanel(BorderLayout(5, 5))
  p.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  p.add(JScrollPane(list))
  p.add(box, BorderLayout.EAST)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.SOUTH)
    it.add(JScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

private class CellIconTransferHandler : TransferHandler() {
  override fun createTransferable(c: JComponent): Transferable? {
    val icon = (c as? JTable)?.let { getSelectedValue(it) } as? Icon
    // Returning null prevents a drag or copy from starting on a non-icon cell
    return icon?.let { IconTransferable(it) }
  }

  private fun getSelectedValue(table: JTable): Any? {
    val row = table.selectedRow
    val col = table.selectedColumn
    // The row can be -1 while a column is still selected, e.g. after filtering
    return if (row >= 0 && col >= 0) table.getValueAt(row, col) else null
  }

  override fun canImport(info: TransferSupport) =
    info.component is JList<*> && info.isDataFlavorSupported(ICON_FLAVOR)

  override fun getSourceActions(c: JComponent) = COPY

  override fun importData(info: TransferSupport): Boolean {
    // The paste action calls importData directly without calling canImport
    val list = info.component.takeIf { canImport(info) } as? JList<*>

    @Suppress("UNCHECKED_CAST")
    val model = list?.model as? DefaultListModel<Icon>
    val icon = runCatching {
      info.transferable.getTransferData(ICON_FLAVOR) as? Icon
    }.getOrNull()
    val importable = model != null && icon != null
    if (importable) {
      model.addElement(icon)
    }
    return importable
  }

  companion object {
    val ICON_FLAVOR = DataFlavor(Icon::class.java, "Icon")
  }
}

private class IconTransferable(
  private val icon: Icon,
) : Transferable {
  override fun getTransferDataFlavors() =
    arrayOf(CellIconTransferHandler.ICON_FLAVOR)

  override fun isDataFlavorSupported(flavor: DataFlavor) =
    CellIconTransferHandler.ICON_FLAVOR == flavor

  @Throws(UnsupportedFlavorException::class)
  override fun getTransferData(flavor: DataFlavor): Any {
    if (!isDataFlavorSupported(flavor)) {
      throw UnsupportedFlavorException(flavor)
    }
    return icon
  }
}

private class IconListCellRenderer<E : Icon> : ListCellRenderer<E> {
  private val renderer = JLabel()

  override fun getListCellRendererComponent(
    list: JList<out E>,
    value: E?,
    index: Int,
    isSelected: Boolean,
    cellHasFocus: Boolean,
  ) = renderer.also { renderer.icon = value }
}

private class ColorIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(x, y)
    g2.paint = color
    g2.fillRect(1, 1, iconWidth - 2, iconHeight - 2)
    g2.dispose()
  }

  override fun getIconWidth() = 12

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
