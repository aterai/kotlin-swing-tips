package example

import java.awt.*
import java.awt.event.ActionEvent
import javax.swing.*
import javax.swing.event.AncestorEvent
import javax.swing.event.AncestorListener

private val model = SpinnerNumberModel(0, -1, 3, 1)
private val combo = JComboBox(SortOrder.entries.toTypedArray())

fun createUI(): Component {
  val log = JTextArea()
  val fileChooser = createFileChooser()
  val button = object : JButton("open") {
    override fun updateUI() {
      super.updateUI()
      SwingUtilities.updateComponentTreeUI(fileChooser)
    }
  }
  button.addActionListener {
    val retValue = fileChooser.showOpenDialog(button.rootPane)
    if (retValue == JFileChooser.APPROVE_OPTION) {
      log.text = fileChooser.selectedFile.absolutePath
    }
  }
  val p = JPanel()
  p.border = BorderFactory.createTitledBorder("JFileChooser")
  p.add(JLabel("SortKey column:"))
  p.add(JSpinner(model))
  p.add(combo)
  p.add(button)
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createFileChooser() = object : JFileChooser() {
  private var handler: AncestorListener? = null

  override fun updateUI() {
    removeAncestorListener(handler)
    super.updateUI()
    handler = object : AncestorListener {
      override fun ancestorAdded(e: AncestorEvent) {
        val fc = e.component as? JFileChooser ?: return
        setViewTypeDetails(fc)
        descendants(e.component)
          .filterIsInstance<JTable>()
          .firstOrNull()
          ?.also { table ->
            val column = model.number.toInt()
            val order = combo.getItemAt(combo.selectedIndex)
            setTableSortKey(table, column, order)
          }
      }

      override fun ancestorRemoved(e: AncestorEvent) {
        // not needed
      }

      override fun ancestorMoved(e: AncestorEvent) {
        // not needed
      }
    }
    addAncestorListener(handler)
  }
}

private fun setTableSortKey(table: JTable, column: Int, order: SortOrder) {
  val sorter = table.rowSorter
  if (sorter != null) {
    // An UNSORTED key is treated the same as no key, otherwise it would
    // prevent the sort column from being changed the next time
    val unsorted = sorter.sortKeys.all { it.sortOrder == SortOrder.UNSORTED }
    if (column < 0) {
      sorter.sortKeys = listOf<RowSorter.SortKey>()
    } else if (unsorted && column < table.columnCount) {
      sorter.sortKeys = listOf(RowSorter.SortKey(column, order))
    }
  }
}

fun setViewTypeDetails(fc: JFileChooser) {
  val cmd = "viewTypeDetails"
  val act = fc.actionMap[cmd]
  act?.actionPerformed(ActionEvent(fc, ActionEvent.ACTION_PERFORMED, cmd))
}

fun descendants(parent: Container): List<Component> =
  parent.components
    .filterIsInstance<Container>()
    .flatMap { listOf(it) + descendants(it) }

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
