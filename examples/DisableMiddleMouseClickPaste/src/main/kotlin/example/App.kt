package example

import java.awt.*
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.text.DefaultCaret

fun createUI(): Component {
  val line = "The quick brown fox jumps over the lazy dog."
  val text = List(3) { line }.joinToString("\n")
  val defaultArea = JTextArea("Default:\n$text")
  val disabledArea = object : JTextArea("Disable middle-click paste:\n$text") {
    override fun updateUI() {
      // Remove the custom caret so that the new LookAndFeel installs its default caret
      setCaret(null)
      super.updateUI()
      // Reuse the blink rate of the LookAndFeel default caret
      val blinkRate = caret.blinkRate
      val newCaret = DisableMiddleClickPasteCaret()
      newCaret.blinkRate = blinkRate
      setCaret(newCaret)
    }
  }
  return JPanel(GridLayout(2, 1)).also {
    it.add(JScrollPane(defaultArea))
    it.add(JScrollPane(disabledArea))
    it.preferredSize = Dimension(320, 240)
  }
}

private class DisableMiddleClickPasteCaret : DefaultCaret() {
  override fun mouseClicked(e: MouseEvent) {
    // DefaultCaret#mouseClicked(...) pastes the system selection on a middle button click,
    // so skip it for the middle button only (the event is not consumed for other listeners)
    if (!SwingUtilities.isMiddleMouseButton(e)) {
      super.mouseClicked(e)
    }
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel")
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
