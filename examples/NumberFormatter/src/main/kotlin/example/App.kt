package example

import java.awt.*
import java.text.DecimalFormat
import java.text.ParseException
import javax.swing.*
import javax.swing.JSpinner.DefaultEditor
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.text.DefaultFormatter
import javax.swing.text.DefaultFormatterFactory
import javax.swing.text.NumberFormatter

fun createUI(): Component {
  val spinner1 = JSpinner(createLongModel())
  (spinner1.editor as? DefaultEditor)?.also {
    val formatter = it.textField.formatter
    if (formatter is DefaultFormatter) {
      formatter.allowsInvalid = false
    }
  }
  val spinner2 = createWarningSpinner(createLongModel())
  return JPanel(GridLayout(3, 1)).also {
    it.add(createTitledPanel("Default", JSpinner(createLongModel())))
    it.add(createTitledPanel("NumberFormatter#setAllowsInvalid(false)", spinner1))
    it.add(createTitledPanel("BackgroundColor", spinner2))
    it.border = BorderFactory.createEmptyBorder(10, 5, 10, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createLongModel() =
  SpinnerNumberModel(10.toLong(), 0.toLong(), 99_999.toLong(), 1.toLong())

private fun createTitledPanel(
  title: String,
  cmp: Component,
): Component {
  val p = JPanel(GridBagLayout())
  p.border = BorderFactory.createTitledBorder(title)
  val c = GridBagConstraints()
  c.weightx = 1.0
  c.fill = GridBagConstraints.HORIZONTAL
  c.insets = Insets(5, 5, 5, 5)
  p.add(cmp, c)
  return p
}

private fun createWarningSpinner(model: SpinnerNumberModel): JSpinner {
  val spinner = JSpinner(model)
  (spinner.editor as? DefaultEditor)?.also {
    val ftf = it.textField
    ftf.formatterFactory = createFormatterFactory(model)
    val dl = object : DocumentListener {
      private val errorBackground = Color(0xFF_C8_C8)
      private val defaultBackground = ftf.background

      override fun changedUpdate(e: DocumentEvent) {
        updateEditValid()
      }

      override fun insertUpdate(e: DocumentEvent) {
        updateEditValid()
      }

      override fun removeUpdate(e: DocumentEvent) {
        updateEditValid()
      }

      private fun updateEditValid() {
        // The editValid property is updated after the document change is notified.
        EventQueue.invokeLater {
          ftf.background = if (ftf.isEditValid) defaultBackground else errorBackground
        }
      }
    }
    ftf.document.addDocumentListener(dl)
  }
  return spinner
}

private fun createFormatterFactory(m: SpinnerNumberModel): DefaultFormatterFactory {
  val format = DecimalFormat("##################0")
  val editFormatter = object : NumberFormatter(format) {
    @Throws(ParseException::class)
    override fun stringToValue(text: String): Any {
      // DecimalFormat ignores trailing characters, e.g. "12abc" is parsed as 12,
      // so reject any text that is not entirely an integer first.
      if (text.toLongOrNull() == null) {
        throw ParseException("not Long: $text", 0)
      }
      return super.stringToValue(text)
    }
  }
  editFormatter.valueClass = Long::class.java
  editFormatter.minimum = m.minimum
  editFormatter.maximum = m.maximum
  val displayFormatter = NumberFormatter(format)
  return DefaultFormatterFactory(displayFormatter, displayFormatter, editFormatter)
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
