package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.io.File
import javax.swing.*

fun createUI(): Component {
  val log = JTextArea()
  val check = JCheckBox("isMultiSelection")
  val button1 = JButton("Default")
  button1.addActionListener {
    val chooser = JFileChooser()
    showOpenDialog(chooser, check.isSelected, log)
  }

  val button2 = JButton("TransferHandler")
  button2.addActionListener {
    val chooser = JFileChooser()
    chooser.transferHandler = FileChooserTransferHandler()
    showOpenDialog(chooser, check.isSelected, log)
  }
  val p = JPanel()
  p.border = BorderFactory.createTitledBorder("JFileChooser")
  p.add(button1)
  p.add(button2)
  p.add(check)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun showOpenDialog(
  chooser: JFileChooser,
  multi: Boolean,
  log: JTextArea,
) {
  chooser.isMultiSelectionEnabled = multi
  val retValue = chooser.showOpenDialog(log.rootPane)
  if (retValue == JFileChooser.APPROVE_OPTION) {
    // In multi-selection mode, log all selected files, not just the first one
    val files = if (multi) chooser.selectedFiles else arrayOf(chooser.selectedFile)
    log.text = ""
    for (f in files) {
      log.append(f.absolutePath + "\n")
    }
  }
}

private class FileChooserTransferHandler : TransferHandler() {
  override fun canImport(support: TransferSupport) = support.isDrop &&
    support.isDataFlavorSupported(DataFlavor.javaFileListFlavor) &&
    support.component is JFileChooser

  override fun importData(support: TransferSupport): Boolean = runCatching {
    val fc = support.component as? JFileChooser ?: return false
    val t = support.transferable
    val list = t.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
    val files = list?.filterIsInstance<File>()?.toTypedArray()
    if (fc.isMultiSelectionEnabled) {
      fc.selectedFiles = files
    } else {
      val f = files?.firstOrNull() ?: return false
      if (f.isDirectory) {
        fc.currentDirectory = f
      } else {
        fc.selectedFile = f
      }
    }
    true
  }.getOrNull() ?: false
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
