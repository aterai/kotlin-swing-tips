package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.math.BigInteger
import javax.swing.*
import javax.swing.Timer
import javax.swing.text.JTextComponent

fun createUI(): Component {
  val field = object : JTextField("0") {
    override fun getMaximumSize() = preferredSize

    override fun getPreferredSize() = Dimension(100, 50)
  }
  field.horizontalAlignment = SwingConstants.CENTER
  field.font = field.font.deriveFont(30f)
  field.isEditable = false

  val box = Box.createHorizontalBox()
  box.add(Box.createHorizontalGlue())
  box.add(createButton(-5, field))
  box.add(createButton(-1, field))
  box.add(field)
  box.add(createButton(+1, field))
  box.add(createButton(+5, field))
  box.add(Box.createHorizontalGlue())

  return JPanel(GridBagLayout()).also {
    it.add(box)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createButton(
  step: Int,
  view: JTextField,
): JButton {
  val title = "%+d".format(step)
  val button = object : JButton(title) {
    override fun getMaximumSize() = Dimension(50, 50)
  }
  val handler = AutoRepeatHandler(step, view)
  button.addActionListener(handler)
  button.addMouseListener(handler)
  return button
}

private class AutoRepeatHandler(
  step: Int,
  private val view: JTextComponent,
) : MouseAdapter(),
  ActionListener {
  private val autoRepeatTimer = Timer(60, this)
  private val step = BigInteger.valueOf(step.toLong())
  private var pressedButton: AbstractButton? = null

  init {
    autoRepeatTimer.initialDelay = 300
  }

  override fun actionPerformed(e: ActionEvent) {
    if (e.source is Timer && isReleased()) {
      // The button has already been released: stop repeating without updating the value
      autoRepeatTimer.stop()
      return
    }
    val i = BigInteger(view.text)
    view.text = i.add(step).toString()
  }

  private fun isReleased() = pressedButton?.model?.isPressed != true

  override fun mousePressed(e: MouseEvent) {
    val c = e.component
    val pressed = SwingUtilities.isLeftMouseButton(e) && c.isEnabled
    if (pressed && c is AbstractButton) {
      pressedButton = c
      autoRepeatTimer.start()
    }
  }

  override fun mouseReleased(e: MouseEvent) {
    autoRepeatTimer.stop()
  }

  override fun mouseExited(e: MouseEvent) {
    autoRepeatTimer.stop()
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
