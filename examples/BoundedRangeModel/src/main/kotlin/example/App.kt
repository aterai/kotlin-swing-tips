package example

import java.awt.*
import java.awt.event.MouseEvent
import java.awt.geom.AffineTransform
import javax.swing.*
import javax.swing.event.MouseInputAdapter
import javax.swing.table.DefaultTableCellRenderer
import javax.swing.table.DefaultTableModel
import kotlin.math.roundToInt

private val highlightedRows = mutableSetOf<Int>()
private val model = DefaultTableModel(0, 2)
private val table = object : JTable(model) {
  override fun updateUI() {
    setDefaultRenderer(Any::class.java, null)
    super.updateUI()
    val renderer = DefaultTableCellRenderer()
    setDefaultRenderer(
      Any::class.java,
    ) { tbl, value, isSelected, hasFocus, row, column ->
      renderer
        .getTableCellRendererComponent(
          tbl,
          value,
          isSelected,
          hasFocus,
          row,
          column,
        ).also {
          if (highlightedRows.contains(row)) {
            it.background = Color.YELLOW
          } else {
            it.background = if (isSelected) {
              tbl.selectionBackground
            } else {
              tbl.background
            }
          }
        }
    }
    fillsViewportHeight = true
  }
}
private val scroll = JScrollPane(table)
private val label = JLabel()

// The default scroll bar of JScrollPane uses the unit increment of the JTable,
// whereas a plain JScrollBar would scroll by only one pixel
private val scrollbar: JScrollBar = scroll.verticalScrollBar

private class HighlightBarHandler : MouseInputAdapter() {
  override fun mousePressed(e: MouseEvent) {
    processHighlightBarMouseEvent(e)
  }

  override fun mouseDragged(e: MouseEvent) {
    processHighlightBarMouseEvent(e)
  }

  private fun processHighlightBarMouseEvent(e: MouseEvent) {
    val m = scrollbar.model
    val range = m.maximum - m.minimum
    // The icon is painted inside the border, so exclude the insets
    val r = SwingUtilities.calculateInnerArea(label, null)
    val v = m.minimum + (e.y - r.y) / r.getHeight() * range
    // Center the thumb on the mouse pointer
    m.value = (v - m.extent / 2.0).roundToInt()
  }
}

private fun updateHighlightedRows() {
  for (i in 0..<table.rowCount) {
    if (PATTERN == table.getValueAt(i, 0)) {
      highlightedRows.add(i)
    }
  }
}

private class HighlightIcon : Icon {
  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val container = SwingUtilities.getAncestorOfClass(JViewport::class.java, table)
    val viewport = container as? JViewport ?: return
    val viewRect = viewport.bounds
    val tableRect = table.bounds
    val innerRect = SwingUtilities.calculateInnerArea(label, null)

    // Paint the background
    g.color = Color.WHITE
    g.fillRect(innerRect.x, innerRect.y, innerRect.width, innerRect.height)
    val sy = innerRect.getHeight() / tableRect.getHeight()
    val at = AffineTransform.getScaleInstance(1.0, sy)

    // Paint the highlighted rows
    g.color = Color.YELLOW
    highlightedRows.forEach { viewIndex ->
      val r = table.getCellRect(viewIndex, 0, true)
      val s = at.createTransformedShape(r).bounds
      g.fillRect(x, innerRect.y + s.y, iconWidth, 2.coerceAtLeast(s.height - 2))
    }

    // Paint the thumb
    if (scrollbar.isVisible) {
      val thumbRect = Rectangle(viewRect)
      thumbRect.y = viewport.viewPosition.y
      g.color = THUMB_COLOR
      val r = at.createTransformedShape(thumbRect).bounds
      g.fillRect(x, innerRect.y + r.y, iconWidth, r.height)
      g.color = THUMB_COLOR.darker()
      g.drawRect(x, innerRect.y + r.y, iconWidth - 1, r.height - 1)
    }
  }

  override fun getIconWidth() = 14

  override fun getIconHeight() = scroll.height
}

private val THUMB_COLOR = Color(0, 0, 255, 50)
private const val PATTERN = "Swing"

fun createUI(): Component {
  for (i in 0..<100) {
    val o = if (i % 19 == 0 || i % 17 == 0) PATTERN else "Java"
    model.addRow(arrayOf(o, ""))
  }
  scrollbar.model.addChangeListener { label.repaint() }
  label.icon = HighlightIcon()
  val inner = BorderFactory.createLineBorder(Color.BLACK)
  val outer = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  label.border = BorderFactory.createCompoundBorder(outer, inner)
  val handler = HighlightBarHandler()
  label.addMouseListener(handler)
  label.addMouseMotionListener(handler)
  val button = JToggleButton("highlight")
  button.addActionListener {
    highlightedRows.clear()
    if (button.isSelected) {
      updateHighlightedRows()
    }
    table.repaint()
    label.repaint()
  }
  val box = Box.createHorizontalBox()
  box.add(Box.createHorizontalGlue())
  box.add(button)
  return JPanel(BorderLayout()).also {
    it.add(scroll)
    it.add(label, BorderLayout.EAST)
    it.add(box, BorderLayout.SOUTH)
    it.preferredSize = Dimension(320, 240)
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
