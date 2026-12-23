package example

import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.AffineTransform
import java.util.Objects
import javax.swing.*
import javax.swing.event.TableModelEvent
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellEditor
import javax.swing.table.TableCellRenderer

fun createUI(): Component {
  val columnNames = arrayOf("RowHeader", "Description")
  val d0 = """
    0000
    1
    2
    3
    4
    5
    6
    7
    8
    9
    10
  """.trimIndent()
  val d1 = "1111111"
  val d2 = """
    2222222222222
    1
    2
    3
  """.trimIndent()
  val data = arrayOf(
    arrayOf(RowHeader("aaa", isExpandable = true, isSelected = false), d0),
    arrayOf(RowHeader("bbb", isExpandable = false, isSelected = false), d1),
    arrayOf(RowHeader("ccc", isExpandable = true, isSelected = false), d2),
  )
  val model = object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass

    override fun isCellEditable(
      row: Int,
      column: Int,
    ) = column == 0
  }
  val defaultHeight = 20
  val table = object : JTable(model) {
    override fun updateUI() {
      super.updateUI()
      autoCreateRowSorter = true
      surrendersFocusOnKeystroke = true
      setRowHeight(defaultHeight)
      setDefaultRenderer(RowHeader::class.java, RowHeaderRenderer())
      setDefaultEditor(RowHeader::class.java, RowHeaderEditor())
      val column = getColumnModel().getColumn(1)
      column.cellRenderer = TextAreaCellRenderer()
      column.preferredWidth = 160
    }
  }
  table.model.addTableModelListener { e ->
    if (e.type == TableModelEvent.UPDATE && e.column == 0) {
      val modelRow = e.firstRow
      val row = table.convertRowIndexToView(modelRow)
      val header = table.model.getValueAt(modelRow, 0) as? RowHeader
      val height = if (header?.isSelected == true) {
        // The columns may have been reordered by the user
        val column = table.convertColumnIndexToView(1)
        val renderer = table.getCellRenderer(row, column)
        table.prepareRenderer(renderer, row, column).preferredSize.height
      } else {
        defaultHeight
      }
      table.setRowHeight(row, height)
    }
  }
  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

private class TextAreaCellRenderer : TableCellRenderer {
  private val textArea = JTextArea()

  init {
    textArea.lineWrap = true
    textArea.border = BorderFactory.createEmptyBorder(4, 4, 4, 4)
  }

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    textArea.font = table.font
    textArea.text = value?.toString() ?: ""
    textArea.setSize(table.getCellRect(row, column, true).width, 0)
    return textArea
  }
}

private data class RowHeader(
  val title: String,
  val isExpandable: Boolean,
  val isSelected: Boolean,
) {
  override fun equals(other: Any?) =
    if (this === other) {
      true
    } else {
      other is RowHeader &&
        isExpandable == other.isExpandable &&
        isSelected == other.isSelected &&
        title == other.title
    }

  override fun hashCode() = Objects.hash(title, isExpandable, isSelected)

  // TableRowSorter compares the values as strings
  override fun toString() = title
}

private class RowHeaderPanel : JPanel(BorderLayout()) {
  private val label = JLabel(" ")
  val check = JCheckBox()

  init {
    label.border = BorderFactory.createEmptyBorder(2, 4, 2, 0)
    check.isOpaque = false
    check.icon = CheckIcon()
    val box = Box.createHorizontalBox().also {
      it.add(label)
      it.add(Box.createHorizontalGlue())
      it.add(check)
    }
    add(box, BorderLayout.NORTH)
  }

  override fun isOpaque() = true

  fun setRowHeader(header: RowHeader) {
    label.text = header.title
    check.isVisible = header.isExpandable
    check.isSelected = header.isSelected
  }
}

private class RowHeaderRenderer : TableCellRenderer {
  private val panel = RowHeaderPanel()

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    if (value is RowHeader) {
      panel.setRowHeader(value)
    }
    return panel
  }
}

private class RowHeaderEditor :
  AbstractCellEditor(),
  TableCellEditor {
  private val panel = RowHeaderPanel()
  private var rowHeader: RowHeader? = null

  init {
    panel.check.addActionListener {
      rowHeader = rowHeader?.let {
        RowHeader(it.title, it.isExpandable, panel.check.isSelected)
      }
      fireEditingStopped()
    }
    panel.addMouseListener(object : MouseAdapter() {
      override fun mousePressed(e: MouseEvent) {
        fireEditingStopped()
      }
    })
  }

  override fun getTableCellEditorComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    row: Int,
    column: Int,
  ): Component {
    if (value is RowHeader) {
      rowHeader = value
      // The editor is shared by all rows, so reset the check box to the state of this row
      panel.setRowHeader(value)
    }
    return panel
  }

  override fun getCellEditorValue() = rowHeader
}

private class CheckIcon : Icon {
  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    if (c is AbstractButton) {
      val txt = if (c.isSelected) "∧" else "∨"
      g2.translate(x, y)
      g2.fill(createFlattenedGlyph(g2, c.font, txt))
    }
    g2.dispose()
  }

  // Scale the tall and narrow glyph to a wide one and center it in the icon
  private fun createFlattenedGlyph(
    g2: Graphics2D,
    font: Font,
    txt: String,
  ): Shape {
    val glyph = font.createGlyphVector(g2.fontRenderContext, txt).outline
    val r = glyph.bounds2D
    val at = AffineTransform.getTranslateInstance(
      (iconWidth - GLYPH_WIDTH) / 2.0,
      (iconHeight - GLYPH_HEIGHT) / 2.0,
    )
    at.scale(GLYPH_WIDTH / r.width, GLYPH_HEIGHT / r.height)
    at.translate(-r.x, -r.y)
    return at.createTransformedShape(glyph)
  }

  override fun getIconWidth() = 12

  override fun getIconHeight() = 12

  companion object {
    private const val GLYPH_WIDTH = 10.0
    private const val GLYPH_HEIGHT = 5.0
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
