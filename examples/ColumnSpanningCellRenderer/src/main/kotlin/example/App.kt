package example

import java.awt.*
import java.util.Locale
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellRenderer

fun createUI(): Component {
  val see = "See Also: Constant Field Values"
  val columnNames = arrayOf("AAA", "BBB")
  val data = arrayOf(
    arrayOf(makeOptionPaneDescription("error"), see),
    arrayOf(makeOptionPaneDescription("information"), see),
    arrayOf(makeOptionPaneDescription("question"), see),
    arrayOf(makeOptionPaneDescription("warning"), see),
  )
  val model = object : DefaultTableModel(data, columnNames) {
    override fun isCellEditable(
      row: Int,
      column: Int,
    ) = false
  }
  val table = object : JTable(model) {
    override fun updateUI() {
      setColumnCellRenderer(null)
      super.updateUI()
      setColumnCellRenderer(ColumnSpanningCellRenderer())
    }

    private fun setColumnCellRenderer(renderer: TableCellRenderer?) {
      val cm = getColumnModel()
      for (i in 0..<cm.columnCount) {
        val c = cm.getColumn(i)
        c.cellRenderer = renderer
        c.minWidth = 50
      }
    }
  }

  table.autoCreateRowSorter = true
  table.tableHeader.reorderingAllowed = false
  table.rowSelectionAllowed = true
  table.fillsViewportHeight = true
  table.showVerticalLines = false
  table.intercellSpacing = Dimension(0, 1)
  table.rowHeight = 56
  val renderer = ColumnSpanningCellRenderer()
  for (i in 0..<table.columnModel.columnCount) {
    table.columnModel.getColumn(i).also {
      it.cellRenderer = renderer
      it.minWidth = 50
    }
  }
  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeOptionPaneDescription(type: String): OptionPaneDescription {
  val key = type + "Icon"
  val icon = UIManager.getIcon("OptionPane.$key")
  val fmt = "public static final int %s_MESSAGE%nUsed for %s messages."
  val text = fmt.format(type.uppercase(Locale.ENGLISH), type)
  return OptionPaneDescription(key, icon, text)
}

private class ColumnSpanningCellRenderer : TableCellRenderer {
  private val textArea = JTextArea(2, 999_999)
  private val label = JLabel()
  private val iconLabel = JLabel()
  private val scroll = JScrollPane(textArea)
  private val renderer = JPanel(BorderLayout())

  init {
    scroll.verticalScrollBarPolicy = ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER
    scroll.horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
    scroll.border = BorderFactory.createEmptyBorder()
    scroll.viewportBorder = BorderFactory.createEmptyBorder()
    scroll.isOpaque = false
    scroll.viewport.isOpaque = false
    textArea.border = BorderFactory.createEmptyBorder()
    textArea.margin = Insets(0, 0, 0, 0)
    textArea.foreground = Color.RED
    textArea.isEditable = false
    textArea.isFocusable = false
    textArea.isOpaque = false
    iconLabel.border = BorderFactory.createEmptyBorder(0, 4, 0, 4)
    iconLabel.isOpaque = false
    val inside = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    val outside = BorderFactory.createMatteBorder(0, 0, 1, 1, Color.GRAY)
    label.border = BorderFactory.createCompoundBorder(outside, inside)
    renderer.background = textArea.background
    renderer.isOpaque = true
    renderer.add(label, BorderLayout.NORTH)
    renderer.add(iconLabel, BorderLayout.WEST)
    renderer.add(scroll)
  }

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    // All columns share the icon and text stored in the first column of the same row
    val modelRow = table.convertRowIndexToModel(row)
    val o = table.model.getValueAt(modelRow, ICON_COLUMN)
    val d =
      o as? OptionPaneDescription ?: OptionPaneDescription(o?.toString() ?: "", null, "")
    iconLabel.icon = d.icon
    textArea.text = d.text

    val isIconColumn = column == ICON_COLUMN
    iconLabel.isVisible = isIconColumn
    label.text = if (isIconColumn) d.title else value?.toString() ?: ""

    // Shift the text horizontally so that it appears to continue from the previous column.
    // The y-coordinate of the cell must not be used because the text always starts at the top.
    val x = table.getCellRect(row, column, false).x
    val textX = if (isIconColumn) x else x - iconLabel.preferredSize.width
    scroll.viewport.viewPosition = Point(textX, 0)

    val bgc = if (isSelected) Color.ORANGE else Color.WHITE
    renderer.background = bgc
    // NimbusLookAndFeel paints the background of a JTextArea even if it is not opaque
    textArea.background = bgc
    return renderer
  }

  companion object {
    private const val ICON_COLUMN = 0
  }
}

private data class OptionPaneDescription(
  val title: String,
  val icon: Icon?,
  val text: String,
) {
  // Used by TableRowSorter to compare the values of the first column
  override fun toString() = title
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
