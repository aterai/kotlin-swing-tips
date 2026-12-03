package example

import java.awt.*
import java.io.File
import javax.swing.*

fun createUI(): Component {
  val fileChooser = object : JFileChooser() {
    override fun approveSelection() {
      val file: File? = selectedFile
      // Check the dialog type first to avoid an unnecessary file system access
      val overwrite = dialogType == SAVE_DIALOG && file?.exists() == true
      if (!overwrite || showConfirmDialog(file) == JOptionPane.YES_OPTION) {
        super.approveSelection()
      }
    }

    private fun showConfirmDialog(file: File?): Int {
      val message = "<html>%s already exists.<br>Do you want to replace it?"
        .format(file?.absolutePath)
      return JOptionPane.showConfirmDialog(
        this,
        message,
        "Save As",
        JOptionPane.YES_NO_OPTION,
      )
    }
  }

  val log = JTextArea()
  val button = JButton("Override JFileChooser#approveSelection()")
  button.addActionListener {
    val result = fileChooser.showSaveDialog(log.rootPane)
    if (result == JFileChooser.APPROVE_OPTION) {
      log.append("${fileChooser.selectedFile}\n")
    }
  }
  val p = JPanel(GridBagLayout())
  p.border = BorderFactory.createCompoundBorder(
    BorderFactory.createEmptyBorder(20, 20, 20, 20),
    BorderFactory.createTitledBorder("JFileChooser#showSaveDialog(...)"),
  )
  p.add(button)

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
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
