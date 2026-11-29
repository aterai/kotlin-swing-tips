package example

import java.awt.*
import java.awt.geom.Line2D
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel

fun createUI(): Component {
  val scroll = JScrollPane(createTable())
  return JPanel(GridLayout(2, 1)).also {
    it.add(JScrollPane(createTable()))
    it.add(JLayer<JScrollPane>(scroll, VerticalRulesLayerUI()))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel(): TableModel {
  val columnNames = arrayOf("A1", "B1", "A2", "B2")
  val data = arrayOf<Array<Any>>(
    arrayOf(1, 33, 5, 7),
    arrayOf(2, 35, 6, 11),
    arrayOf(3, 34, 7, 12),
    arrayOf(4, 35, 8, 9),
  )
  return object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
  }
}

private fun createTable(): JTable {
  return object : JTable(createModel()) {
    override fun updateUI() {
      super.updateUI()
      setFillsViewportHeight(true)
      setShowVerticalLines(false)
      setShowHorizontalLines(false)
      setIntercellSpacing(Dimension())
      setAutoCreateRowSorter(true)
      getTableHeader().setReorderingAllowed(false)
    }

    override fun prepareRenderer(
      renderer: TableCellRenderer,
      row: Int,
      column: Int,
    ): Component {
      val c = super.prepareRenderer(renderer, row, column)
      if (c is JComponent) {
        c.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 3))
      }
      return c
    }
  }
}

private class VerticalRulesLayerUI : LayerUI<JScrollPane>() {
  override fun paint(g: Graphics, c: JComponent) {
    super.paint(g, c)
    val scroll = (c as? JLayer<*>)?.view as? JScrollPane ?: return
    paintVerticalRules(g, scroll)
  }

  private fun paintVerticalRules(g: Graphics, scroll: JScrollPane) {
    val table = scroll.viewport.view as? JTable ?: return
    // Use the view column count, as getCellRect(...) expects a view column index
    val columnCount = table.columnCount
    if (columnCount > 0 && columnCount % 2 == 0) {
      val g2 = g.create() as? Graphics2D ?: return
      g2.paint = UIManager.getColor("Table.gridColor")
      val cell = table.getCellRect(0, columnCount / 2 - 1, false)
      // Convert from JTable coordinates to JScrollPane (= JLayer) coordinates,
      // taking the JScrollPane border insets and horizontal scrolling into account
      val pt = SwingUtilities.convertPoint(table, cell.x + cell.width, 0, scroll)
      val r = SwingUtilities.calculateInnerArea(scroll, null)
      val x1 = pt.x.toDouble()
      g2.draw(Line2D.Double(x1, r.getY(), x1, r.maxY))
      val x2 = x1 + 2.0
      g2.draw(Line2D.Double(x2, r.getY(), x2, r.maxY))
      g2.dispose()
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
