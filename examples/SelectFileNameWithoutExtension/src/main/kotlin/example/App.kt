package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.ContainerAdapter
import java.awt.event.ContainerEvent
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import javax.swing.*

fun createUI(): Component {
  val log = JTextArea()
  val defaultButton = JButton("Default")
  defaultButton.addActionListener {
    showOpenDialog(JFileChooser(), log)
  }

  val listViewButton = JButton("ListView")
  listViewButton.addActionListener {
    val chooser = JFileChooser()
    descendants(chooser)
      .filterIsInstance<JList<*>>()
      .firstOrNull()
      ?.also { addCellEditorListener(it) }
    showOpenDialog(chooser, log)
  }

  val detailsViewButton = JButton("DetailsView")
  detailsViewButton.addActionListener {
    val chooser = JFileChooser()
    val cmd = "viewTypeDetails"
    val detailsAction = chooser.actionMap[cmd]
    detailsAction?.actionPerformed(
      ActionEvent(chooser, ActionEvent.ACTION_PERFORMED, cmd),
    )
    descendants(chooser)
      .filterIsInstance<JTable>()
      .firstOrNull()
      ?.also { addCellEditorFocusListener(it) }
    showOpenDialog(chooser, log)
  }

  val p1 = JPanel()
  val title1 = "The cell editor selects the whole file name"
  p1.setBorder(BorderFactory.createTitledBorder(title1))
  p1.add(defaultButton)

  val p2 = JPanel()
  val title2 = "The cell editor selects the file name without the extension"
  p2.setBorder(BorderFactory.createTitledBorder(title2))
  p2.add(listViewButton)
  p2.add(detailsViewButton)

  val p = JPanel(GridLayout(2, 1))
  p.add(p1)
  p.add(p2)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun showOpenDialog(
  chooser: JFileChooser,
  log: JTextArea,
) {
  val retValue = chooser.showOpenDialog(log.rootPane)
  if (retValue == JFileChooser.APPROVE_OPTION) {
    log.text = chooser.selectedFile.absolutePath
  }
}

fun descendants(parent: Container): List<Component> =
  parent.components
    .filterIsInstance<Container>()
    .flatMap { listOf(it) + descendants(it) }

private fun selectWithoutExtension(editor: JTextField) {
  // Run after FilePane calls JTextField#selectAll() when editing starts
  EventQueue.invokeLater {
    val name = editor.getText()
    val end = name.lastIndexOf('.')
    // A leading dot (e.g. ".gitignore") is not treated as an extension separator
    editor.select(0, if (end > 0) end else name.length)
  }
}

private fun addCellEditorListener(list: JList<*>) {
  val readOnly = UIManager.getBoolean("FileChooser.readOnly")
  if (!readOnly) {
    list.addContainerListener(object : ContainerAdapter() {
      override fun componentAdded(e: ContainerEvent) {
        val c = e.child
        if (c is JTextField && "Tree.cellEditor" == c.getName()) {
          selectWithoutExtension(c)
        }
      }
    })
  }
}

private fun addCellEditorFocusListener(table: JTable) {
  val readOnly = UIManager.getBoolean("FileChooser.readOnly")
  val columnModel = table.columnModel
  if (!readOnly && columnModel.columnCount > 0) {
    val column = columnModel.getColumn(0)
    val editor = column.cellEditor as? DefaultCellEditor
    val field = editor?.component as? JTextField ?: return
    field.addFocusListener(object : FocusAdapter() {
      override fun focusGained(e: FocusEvent) {
        selectWithoutExtension(field)
      }
    })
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
