package example

import java.awt.*
import javax.swing.*
import javax.swing.text.JTextComponent
import javax.swing.text.StyleConstants
import javax.swing.text.StyleContext

private const val TEXT = "Quartz glyph job vex'd cwm finks."

fun createUI(): Component {
  val icon = createIcon("example/wi0124-32.png")

  val textPane = JTextPane()
  // Every paragraph inherits from the default style, so changing it is enough
  // to reduce the line spacing of the whole document
  val style = textPane.getStyle(StyleContext.DEFAULT_STYLE)
  StyleConstants.setLineSpacing(style, -.2f)
  textPane.text = "JTextPane\n$TEXT"

  val textArea = JTextArea("JTextArea\n$TEXT")

  val label = JLabel("<html>JLabel+html<br>$TEXT")
  label.icon = icon

  return JPanel(GridLayout(3, 1)).also {
    it.add(createIconTextBox(icon, textPane))
    it.add(createIconTextBox(icon, textArea))
    it.add(label)
    it.border = BorderFactory.createEmptyBorder(8, 8, 8, 8)
    it.preferredSize = Dimension(320, 240)
  }
}

// [XP Style Icons - Download](https://xp-style-icons.en.softonic.com/)
private fun createIcon(path: String): Icon {
  val cl = Thread.currentThread().contextClassLoader
  return cl.getResource(path)?.let { ImageIcon(it) }
    ?: UIManager.getIcon("OptionPane.errorIcon")
}

private fun createIconTextBox(
  icon: Icon,
  text: JTextComponent,
): Box {
  text.foreground = UIManager.getColor("Label.foreground")
  text.isOpaque = false
  text.isEditable = false
  text.isFocusable = false
  // Fix the size so that BoxLayout centers the text vertically beside the icon
  val size = text.preferredSize
  text.maximumSize = size
  text.minimumSize = size

  val box = Box.createHorizontalBox()
  box.add(JLabel(icon))
  box.add(Box.createHorizontalStrut(2))
  box.add(text)
  box.add(Box.createHorizontalGlue())
  return box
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
