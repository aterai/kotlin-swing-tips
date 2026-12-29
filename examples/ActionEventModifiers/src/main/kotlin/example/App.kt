package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.lang.invoke.MethodHandles
import java.nio.charset.StandardCharsets
import java.util.logging.LogRecord
import java.util.logging.Logger
import java.util.logging.SimpleFormatter
import java.util.logging.StreamHandler
import javax.swing.*

private val logger = Logger.getLogger(MethodHandles.lookup().lookupClass().name)

fun createUI(): Component {
  val textArea = JTextArea()
  logger.useParentHandlers = false
  logger.addHandler(TextAreaHandler(TextAreaOutputStream(textArea)))

  val field = JTextField(20)
  val a1 = object : AbstractAction() {
    override fun actionPerformed(e: ActionEvent) {
      Toolkit.getDefaultToolkit().beep()
    }
  }
  field.actionMap.put("beep", a1)
  field.inputMap.put(KeyStroke.getKeyStroke("shift B"), "beep")
  val listener = object : KeyAdapter() {
    override fun keyPressed(e: KeyEvent) {
      val shiftActive = e.modifiersEx and InputEvent.SHIFT_DOWN_MASK != 0
      if (e.keyCode == KeyEvent.VK_N && shiftActive) {
        Toolkit.getDefaultToolkit().beep()
      }
    }
  }
  field.addKeyListener(listener)

  val button = JButton("TEST: ActionEvent#getModifiers()")
  button.addActionListener { info(it) }

  val p = JPanel(GridLayout(2, 1, 5, 5))
  p.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
  p.add(field)
  p.add(button)

  return JPanel(BorderLayout()).also {
    EventQueue.invokeLater {
      val root = it.rootPane
      root.jMenuBar = createMenuBar()
      root.defaultButton = button
    }
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(textArea))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun info(e: ActionEvent) {
  val name = e.source.javaClass.simpleName
  // BAD EXAMPLE: val isShiftDown = (e.getModifiers() & InputEvent.SHIFT_MASK) != 0
  // Always use ActionEvent.*_MASK instead of InputEvent.*_MASK in ActionListener
  val isShiftDown = e.modifiers and ActionEvent.SHIFT_MASK != 0
  val state = if (isShiftDown) "Down" else "Up"
  logger.info { "$name: Shift is $state" }
  // AWTEvent.MOUSE_EVENT_MASK has the same value(16) as InputEvent.BUTTON1_MASK,
  // so this bit is set when the action is triggered by the left mouse button
  if (e.modifiers and AWTEvent.MOUSE_EVENT_MASK.toInt() != 0) {
    logger.info { "$name: Mouse event mask" }
  }
}

private fun createMenuBar(): JMenuBar {
  val menuBar = JMenuBar()
  val menu = menuBar.add(JMenu("Test"))
  menu.mnemonic = KeyEvent.VK_T

  val a2 = object : AbstractAction("beep") {
    override fun actionPerformed(e: ActionEvent) {
      Toolkit.getDefaultToolkit().beep()
    }
  }
  val item = JMenuItem(a2)
  item.addActionListener { info(it) }
  item.accelerator = KeyStroke.getKeyStroke("shift 1")
  item.mnemonic = KeyEvent.VK_B
  menu.add(item)
  return menuBar
}

private class TextAreaOutputStream(
  private val textArea: JTextArea,
) : OutputStream() {
  private val buffer = ByteArrayOutputStream()

  @Throws(IOException::class)
  override fun flush() {
    textArea.append(buffer.toString("UTF-8"))
    buffer.reset()
  }

  override fun write(b: Int) {
    buffer.write(b)
  }
}

private class TextAreaHandler(
  os: OutputStream,
) : StreamHandler(os, SimpleFormatter()) {
  override fun getEncoding() = StandardCharsets.UTF_8.name()

  @Synchronized
  override fun publish(logRecord: LogRecord) {
    super.publish(logRecord)
    flush()
  }

  @Synchronized
  override fun close() {
    flush()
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
