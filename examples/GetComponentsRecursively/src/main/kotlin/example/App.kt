package example

import java.awt.*
import java.awt.event.ActionEvent
import javax.swing.*

fun createUI(): Component {
  val log = JTextArea()

  val defaultButton = JButton("Default")
  defaultButton.addActionListener {
    openFile(JFileChooser(), log)
  }

  val detailsButton = JButton("Details View")
  detailsButton.addActionListener { e ->
    val chooser = JFileChooser()
    val cmd = "viewTypeDetails"
    val act = chooser.actionMap[cmd]
    act?.actionPerformed(ActionEvent(e.source, ActionEvent.ACTION_PERFORMED, cmd))
    descendants(chooser)
      .filterIsInstance<JTable>()
      .firstOrNull()
      ?.autoResizeMode = JTable.AUTO_RESIZE_LAST_COLUMN
    openFile(chooser, log)
  }

  val p = JPanel()
  p.border = BorderFactory.createTitledBorder("JFileChooser")
  p.add(defaultButton)
  p.add(detailsButton)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun openFile(
  chooser: JFileChooser,
  log: JTextArea,
) {
  val result = chooser.showOpenDialog(log.rootPane)
  if (result == JFileChooser.APPROVE_OPTION) {
    log.text = chooser.selectedFile.absolutePath
  }
}

// Only Container children are traversed; this is enough for Swing because
// every JComponent is a Container.
fun descendants(parent: Container): List<Component> = parent.components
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
