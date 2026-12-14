package example

import java.awt.*
import java.text.NumberFormat
import java.text.ParseException
import javax.swing.*
import javax.swing.text.AbstractDocument
import javax.swing.text.AttributeSet
import javax.swing.text.BadLocationException
import javax.swing.text.DefaultFormatterFactory
import javax.swing.text.DocumentFilter
import javax.swing.text.JTextComponent
import javax.swing.text.NumberFormatter
import javax.swing.text.PlainDocument

fun createUI(): Component {
  val textField1 = JTextField("1000")
  textField1.horizontalAlignment = SwingConstants.RIGHT
  textField1.inputVerifier = IntegerInputVerifier()

  val textField2 = JTextField()
  textField2.document = IntegerDocument()
  textField2.text = "2000"

  val textField3 = JTextField()
  val doc3 = textField3.document
  (doc3 as? AbstractDocument)?.documentFilter = IntegerDocumentFilter()
  textField3.text = "3000"

  val textField4 = JFormattedTextField()
  // A formatter must not be shared between multiple JFormattedTextFields
  textField4.formatterFactory = DefaultFormatterFactory(makeIntegerFormatter())
  textField4.horizontalAlignment = SwingConstants.RIGHT
  textField4.value = 4000

  // Use Long so that an input larger than Int.MAX_VALUE is rejected instead of overflowing
  val model = SpinnerNumberModel(5000L, 0L, Int.MAX_VALUE.toLong(), 1L)
  val spinner = JSpinner(model)
  (spinner.editor as? JSpinner.NumberEditor)?.format?.isGroupingUsed = false

  val box = Box.createVerticalBox()
  box.border = BorderFactory.createTitledBorder("TextField")
  box.add(JLabel("InputVerifier"))
  box.add(textField1)
  box.add(Box.createVerticalStrut(10))
  box.add(JLabel("Custom Document"))
  box.add(textField2)
  box.add(Box.createVerticalStrut(10))
  box.add(JLabel("DocumentFilter"))
  box.add(textField3)
  box.add(Box.createVerticalStrut(10))
  box.add(JLabel("FormatterFactory"))
  box.add(textField4)
  box.add(Box.createVerticalStrut(10))

  val p = JPanel(BorderLayout(5, 5))
  p.border = BorderFactory.createTitledBorder("Spinner")
  p.add(JLabel("SpinnerNumberModel"), BorderLayout.NORTH)
  p.add(spinner)

  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.NORTH)
    it.add(Box.createRigidArea(Dimension(320, 16)))
    it.add(p, BorderLayout.SOUTH)
  }
}

private class IntegerInputVerifier : InputVerifier() {
  override fun verify(c: JComponent) = runCatching {
    (c as? JTextComponent)?.text?.toInt() ?: false
  }.isSuccess
}

private class IntegerDocument : PlainDocument() {
  @Throws(BadLocationException::class)
  override fun insertString(
    offset: Int,
    str: String?,
    attr: AttributeSet?,
  ) {
    replace(offset, 0, str, attr)
  }

  @Throws(BadLocationException::class)
  override fun remove(
    offset: Int,
    length: Int,
  ) {
    replace(offset, length, "", null)
  }

  // AbstractDocument#replace(...) calls remove(...) and then insertString(...), so validating them
  // separately would delete the selected text even if the replacement text is rejected
  @Throws(BadLocationException::class)
  override fun replace(
    offset: Int,
    length: Int,
    text: String?,
    attrs: AttributeSet?,
  ) {
    val end = offset + length
    val before = getText(0, offset)
    val after = getText(end, getLength() - end)
    checkInput(before + (text ?: "") + after, offset)
    super.remove(offset, length)
    super.insertString(offset, text, attrs)
  }
}

private class IntegerDocumentFilter : DocumentFilter() {
  @Throws(BadLocationException::class)
  override fun insertString(
    fb: FilterBypass,
    offset: Int,
    text: String?,
    attr: AttributeSet?,
  ) {
    if (text != null) {
      replace(fb, offset, 0, text, attr)
    }
  }

  @Throws(BadLocationException::class)
  override fun remove(
    fb: FilterBypass,
    offset: Int,
    length: Int,
  ) {
    replace(fb, offset, length, "", null)
  }

  @Throws(BadLocationException::class)
  override fun replace(
    fb: FilterBypass,
    offset: Int,
    length: Int,
    text: String?,
    attrs: AttributeSet?,
  ) {
    val doc = fb.document
    val end = offset + length
    val before = doc.getText(0, offset)
    val after = doc.getText(end, doc.length - end)
    checkInput(before + (text ?: "") + after, offset)
    fb.replace(offset, length, text, attrs)
  }
}

@Throws(BadLocationException::class)
private fun checkInput(
  value: String,
  offset: Int,
) {
  if (value.isNotEmpty() && value.toIntOrNull() == null) {
    throw BadLocationException(value, offset)
  }
}

private fun makeIntegerFormatter(): NumberFormatter {
  val format = NumberFormat.getIntegerInstance()
  format.isGroupingUsed = false
  val formatter = ClampedIntegerFormatter(format)
  formatter.valueClass = java.lang.Long::class.java
  return formatter
}

private class ClampedIntegerFormatter(
  format: NumberFormat,
) : NumberFormatter(format) {
  // If the value class is Integer, NumberFormatter converts the parsed number with
  // Number#intValue(), which overflows, so parse it as Long and clamp it to the int range
  @Throws(ParseException::class)
  override fun stringToValue(text: String?): Any {
    val value = (super.stringToValue(text) as Number).toLong()
    return value.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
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
