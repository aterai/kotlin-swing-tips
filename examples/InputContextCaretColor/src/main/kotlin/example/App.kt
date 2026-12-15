package example

import java.awt.*
import java.awt.im.InputContext
import javax.swing.*
import javax.swing.text.DefaultCaret

fun createUI(): Component {
  val textArea = object : JTextArea() {
    override fun updateUI() {
      super.updateUI()
      val caret = InputContextCaret()
      caret.blinkRate = UIManager.getInt("TextArea.caretBlinkRate")
      setCaret(caret)
    }
  }
  textArea.text = "When IME is enabled, change the color of the caret.\n\n12345"
  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(textArea))
    it.preferredSize = Dimension(320, 240)
  }
}

private class InputContextCaret : DefaultCaret() {
  private val caretForeground = UIManager.getColor("TextArea.caretForeground")

  override fun paint(g: Graphics?) {
    if (isVisible) {
      val c = getComponent()
      val enabled = isCompositionEnabled(c.inputContext)
      c.setCaretColor(if (enabled) Color.RED else caretForeground)
    }
    super.paint(g)
  }

  private fun isCompositionEnabled(context: InputContext?) = try {
    // The context is null while the component is not in a window
    context?.isCompositionEnabled == true
  } catch (ex: UnsupportedOperationException) {
    // No input method is available, or it cannot report its composition state
    false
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
