package example

import java.awt.*
import javax.swing.*
import javax.swing.plaf.ColorUIResource
import javax.swing.plaf.UIResource
import javax.swing.plaf.synth.SynthTableUI
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellEditor
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel

fun createUI(): Component {
  val menuBar = JMenuBar()
  menuBar.add(LookAndFeelUtils.createLookAndFeelMenu())
  return JPanel(BorderLayout()).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = menuBar }
    val table = RoundedSelectionTable(createTableModel())
    table.autoCreateRowSorter = true
    it.add(createScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createScrollPane(view: Component): JScrollPane {
  val scroll = JScrollPane(view)
  scroll.background = Color.WHITE
  scroll.viewport.setOpaque(false)
  scroll.viewportBorder = BorderFactory.createEmptyBorder(1, 2, 1, 2)
  return scroll
}

fun createTableModel(): TableModel {
  val columnNames = arrayOf("String", "Integer", "Boolean")
  val data = arrayOf<Array<Any>>(
    arrayOf("aaa", 12, true),
    arrayOf("bbb", 5, false),
    arrayOf("CCC", 92, true),
    arrayOf("DDD", 0, false),
    arrayOf("eee", 32, true),
    arrayOf("fff", 8, false),
    arrayOf("ggg", 64, true),
    arrayOf("hhh", 1, false),
  )
  return object : DefaultTableModel(data, columnNames) {
    // Do not derive the class from the cell value, as it becomes null
    // when an empty string is entered in the Integer column.
    override fun getColumnClass(column: Int): Class<*> = when (column) {
      1 -> Int::class.javaObjectType
      2 -> Boolean::class.javaObjectType
      else -> String::class.java
    }
  }
}

private class RoundedSelectionTable(
  model: TableModel,
) : JTable(model) {
  override fun updateUI() {
    // Changing to Nimbus LAF and back doesn't reset look and feel of JTable completely
    // https://bugs.openjdk.org/browse/JDK-6788475
    // Set a temporary ColorUIResource to avoid this issue
    setSelectionForeground(ColorUIResource(Color.RED))
    setSelectionBackground(ColorUIResource(Color.RED))
    super.updateUI()
    isOpaque = false
    isFocusable = false
    setCellSelectionEnabled(true)
    setShowGrid(false)
    intercellSpacing = Dimension()
    background = Color(0x0, true)
    setRowHeight(20)
    // SynthTableUI#uninstallDefaults() restores the default renderers that were
    // replaced when it was installed, after JTable#updateUI() has updated the UI
    // of the current default renderers, so update them again here.
    for (renderer in defaultRenderersByColumnClass.values) {
      (renderer as? JComponent)?.updateUI()
    }
    if (getUI() is SynthTableUI) {
      setDefaultRenderer(
        Boolean::class.javaObjectType,
        SynthBooleanTableCellRenderer2(),
      )
    }
  }

  override fun prepareRenderer(
    renderer: TableCellRenderer,
    row: Int,
    column: Int,
  ): Component {
    val c = super.prepareRenderer(renderer, row, column)
    if (c is JComponent) {
      c.isOpaque = false
    }
    return c
  }

  override fun prepareEditor(
    editor: TableCellEditor,
    row: Int,
    column: Int,
  ): Component {
    val c = super.prepareEditor(editor, row, column)
    if (c is JComponent) {
      c.isOpaque = false
    }
    return c
  }

  // Changing the selection of a cell may also change the rounded corners of the
  // adjacent cells, so repaint the whole table.
  override fun changeSelection(
    rowIndex: Int,
    columnIndex: Int,
    toggle: Boolean,
    extend: Boolean,
  ) {
    super.changeSelection(rowIndex, columnIndex, toggle, extend)
    repaint()
  }

  override fun paintComponent(g: Graphics) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.paint = getSelectionBackground()
    // The selected cells are always the intersections of the selected rows and
    // columns, so each pair of contiguous ranges forms a single rectangle.
    val columnRanges = getContiguousRanges(selectedColumns)
    for (rows in getContiguousRanges(selectedRows)) {
      for (columns in columnRanges) {
        val r = getCellRect(rows.first, columns.first, true)
        r.add(getCellRect(rows.last, columns.last, true))
        g2.fillRoundRect(r.x, r.y, r.width - 1, r.height - 1, ARC, ARC)
      }
    }
    g2.dispose()
    super.paintComponent(g)
  }

  companion object {
    private const val ARC = 8

    // Split the sorted indices into ranges of contiguous indices.
    private fun getContiguousRanges(indices: IntArray): List<IntRange> {
      val ranges = mutableListOf<IntRange>()
      var start = 0
      for (i in 1..indices.size) {
        if (i == indices.size || indices[i] != indices[i - 1] + 1) {
          ranges.add(indices[start]..indices[i - 1])
          start = i
        }
      }
      return ranges
    }
  }
}

private class SynthBooleanTableCellRenderer2 :
  JCheckBox(),
  TableCellRenderer {
  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    horizontalAlignment = CENTER
    name = "Table.cellRenderer"
    if (isSelected) {
      foreground = resolveColor(table.selectionForeground)
      background = resolveColor(table.selectionBackground)
    } else {
      foreground = resolveColor(table.foreground)
      background = resolveColor(table.background)
    }
    setSelected(value == true)
    return this
  }

  override fun isOpaque() = false

  private fun resolveColor(c: Color) = if (c is UIResource) Color(c.rgb) else c
}

private object LookAndFeelUtils {
  private var lookAndFeel = UIManager.getLookAndFeel().javaClass.name

  fun createLookAndFeelMenu(): JMenu {
    val menu = JMenu("LookAndFeel")
    val buttonGroup = ButtonGroup()
    for (info in UIManager.getInstalledLookAndFeels()) {
      val b = JRadioButtonMenuItem(info.name, info.className == lookAndFeel)
      initLookAndFeelAction(info, b)
      menu.add(b)
      buttonGroup.add(b)
    }
    return menu
  }

  fun initLookAndFeelAction(
    info: UIManager.LookAndFeelInfo,
    b: AbstractButton,
  ) {
    val cmd = info.className
    b.text = info.name
    b.actionCommand = cmd
    b.hideActionText = true
    b.addActionListener { setLookAndFeel(cmd) }
  }

  @Throws(
    ClassNotFoundException::class,
    InstantiationException::class,
    IllegalAccessException::class,
    UnsupportedLookAndFeelException::class,
  )
  private fun setLookAndFeel(newLookAndFeel: String) {
    val oldLookAndFeel = lookAndFeel
    if (oldLookAndFeel != newLookAndFeel) {
      UIManager.setLookAndFeel(newLookAndFeel)
      lookAndFeel = newLookAndFeel
      updateLookAndFeel()
    }
  }

  private fun updateLookAndFeel() {
    for (window in Window.getWindows()) {
      SwingUtilities.updateComponentTreeUI(window)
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
