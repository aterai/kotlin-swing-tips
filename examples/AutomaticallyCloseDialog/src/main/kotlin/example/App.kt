package example

import java.awt.*
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import javax.swing.*
import javax.swing.Timer

fun createUI(): Component {
  val textArea = JTextArea()
  // Set the initial text so that the dialog is packed with the label's full size
  val seconds = AutomaticallyCloseListener.SECONDS
  val label = JLabel(AutomaticallyCloseListener.createMessage(seconds))
  label.addHierarchyListener(AutomaticallyCloseListener())
  val button = JButton("show")
  button.addActionListener {
    val ret = JOptionPane.showConfirmDialog(
      button.rootPane,
      label,
      "Automatically close dialog",
      JOptionPane.OK_CANCEL_OPTION,
      JOptionPane.INFORMATION_MESSAGE,
    )
    val msg = when (ret) {
      JOptionPane.OK_OPTION -> "OK"
      JOptionPane.CANCEL_OPTION -> "Cancel"
      JOptionPane.CLOSED_OPTION -> "Closed(automatically)"
      else -> "----"
    }
    textArea.append(msg + "\n\n")
  }
  val p = JPanel(BorderLayout())
  p.border = BorderFactory.createTitledBorder("HierarchyListener")
  p.add(button)
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(textArea))
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private class AutomaticallyCloseListener : HierarchyListener {
  private val timer = Timer(1000) { countDown() }

  // javax.swing.Timer fires on the EDT, so a plain Int is enough (no AtomicInteger needed)
  private var remaining = 0
  private var label: JLabel? = null

  override fun hierarchyChanged(e: HierarchyEvent) {
    val showingChanged = e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L
    val c = e.component
    if (showingChanged && c is JLabel) {
      if (c.isShowing) {
        label = c
        remaining = SECONDS
        c.text = createMessage(remaining)
        timer.restart()
      } else {
        // The dialog was closed (by the user or by dispose()) before the countdown ended
        timer.stop()
      }
    }
  }

  private fun countDown() {
    val l = label ?: return
    remaining--
    l.text = createMessage(remaining)
    if (remaining <= 0) {
      timer.stop()
      // Window#dispose() makes JOptionPane.showConfirmDialog(...) return CLOSED_OPTION
      SwingUtilities.getWindowAncestor(l)?.dispose()
    }
  }

  companion object {
    const val SECONDS = 5

    fun createMessage(seconds: Int) = "Closing in $seconds seconds"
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
