package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import javax.swing.*

private const val CANCEL_KEY = "cancelSelection"
private val log = JTextArea()

fun createUI(): Component {
  val button0 = JButton("Default")
  button0.addActionListener { openDefaultFileChooser() }
  val p0 = JPanel()
  val t0 = "JFileChooser resizing may result in incorrect cell editor positioning"
  p0.setBorder(BorderFactory.createTitledBorder(t0))
  p0.add(button0)
  val button1 = JButton("JFileChooser")
  button1.addActionListener { openFileChooserWithListener() }
  val button2 = JButton("Dialog")
  button2.addActionListener { openFileChooserWithDialogListener() }
  val p1 = JPanel()
  val t1 = "override ComponentListener#componentResized to cancel editing"
  p1.setBorder(BorderFactory.createTitledBorder(t1))
  p1.add(button1)
  p1.add(button2)
  val p = JPanel(GridLayout(2, 1))
  p.add(p0)
  p.add(p1)
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun openDefaultFileChooser() {
  showOpenDialog(JFileChooser())
}

private fun openFileChooserWithListener() {
  val chooser = JFileChooser()
  chooser.addComponentListener(CancelEditListener(chooser))
  showOpenDialog(chooser)
}

private fun openFileChooserWithDialogListener() {
  val chooser = object : JFileChooser() {
    override fun createDialog(parent: Component?): JDialog {
      val dialog = super.createDialog(parent)
      dialog.addComponentListener(CancelEditListener(this))
      return dialog
    }
  }
  showOpenDialog(chooser)
}

private fun showOpenDialog(chooser: JFileChooser) {
  val retValue = chooser.showOpenDialog(log.rootPane)
  if (retValue == JFileChooser.APPROVE_OPTION) {
    log.text = chooser.selectedFile.absolutePath
  }
}

private class CancelEditListener(
  private val chooser: JFileChooser,
) : ComponentAdapter() {
  override fun componentResized(e: ComponentEvent?) {
    // sun.swing.FilePane#cancelEdit() is private, and
    // JFileChooser#setSelectedFile(null) applies (renames) the edit instead of canceling it
    descendants(chooser).forEach { c ->
      if (c is JTable && c.isEditing) {
        // DetailsView: cancel the file name editor of the JTable
        c.cellEditor.cancelCellEditing()
      } else if (c is JTextField && c.parent is JList<*>) {
        // ListView: the file name editor is a JTextField added to the JList
        cancelListEdit(c)
      }
    }
  }

  private fun cancelListEdit(editor: Component) {
    // The FilePane "cancelSelection" action calls FilePane#cancelEdit() while editing.
    // Note: JFileChooser's own "cancelSelection" action closes the dialog,
    // so search only the ancestors below the JFileChooser.
    generateSequence(editor.parent) { it.parent }
      .takeWhile { it != chooser }
      .filterIsInstance<JComponent>()
      .firstOrNull { it.actionMap.get(CANCEL_KEY) != null }
      ?.also {
        val e = ActionEvent(it, ActionEvent.ACTION_PERFORMED, CANCEL_KEY)
        it.actionMap.get(CANCEL_KEY).actionPerformed(e)
      }
  }

  private fun descendants(parent: Container): List<Component> = parent.components
    .filterIsInstance<Container>()
    .flatMap { listOf(it) + descendants(it) }
}

fun main() {
  EventQueue.invokeLater {
    JFrame().apply {
      runCatching {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
      }.onFailure {
        it.printStackTrace()
        Toolkit.getDefaultToolkit().beep()
      }
      defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
      contentPane.add(createUI())
      pack()
      setLocationRelativeTo(null)
      isVisible = true
    }
  }
}
