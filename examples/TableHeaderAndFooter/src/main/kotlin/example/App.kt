package example

import java.awt.*
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.JTableHeader
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel

fun createUI(): Component {
  val table = JTable(makeModel())
  table.autoCreateRowSorter = true
  val footer = JTableHeader(table.columnModel)
  footer.table = table
  // WindowsTableHeaderUI replaces a UIResource default renderer with its
  // XPDefaultRenderer, which overwrites the UI's header field with
  // table.getTableHeader(). The footer UI would then fail to uninstall its
  // mouse listener on a LookAndFeel change, and the duplicated listeners
  // would move a dragged column twice. A non-UIResource renderer that
  // delegates to the table header's renderer avoids this.
  footer.defaultRenderer =
    TableCellRenderer { t, value, isSelected, hasFocus, row, column ->
      val r = table.tableHeader.defaultRenderer
      r.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column)
    }
  val south = JScrollPane()
  val vp = JViewport()
  vp.view = footer
  south.columnHeader = vp
  val p = JPanel(BorderLayout())
  p.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  p.add(JScrollPane(table))
  p.add(south, BorderLayout.SOUTH)
  return JPanel(BorderLayout()).also {
    it.add(p)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeModel(): TableModel {
  val columnNames = arrayOf("String", "Integer", "Boolean")
  val data = arrayOf<Array<Any>>(
    arrayOf("aaa", 12, true),
    arrayOf("bbb", 5, false),
    arrayOf("CCC", 92, true),
    arrayOf("DDD", 0, false),
    arrayOf("eee", 22, true),
    arrayOf("fff", 6, false),
    arrayOf("ggg", 83, true),
    arrayOf("hhh", 9, false),
    arrayOf("iii", 31, true),
    arrayOf("jjj", 4, false),
    arrayOf("kkk", 75, true),
    arrayOf("lll", 8, false),
    arrayOf("mmm", 77, true),
    arrayOf("nnn", 2, false),
    arrayOf("OOO", 68, true),
    arrayOf("PPP", 7, false),
  )
  return object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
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
