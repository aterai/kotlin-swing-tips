package example

import java.awt.*
import java.awt.event.ActionListener
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellEditor
import javax.swing.table.TableCellRenderer

fun createUI(): Component {
  val columnNames = arrayOf("Integer", "Answer")
  val data = arrayOf<Array<Any>>(
    arrayOf(1, Answer.A),
    arrayOf(2, Answer.B),
    arrayOf(3, Answer.C),
    arrayOf(4, Answer.C),
    arrayOf(5, Answer.A),
  )
  val model = object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass
  }
  val table = object : JTable(model) {
    override fun updateUI() {
      super.updateUI()
      val column = getColumnModel().getColumn(1)
      column.cellRenderer = RadioButtonsRenderer()
      column.cellEditor = RadioButtonsEditor()
    }
  }
  table.putClientProperty("terminateEditOnFocusLost", true)
  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(table))
    it.preferredSize = Dimension(320, 240)
  }
}

private enum class Answer {
  A,
  B,
  C,
}

private class RadioButtonsPanel : JPanel() {
  private val group = ButtonGroup()

  val buttons: List<AbstractButton>
    get() = group.elements.toList()

  // Returns null if no button is selected
  val selectedAnswer: Answer?
    get() = group.selection?.actionCommand?.let { Answer.valueOf(it) }

  init {
    layout = BoxLayout(this, BoxLayout.X_AXIS)
    for (a in Answer.entries) {
      val b = createButton(a.name)
      add(b)
      group.add(b)
    }
  }

  fun updateSelectedButton(v: Any?) {
    // Prevent the selection of the previous cell from remaining
    // when the value is not an Answer
    group.clearSelection()
    if (v is Answer) {
      buttons.firstOrNull { it.actionCommand == v.name }?.isSelected = true
      // buttons[v.ordinal].isSelected = true
    }
  }
}

private fun createButton(title: String): JRadioButton {
  val b = JRadioButton(title)
  b.actionCommand = title
  b.isFocusable = false
  b.isRolloverEnabled = false
  return b
}

private class RadioButtonsRenderer : TableCellRenderer {
  private val panel = RadioButtonsPanel()

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ) = panel.also { it.updateSelectedButton(value) }
}

private class RadioButtonsEditor :
  AbstractCellEditor(),
  TableCellEditor {
  private var panel: RadioButtonsPanel? = null

  override fun getTableCellEditorComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    row: Int,
    column: Int,
  ): Component {
    // Create a new panel for each edit, because WindowsLookAndFeel remembers
    // the last painted state of each button and would play a fade animation
    // from the state of the previously edited cell if the buttons were reused
    val p = RadioButtonsPanel()
    val al = ActionListener { fireEditingStopped() }
    p.buttons.forEach { it.addActionListener(al) }
    p.updateSelectedButton(value)
    panel = p
    return p
  }

  override fun getCellEditorValue(): Any? = panel?.selectedAnswer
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
