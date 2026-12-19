package example

import java.awt.*
import javax.swing.*
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.table.DefaultTableCellRenderer
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableRowSorter

private val WARNING_COLOR = Color(0xFF_C8_C8)

private val field = JTextField("ab+")
private val renderer = HighlightTableCellRenderer()
private val columnNames = arrayOf("A", "B")
private val data = arrayOf(
  arrayOf("aaa", "bb aa cc"),
  arrayOf("bbb", "def"),
  arrayOf("ccc bbb aaa bbb aae abe", "xxx"),
  arrayOf("ddd aaa bbb bbb", "cc bb aa"),
  arrayOf("cc cc bb bb aaa bb bb e", "xxx"),
  arrayOf("ddd aaa b bb bb", "cc bb aa"),
)
private val model = object : DefaultTableModel(data, columnNames) {
  override fun getColumnClass(column: Int) = String::class.java
}
private val sorter = TableRowSorter(model)

fun createUI(): Component {
  val table = JTable(model)
  table.fillsViewportHeight = true
  table.rowSorter = sorter
  table.setDefaultRenderer(String::class.java, renderer)

  val dl = object : DocumentListener {
    override fun insertUpdate(e: DocumentEvent) {
      fireDocumentChangeEvent()
    }

    override fun removeUpdate(e: DocumentEvent) {
      fireDocumentChangeEvent()
    }

    override fun changedUpdate(e: DocumentEvent) {
      // not needed
    }
  }
  field.document.addDocumentListener(dl)
  fireDocumentChangeEvent()

  val sp = JPanel(BorderLayout(5, 5))
  sp.add(JLabel("regex pattern:"), BorderLayout.WEST)
  sp.add(field)
  sp.add(Box.createVerticalStrut(2), BorderLayout.SOUTH)
  sp.border = BorderFactory.createTitledBorder("Search")

  return JPanel(BorderLayout(5, 5)).also {
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.add(sp, BorderLayout.NORTH)
    it.add(JScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

fun fireDocumentChangeEvent() {
  field.background = Color.WHITE
  val regex = field.text.trim()
  runCatching {
    // An empty pattern matches all rows and adds no highlights
    val pattern = regex.toRegex()
    sorter.setRowFilter(RowFilter.regexFilter(regex))
    renderer.pattern = pattern
  }.onFailure {
    // Keep the rows and highlights of the last valid pattern
    field.background = WARNING_COLOR
  }
}

private class HighlightTableCellRenderer : DefaultTableCellRenderer() {
  var pattern = "".toRegex()

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    val txt = highlight(value?.toString() ?: "", isSelected)
    return super.getTableCellRendererComponent(
      table,
      txt,
      isSelected,
      hasFocus,
      row,
      column,
    )
  }

  private fun highlight(
    txt: String,
    isSelected: Boolean,
  ): String {
    val fgc = if (isSelected) "#FF1616" else "#000000"
    val buf = StringBuilder("<html>")
    var pos = 0
    // Skip empty matches (e.g. "a*"), Regex#findAll(...) advances past them by itself
    pattern.findAll(txt).map { it.range }.filterNot { it.isEmpty() }.forEach {
      val end = it.last + 1
      buf
        .append(txt, pos, it.first)
        .append("<span style='color:$fgc;background-color:#FFFF00'>")
        .append(txt, it.first, end)
        .append("</span>")
      pos = end
    }
    // Return the original text if there is nothing to highlight
    return if (pos > 0) buf.append(txt.substring(pos)).toString() else txt
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel")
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
