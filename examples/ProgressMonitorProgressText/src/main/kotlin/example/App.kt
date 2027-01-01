package example

import java.awt.*
import java.beans.PropertyChangeEvent
import java.beans.PropertyChangeListener
import javax.swing.*

private const val TITLE_KEY = "ProgressMonitor.progressText"

fun createUI(): Component {
  val area = JTextArea()
  area.isEditable = false
  area.append("%s: %s%n".format(TITLE_KEY, UIManager.getString(TITLE_KEY)))

  val textField = JTextField("Title Progress...")
  val check = JCheckBox("Default")
  check.addActionListener { textField.setEnabled(!check.isSelected) }

  val runButton = JButton("run")
  runButton.addActionListener {
    runButton.isEnabled = false
    // Putting null removes the key, so the localized default title is used
    UIManager.put(TITLE_KEY, if (check.isSelected) null else textField.getText())
    createWorker(runButton, area).execute()
  }

  val box = Box.createHorizontalBox().also {
    it.add(Box.createHorizontalGlue())
    it.add(check)
    it.add(Box.createHorizontalStrut(2))
    it.add(textField)
    it.add(Box.createHorizontalStrut(2))
    it.add(runButton)
  }

  return JPanel(BorderLayout(5, 5)).also {
    it.add(JScrollPane(area))
    it.add(box, BorderLayout.NORTH)
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createWorker(
  runButton: JButton,
  area: JTextArea,
): SwingWorker<String, String> {
  val monitor = ProgressMonitor(runButton.rootPane, "message", "note", 0, 100)
  val worker = object : BackgroundTask() {
    override fun process(chunks: List<String>) {
      chunks.forEach(monitor::setNote)
    }

    override fun done() {
      runButton.isEnabled = true
      monitor.close()
      runCatching {
        val msg = if (isCancelled) "Cancelled" else get()
        area.append("$msg\n")
      }.onFailure {
        if (it is InterruptedException) {
          Thread.currentThread().interrupt()
        }
        area.append("Error: ${it.message}\n")
      }
      area.caretPosition = area.document.length
    }
  }
  worker.addPropertyChangeListener(ProgressListener(monitor))
  return worker
}

private open class BackgroundTask : SwingWorker<String, String>() {
  @Throws(InterruptedException::class)
  override fun doInBackground(): String {
    var current = 0
    val lengthOfTask = 120
    while (current < lengthOfTask && !isCancelled) {
      doSomething()
      current++
      progress = 100 * current / lengthOfTask
      publish("$current/$lengthOfTask")
    }
    return "Done"
  }

  @Throws(InterruptedException::class)
  protected fun doSomething() {
    Thread.sleep(50)
  }
}

private class ProgressListener(
  private val monitor: ProgressMonitor,
) : PropertyChangeListener {
  init {
    monitor.setProgress(0)
  }

  override fun propertyChange(e: PropertyChangeEvent) {
    val o = e.source
    if ("progress" == e.propertyName && o is SwingWorker<*, *>) {
      updateProgress(o, e.newValue as? Int ?: 0)
    }
  }

  private fun updateProgress(
    task: SwingWorker<*, *>,
    progress: Int,
  ) {
    if (monitor.isCanceled) {
      task.cancel(true)
    } else if (!task.isDone) {
      // An event delivered after the task is done would reopen the closed dialog
      monitor.setProgress(progress)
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
