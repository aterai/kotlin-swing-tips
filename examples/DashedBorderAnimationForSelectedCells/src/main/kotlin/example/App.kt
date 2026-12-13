package example

import java.awt.*
import java.awt.event.FocusEvent
import java.awt.geom.Area
import java.awt.geom.Path2D
import java.awt.geom.PathIterator
import javax.swing.*
import javax.swing.event.ChangeEvent
import javax.swing.plaf.ColorUIResource
import javax.swing.plaf.LayerUI
import javax.swing.plaf.UIResource
import javax.swing.plaf.synth.SynthTableUI
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellEditor
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel
import kotlin.math.ceil

fun createUI(): Component {
  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())
  val scroll = createScrollPane(TranslucentCellSelectionTable(createModel()))
  return JPanel(BorderLayout()).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = mb }
    it.add(JLayer(scroll, TranslucentCellSelectionLayerUI()))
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

fun createModel(): TableModel {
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
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
  }
}

private class TranslucentCellSelectionTable(
  model: TableModel,
) : JTable(model) {
  override fun updateUI() {
    // Changing to Nimbus LAF and back doesn't reset look and feel of JTable completely
    // https://bugs.openjdk.org/browse/JDK-6788475
    // Set a temporary ColorUIResource to avoid this issue
    setSelectionForeground(ColorUIResource(Color.RED))
    setSelectionBackground(ColorUIResource(Color.RED))
    super.updateUI()
    // SynthTableUI#uninstallDefaults() restores the default renderers that were
    // replaced when it was installed, after JTable#updateUI() has updated the UI
    // of the current default renderers, so update them again here.
    for (renderer in defaultRenderersByColumnClass.values) {
      (renderer as? JComponent)?.updateUI()
    }
    setCellSelectionEnabled(true)
    setShowGrid(false)
    intercellSpacing = Dimension(3, 3)
    autoCreateRowSorter = true
    background = Color(0x0, true)
    setRowHeight(20)
    if (getUI() is SynthTableUI) {
      setDefaultRenderer(
        Boolean::class.javaObjectType,
        SynthBooleanTableCellRenderer(),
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
    c.foreground = foreground
    c.background = Color(0x0, true)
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

  override fun changeSelection(
    rowIndex: Int,
    columnIndex: Int,
    toggle: Boolean,
    extend: Boolean,
  ) {
    super.changeSelection(rowIndex, columnIndex, toggle, extend)
    repaint()
  }

  override fun editingStopped(e: ChangeEvent?) {
    super.editingStopped(e)
    repaint()
  }
}

private class TranslucentCellSelectionLayerUI : LayerUI<JScrollPane>() {
  private var focusedTable: JTable? = null
  private var borderStroke = BORDER_STROKE1
  private val animator = Timer(480) {
    focusedTable?.also {
      if (!it.isEditing) {
        borderStroke = if (borderStroke === BORDER_STROKE1) {
          BORDER_STROKE2
        } else {
          BORDER_STROKE1
        }
        repaintSelectedCells(it)
      }
    }
  }

  override fun installUI(c: JComponent?) {
    super.installUI(c)
    if (c is JLayer<*>) {
      c.setLayerEventMask(AWTEvent.FOCUS_EVENT_MASK)
    }
  }

  override fun uninstallUI(c: JComponent?) {
    animator.stop()
    if (c is JLayer<*>) {
      c.setLayerEventMask(0)
    }
    super.uninstallUI(c)
  }

  override fun processFocusEvent(e: FocusEvent, l: JLayer<out JScrollPane?>?) {
    super.processFocusEvent(e, l)
    if (e.getID() == FocusEvent.FOCUS_GAINED) {
      focusedTable = getTable(l)
      animator.start()
    } else {
      animator.stop()
    }
  }

  override fun paint(g: Graphics, c: JComponent?) {
    super.paint(g, c)
    val tbl = getTable(c)
    if (tbl == null || tbl.isEditing || !hasSelectedCells(tbl)) {
      return
    }
    val area = Area()
    getSelectedCellRects(tbl).forEach { r ->
      val rect = SwingUtilities.convertRectangle(tbl, r, c)
      area.add(Area(rect))
    }
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    val ics = tbl.intercellSpacing
    val sbc = tbl.selectionBackground
    val fillColor = Color(sbc.red, sbc.green, sbc.blue, 0x32)
    g2.stroke = borderStroke
    for (a in splitIntoSingleLoopAreas(area)) {
      val r = a.bounds
      r.width -= ics.width - 1
      r.height -= ics.height - 1
      g2.paint = fillColor
      g2.fill(r)
      g2.paint = sbc
      g2.draw(r)
    }
    g2.dispose()
  }

  companion object {
    private const val WIDTH = 2f
    private const val MITER = 5f
    private val DASH = floatArrayOf(4f, 2f)
    private val BORDER_STROKE1 = BasicStroke(
      WIDTH,
      BasicStroke.CAP_BUTT,
      BasicStroke.JOIN_MITER,
      MITER,
      DASH,
      0f,
    )
    private val BORDER_STROKE2 = BasicStroke(
      WIDTH,
      BasicStroke.CAP_BUTT,
      BasicStroke.JOIN_MITER,
      MITER,
      DASH,
      2f,
    )

    private fun hasSelectedCells(tbl: JTable) =
      tbl.selectedRowCount > 0 && tbl.selectedColumnCount > 0

    private fun getSelectedCellRects(tbl: JTable): List<Rectangle> {
      val list = mutableListOf<Rectangle>()
      for (row in tbl.selectedRows) {
        for (col in tbl.selectedColumns) {
          if (tbl.isCellSelected(row, col)) {
            list.add(tbl.getCellRect(row, col, true))
          }
        }
      }
      return list
    }

    private fun repaintSelectedCells(tbl: JTable) {
      getSelectedCellRects(tbl).reduceOrNull { a, b -> a.union(b) }?.also {
        // Grow the dirty region by the stroke width, since the dashed border
        // is drawn centered on the edge of the selected area.
        val w = ceil(WIDTH).toInt()
        it.grow(w, w)
        tbl.repaint(it)
      }
    }

    private fun getTable(c: Component?): JTable? {
      val sp = (c as? JLayer<*>)?.view
      val v = (sp as? JScrollPane)?.viewport?.view
      return v as? JTable
    }

    fun splitIntoSingleLoopAreas(area: Area): List<Area> {
      val subAreas = mutableListOf<Area>()
      val path = Path2D.Double()
      val pi = area.getPathIterator(null)
      val coords = DoubleArray(6)
      while (!pi.isDone) {
        val pathSegmentType = pi.currentSegment(coords)
        when (pathSegmentType) {
          PathIterator.SEG_MOVETO -> path.moveTo(
            coords[0],
            coords[1],
          )

          PathIterator.SEG_LINETO -> path.lineTo(
            coords[0],
            coords[1],
          )

          PathIterator.SEG_QUADTO -> path.quadTo(
            coords[0],
            coords[1],
            coords[2],
            coords[3],
          )

          PathIterator.SEG_CUBICTO -> path.curveTo(
            coords[0],
            coords[1],
            coords[2],
            coords[3],
            coords[4],
            coords[5],
          )

          PathIterator.SEG_CLOSE -> path.also {
            it.closePath()
            subAreas.add(Area(it))
            it.reset()
          }
        }
        pi.next()
      }
      return subAreas
    }
  }
}

private class SynthBooleanTableCellRenderer :
  JCheckBox(),
  TableCellRenderer {
  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    horizontalAlignment = CENTER
    name = "Table.cellRenderer"
    if (isSelected) {
      foreground = unwrap(table.selectionForeground)
      background = unwrap(table.selectionBackground)
    } else {
      foreground = unwrap(table.foreground)
      background = unwrap(table.background)
    }
    setSelected(value as? Boolean == true)
    return this
  }

  override fun isOpaque() = false

  private fun unwrap(c: Color) = if (c is UIResource) Color(c.rgb) else c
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
