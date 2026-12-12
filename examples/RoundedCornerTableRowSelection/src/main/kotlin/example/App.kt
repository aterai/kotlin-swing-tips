package example

import java.awt.*
import java.awt.geom.RoundRectangle2D
import javax.swing.*
import javax.swing.table.DefaultTableCellRenderer
import javax.swing.table.DefaultTableModel

fun createUI(): Component {
  val table = makeTable()
  table.autoCreateRowSorter = true
  val scroll = JScrollPane(table)
  scroll.background = Color.WHITE
  scroll.viewport.background = Color.WHITE
  scroll.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  return JPanel(BorderLayout()).also {
    it.add(scroll)
    it.isOpaque = true
    it.background = Color.WHITE
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeTable(): JTable {
  val columnNames = arrayOf("A", "B", "C", "Integer")
  val data = arrayOf<Array<Any>>(
    arrayOf("aaa", "aa", "a", 12),
    arrayOf("bbb", "bb", "b", 5),
    arrayOf("ccc", "cc", "c", 92),
    arrayOf("ddd", "dd", "d", 0),
  )
  val model = object : DefaultTableModel(data, columnNames) {
    // Do not derive the class from the cell value, as it becomes null
    // when an empty string is entered in the Integer column.
    override fun getColumnClass(column: Int): Class<*> = when (column) {
      3 -> Int::class.javaObjectType
      else -> String::class.java
    }
  }
  return object : JTable(model) {
    override fun updateUI() {
      super.updateUI()
      setRowHeight(24)
      intercellSpacing = Dimension(0, 3)
      setShowGrid(false)
      setRowSelectionAllowed(true)
      val columns = getColumnModel()
      val r = RoundSelectionRenderer()
      for (i in 0..<columns.columnCount) {
        columns.getColumn(i).cellRenderer = r
      }
    }
  }
}

private class RoundSelectionRenderer : DefaultTableCellRenderer() {
  private var firstColumn = false
  private var lastColumn = false
  private var leadRow = false

  override fun paintComponent(g: Graphics) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    val shape = createSelectionShape()
    g2.color = background.brighter()
    g2.fill(shape)
    if (leadRow) {
      g2.color = background
      g2.draw(shape)
    }
    g2.dispose()
    super.paintComponent(g)
  }

  // Extend the sides adjacent to other cells beyond the cell bounds so that
  // their rounded corners and borders are clipped and the row looks continuous.
  private fun createSelectionShape(): Shape {
    val left = if (firstColumn) 0.0 else -ARC
    val right = width - 1.0 + if (lastColumn) 0.0 else ARC
    val height = height - 1.0
    return RoundRectangle2D.Double(left, 0.0, right - left, height, ARC, ARC)
  }

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    val c = super.getTableCellRendererComponent(
      table,
      value,
      isSelected,
      false,
      row,
      column,
    )
    if (c is JLabel) {
      c.border = BorderFactory.createEmptyBorder(0, 5, 0, 5)
      c.isOpaque = false
      c.horizontalAlignment = if (value is Number) RIGHT else LEFT
    }
    firstColumn = column == 0
    lastColumn = column == table.columnCount - 1
    leadRow = table.selectionModel.leadSelectionIndex == row
    return c
  }

  companion object {
    private const val ARC = 6.0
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
