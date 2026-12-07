package example

import com.sun.java.swing.plaf.windows.WindowsFileChooserUI
import java.awt.*
import javax.swing.*
import javax.swing.plaf.metal.MetalFileChooserUI

val log = JTextArea()

fun createUI(): Component {
  val metalButton = JButton("Metal")
  metalButton.addActionListener {
    showSaveDialog(createEncodingFileChooser(), metalButton)
  }

  val windowsButton = JButton("Alignment: Right")
  windowsButton.addActionListener {
    showSaveDialog(createWindowsFileChooser(), windowsButton)
  }

  val defaultButton = JButton("Default")
  defaultButton.addActionListener {
    showSaveDialog(JFileChooser(), defaultButton)
  }

  val p = JPanel().also {
    it.border = BorderFactory.createTitledBorder("JFileChooser")
    it.add(metalButton)
    it.add(windowsButton)
    it.add(defaultButton)
  }
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun showSaveDialog(
  fileChooser: JFileChooser,
  c: JComponent,
) {
  val retValue = fileChooser.showSaveDialog(c.rootPane)
  if (retValue == JFileChooser.APPROVE_OPTION) {
    val path = fileChooser.selectedFile.absolutePath
    // Only the Metal-based chooser has an additional encoding selector
    val ui = fileChooser.ui
    log.text = if (ui is EncodingFileChooserUI) {
      "$path\nEncoding: ${ui.combo.selectedItem}"
    } else {
      path
    }
  }
}

private fun createEncodingFileChooser() = object : JFileChooser() {
  override fun updateUI() {
    super.updateUI()
    setUI(EncodingFileChooserUI(this))
    resetChoosableFileFilters()
  }
}

private fun createWindowsFileChooser() = object : JFileChooser() {
  override fun updateUI() {
    super.updateUI()
    val tmp = object : WindowsFileChooserUI(this) {
      override fun installComponents(fc: JFileChooser) {
        super.installComponents(fc)
        SwingUtils
          .descendants(bottomPanel)
          .filterIsInstance<JLabel>()
          .forEach {
            it.alignmentX = Component.RIGHT_ALIGNMENT
            it.horizontalAlignment = SwingConstants.RIGHT
          }
      }
    }
    setUI(tmp)
    resetChoosableFileFilters()
  }
}

private class EncodingFileChooserUI(
  chooser: JFileChooser,
) : MetalFileChooserUI(chooser) {
  val combo = JComboBox(arrayOf("UTF-8", "UTF-16", "Shift_JIS", "EUC-JP"))

  override fun installComponents(fc: JFileChooser) {
    super.installComponents(fc)
    val bottomPanel = bottomPanel

    val label = object : JLabel("Encoding:") {
      override fun getPreferredSize() =
        SwingUtils
          .descendants(bottomPanel)
          .filterIsInstance<JLabel>()
          .firstOrNull()
          ?.preferredSize
          ?: super.getPreferredSize()
    }
    label.setDisplayedMnemonic('E')
    label.labelFor = combo

    val panel = JPanel()
    panel.layout = BoxLayout(panel, BoxLayout.LINE_AXIS)
    panel.add(label)
    panel.add(combo)

    // 0: fileNamePanel
    // 1: RigidArea
    // 2: filesOfTypePanel
    bottomPanel.add(Box.createRigidArea(Dimension(1, 5)), 3)
    bottomPanel.add(panel, 4)
    SwingUtils
      .descendants(bottomPanel)
      .filterIsInstance<JLabel>()
      .forEach {
        it.horizontalAlignment = SwingConstants.RIGHT
        it.border = BorderFactory.createEmptyBorder(0, 0, 0, 5)
      }
  }
}

object SwingUtils {
  fun descendants(parent: Container): List<Component> =
    parent.components
      .filterIsInstance<Container>()
      .flatMap { listOf(it) + descendants(it) }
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
