package example

import java.awt.*
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel

fun createUI(): Component {
  val table1 = createTable1()
  val table2 = createTable2()
  val tabs = JTabbedPane()
  tabs.addTab("HeaderRenderer", JScrollPane(table1))
  tabs.addTab("JLayer", JLayer(JScrollPane(table2), SortingLayerUI()))
  val tables = listOf(table1, table2)
  val button = JButton("clear SortKeys")
  button.addActionListener {
    tables.forEach { it.rowSorter.sortKeys = null }
  }
  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())
  return JPanel(BorderLayout()).also {
    EventQueue.invokeLater { it.rootPane.setJMenuBar(mb) }
    it.add(tabs)
    it.add(button, BorderLayout.SOUTH)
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
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
  }
}

private fun createTable1(): JTable {
  val table = object : JTable(createModel()) {
    override fun updateUI() {
      super.updateUI()
      val cm = getColumnModel()
      val r = ColumnHeaderRenderer()
      for (i in 0..<cm.columnCount) {
        cm.getColumn(i).setHeaderRenderer(r)
      }
    }
  }
  table.setAutoCreateRowSorter(true)
  return table
}

private fun createTable2(): JTable {
  val table = JTable(createModel())
  table.setAutoCreateRowSorter(true)
  return table
}

private class ColumnHeaderRenderer : TableCellRenderer {
  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    val renderer = table.getTableHeader().defaultRenderer
    val highlighted = isSortingColumn(table, column) || isSelected
    val c = renderer.getTableCellRendererComponent(
      table,
      value,
      highlighted,
      hasFocus,
      row,
      column,
    )
    if (highlighted) {
      c.background = SORTING_COLOR
    }
    return c
  }

  private fun isSortingColumn(table: JTable, column: Int) = table.rowSorter
    ?.sortKeys
    ?.firstOrNull()
    ?.let { column == table.convertColumnIndexToView(it.column) }
    ?: false

  companion object {
    private val SORTING_COLOR = Color(0xA4_CF_EF)
  }
}

private class SortingLayerUI : LayerUI<JScrollPane>() {
  override fun installUI(c: JComponent?) {
    super.installUI(c)
    if (c is JLayer<*>) {
      c.setLayerEventMask(
        AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK,
      )
    }
  }

  override fun uninstallUI(c: JComponent?) {
    if (c is JLayer<*>) {
      c.setLayerEventMask(0)
    }
    super.uninstallUI(c)
  }

  override fun paint(g: Graphics, c: JComponent?) {
    super.paint(g, c)
    if (c is JLayer<*>) {
      val r = c
        .view
        ?.takeIf { JScrollPane::class.java.isInstance(it) }
        ?.let { JScrollPane::class.java.cast(it) }
        ?.viewport
        ?.view
        ?.takeIf { JTable::class.java.isInstance(it) }
        ?.let { JTable::class.java.cast(it) }
        ?.let { getSortingColumnBounds(c, it) }
        ?: Rectangle()
      if (!r.isEmpty) {
        val g2 = g.create() as? Graphics2D ?: return
        g2.paint = UNDERLINE_COLOR
        g2.fill(r)
        g2.dispose()
      }
    }
  }

  override fun processMouseEvent(e: MouseEvent, l: JLayer<out JScrollPane?>?) {
    super.processMouseEvent(e, l)
    val c = e.component
    if (c is JTableHeader && e.getID() == MouseEvent.MOUSE_CLICKED) {
      c.repaint()
    }
  }

  override fun processMouseMotionEvent(e: MouseEvent, l: JLayer<out JScrollPane?>?) {
    val c = e.component
    if (c is JTableHeader && e.getID() == MouseEvent.MOUSE_DRAGGED) {
      c.repaint()
    }
  }

  private fun getSortingColumnBounds(layer: JLayer<*>, table: JTable): Rectangle {
    val sortingColumn = table.rowSorter
      ?.sortKeys
      ?.firstOrNull()
      ?.let { table.convertColumnIndexToView(it.column) }
      ?: -1
    return if (sortingColumn >= 0) {
      val header = table.getTableHeader()
      val r = getSortingRect(table, sortingColumn)
      val h = r.height / 6
      r.y += r.height - h
      r.height = h
      // Clip to the visible area of the header so that the underline is not painted
      // outside the column header viewport when the table is scrolled horizontally
      // or the sorting column is dragged out of the header
      val visible = r.intersection(header.visibleRect)
      SwingUtilities.convertRectangle(header, visible, layer)
    } else {
      Rectangle()
    }
  }

  private fun getSortingRect(table: JTable, sortingColumn: Int): Rectangle {
    val header = table.getTableHeader()
    val r = header.getHeaderRect(sortingColumn)
    val draggedColumn = header.getDraggedColumn()
    if (draggedColumn != null) {
      val modelIndex = draggedColumn.getModelIndex()
      val viewIndex = table.convertColumnIndexToView(modelIndex)
      if (viewIndex == sortingColumn) {
        r.x += header.getDraggedDistance()
      }
    }
    return r
  }

  companion object {
    private val UNDERLINE_COLOR = Color(0x64_FE_AE_FF, true)
  }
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
