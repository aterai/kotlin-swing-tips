package example

import java.awt.*
import java.awt.font.TextAttribute
import javax.swing.*

fun createUI(): Component {
  val l0 = AlignedLabel("Default:")
  val l1 = AlignedLabel("MONOSPACED:")
  val l2 = AlignedLabel("TRACKING-.011f:")
  val l3 = AlignedLabel("PreferredSize+2:")
  val l4 = AlignedLabel("Columns+1:")
  AlignedLabel.groupLabels(l0, l1, l2, l3, l4)

  val box = Box.createVerticalBox()
  val code = "BC89FE5A"
  val field0 = createTextField(code, 8)
  box.add(createTitledPanel(l0, field0))

  val field1 = createTextField(code, 8)
  val mono = Font(Font.MONOSPACED, Font.PLAIN, field1.font.size)
  field1.setFont(mono)
  box.add(createTitledPanel(l1, field1))

  val field2 = createTextField(code, 8)
  field2.setFont(mono.deriveFont(mapOf(TextAttribute.TRACKING to -.011f)))
  box.add(createTitledPanel(l2, field2))

  val field3 = createWideTextField(code, 8)
  field3.setFont(mono)
  box.add(createTitledPanel(l3, field3))

  val field4 = createTextField(code, 8 + 1)
  field4.setFont(mono)
  box.add(createTitledPanel(l4, field4))

  val p = JPanel(BorderLayout())
  p.add(box, BorderLayout.WEST)
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(createInfoTextArea(code, field0, field1, field2)))
    it.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTextField(
  code: String,
  columns: Int,
): JTextField {
  val field = JFormattedTextField(code)
  field.setHorizontalAlignment(SwingConstants.RIGHT)
  field.setColumns(columns)
  return field
}

private fun createWideTextField(
  code: String,
  columns: Int,
): JTextField {
  val field = object : JFormattedTextField(code) {
    override fun getPreferredSize(): Dimension {
      val d = super.getPreferredSize()
      // Adding only the caret width (1px) still scrolls the text by 1px
      d.width += 2
      return d
    }
  }
  field.setHorizontalAlignment(SwingConstants.RIGHT)
  field.setColumns(columns)
  return field
}

private fun createInfoTextArea(
  code: String,
  vararg fields: JTextField,
): JTextArea {
  val log = JTextArea()
  EventQueue.invokeLater {
    fields.forEach { append(log, it, code) }
  }
  return log
}

private fun createTitledPanel(
  title: Component,
  c: Component,
): Container {
  val box = JPanel()
  box.add(title)
  box.add(c)
  return box
}

private fun append(
  log: JTextArea,
  c: JComponent,
  str: String,
) {
  val font = c.font
  val frc = c.getFontMetrics(font).fontRenderContext
  val r2 = font.getStringBounds(str, frc)
  val r = SwingUtilities.calculateInnerArea(c, null)
  log.append("%s%n  %s%n  %s%n".format(font, r, r2))
}

private class AlignedLabel(
  text: String,
) : JLabel(text) {
  // An ungrouped label is aligned only with itself.
  private var group = listOf(this)

  init {
    horizontalAlignment = RIGHT
  }

  override fun getPreferredSize() = super.getPreferredSize()?.also {
    it.width = getMaxWidth() + INDENT
  }

  private fun getSuperPreferredWidth() = super.getPreferredSize().width

  // The width is not cached so that changes of the text or font are reflected.
  private fun getMaxWidth() = group.maxOf { it.getSuperPreferredWidth() }

  companion object {
    private const val INDENT = 10

    fun groupLabels(vararg labels: AlignedLabel) {
      val group = labels.toList()
      group.forEach { it.group = group }
    }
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
