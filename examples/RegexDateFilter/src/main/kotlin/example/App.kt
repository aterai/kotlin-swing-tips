package example

import java.awt.*
import java.awt.event.ItemEvent
import java.awt.event.MouseEvent
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableModel
import javax.swing.table.TableRowSorter

fun createUI(): Component {
  val log = JTextArea()
  log.isEditable = false

  val cal = Calendar.getInstance().also {
    it.set(2002, Calendar.DECEMBER, 31, 10, 30, 15)
  }
  val date = cal.time
  cal.add(Calendar.DATE, -2)
  val start = cal.time
  cal.add(Calendar.DATE, 9)
  val end = cal.time
  log.append(date.toString() + "\n") // -> Tue Dec 31 10:30:15 JST 2002

  val data = arrayOf(arrayOf(date), arrayOf(start), arrayOf(end))
  val tableModel = object : DefaultTableModel(data, arrayOf("Date")) {
    override fun getColumnClass(column: Int) = Date::class.java
  }
  val table = object : JTable(tableModel) {
    override fun getToolTipText(e: MouseEvent): String? {
      val idx = rowAtPoint(e.point)
      return if (idx >= 0) {
        val row = convertRowIndexToModel(idx)
        model.getValueAt(row, 0)?.toString()
      } else {
        super.getToolTipText(e)
      }
    }
  }
  table.fillsViewportHeight = true
  val sorter = TableRowSorter<TableModel>(tableModel)
  table.rowSorter = sorter

  // RowFilter.regexFilter
  val m1 = "12".toRegex().containsMatchIn(date.toString())
  log.append("String 12 find -> ${m1}\n") // false

  val m2 = "Dec".toRegex().containsMatchIn(date.toString())
  log.append("String Dec find -> ${m2}\n") // true

  // a customized RegexFilter
  val m3 = "12".toRegex().containsMatchIn(DateFormat.getDateInstance().format(date))
  log.append("DateFormat 12 find -> ${m3}\n") // true

  val p = JPanel(GridLayout(2, 1))
  p.add(JScrollPane(table))
  p.add(JScrollPane(log))

  return JPanel(BorderLayout()).also {
    it.add(makeBox(sorter, log), BorderLayout.NORTH)
    it.add(p)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeBox(
  sorter: TableRowSorter<TableModel>,
  log: JTextArea,
): Component {
  val field = JTextField("(?i)12")
  val r0 = JRadioButton("null", true)
  r0.addItemListener { e ->
    if (e.stateChange == ItemEvent.SELECTED) {
      sorter.rowFilter = null
    }
  }
  val r1 = JRadioButton("RowFilter.regexFilter")
  r1.addItemListener { e ->
    if (e.stateChange == ItemEvent.SELECTED) {
      sorter.rowFilter = getRegex(field, log)?.let {
        RowFilter.regexFilter<TableModel, Int>(it.pattern)
      }
    }
  }
  val r2 = JRadioButton("new RowFilter()")
  r2.addItemListener { e ->
    if (e.stateChange == ItemEvent.SELECTED) {
      sorter.rowFilter = getRegex(field, log)?.let { RegexDateFilter(it) }
    }
  }

  val p1 = JPanel(BorderLayout())
  p1.add(JLabel("regex:"), BorderLayout.WEST)
  p1.add(field)

  val p2 = JPanel()
  val bg = ButtonGroup()
  val box = Box.createVerticalBox() // JPanel(GridLayout(2, 1, 5, 5))
  box.border = BorderFactory.createEmptyBorder(5, 2, 5, 2)
  listOf(r0, r1, r2).forEach {
    bg.add(it)
    p2.add(it)
  }
  box.add(p1)
  box.add(p2)
  return box
}

// Returns null if the input is not a valid regular expression, so that all rows are shown
private fun getRegex(
  field: JTextField,
  log: JTextArea,
): Regex? = runCatching {
  field.text.toRegex()
}.onFailure {
  UIManager.getLookAndFeel().provideErrorFeedback(field)
  log.append("${it.message}\n")
}.getOrNull()

private class RegexDateFilter(
  private val pattern: Regex,
) : RowFilter<TableModel, Int>() {
  override fun include(entry: Entry<out TableModel, out Int>): Boolean {
    for (i in entry.valueCount - 1 downTo 0) {
      val v = entry.getValue(i)
      val b = if (v is Date) {
        pattern.containsMatchIn(DateFormat.getDateInstance().format(v))
      } else {
        pattern.containsMatchIn(entry.getStringValue(i))
      }
      if (b) {
        return true
      }
    }
    return false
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
