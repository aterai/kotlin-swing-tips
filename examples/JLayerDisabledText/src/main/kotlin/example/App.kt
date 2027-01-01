package example

import java.awt.*
import java.awt.event.InputEvent
import java.awt.event.KeyAdapter
import java.awt.event.MouseAdapter
import java.beans.PropertyChangeEvent
import javax.swing.*
import javax.swing.plaf.LayerUI
import javax.swing.plaf.basic.BasicHTML

fun createUI(): Component {
  UIManager.put("Button.disabledText", Color.RED)
  val button1 = makeButton("Default")
  val button2 = makeButton("setForeground")
  val layer3 = DisableInputLayerUI<AbstractButton>()
  val button4 = makeButton("<html>html <font color='red'>tag")
  val layer5 = DisableInputLayerUI<AbstractButton>()

  val check = JCheckBox("setEnabled", true)
  check.addActionListener {
    val enabled = check.isSelected
    button1.isEnabled = enabled
    button2.isEnabled = enabled
    button2.foreground =
      if (enabled) UIManager.getColor("Button.foreground") else Color.RED
    layer3.setLocked(!enabled)
    button4.isEnabled = enabled
    layer5.setLocked(!enabled)
  }

  val p1 = JPanel()
  p1.border = BorderFactory.createTitledBorder("setEnabled")
  p1.add(button1)
  p1.add(button2)
  p1.add(JLayer(makeButton("JLayer"), layer3))

  val p2 = JPanel()
  p2.border = BorderFactory.createTitledBorder("html")
  p2.add(button4)
  p2.add(JLayer(makeButton("<html>JLayer <font color='#0000ff'>html"), layer5))

  val panel = JPanel(GridLayout(2, 1))
  panel.add(p1)
  panel.add(p2)

  val box = Box.createHorizontalBox()
  box.add(Box.createHorizontalGlue())
  box.add(check)

  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())

  return JPanel(BorderLayout()).also {
    it.add(panel, BorderLayout.NORTH)
    it.add(box, BorderLayout.SOUTH)
    EventQueue.invokeLater { it.rootPane.jMenuBar = mb }
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeButton(title: String): JButton {
  val pop = JPopupMenu()
  pop.add(title)
  val button = JButton(title)
  if (title.isNotEmpty() && !BasicHTML.isHTMLString(title)) {
    // The virtual key code of a letter key is its uppercase letter: 's' (115) is VK_F4
    button.mnemonic = Character.toUpperCase(title.codePointAt(0))
  }
  button.toolTipText = title
  button.componentPopupMenu = pop
  return button
}

private class DisableInputLayerUI<V : AbstractButton> : LayerUI<V>() {
  private val mouseBlocker = object : MouseAdapter() { /* do nothing */ }
  private val keyBlocker = object : KeyAdapter() { /* do nothing */ }
  private var isBlocking = false
  private var mnemonic = 0

  override fun installUI(c: JComponent) {
    super.installUI(c)
    if (c is JLayer<*>) {
      if (DEBUG_POPUP_BLOCK) {
        c.glassPane.addMouseListener(mouseBlocker)
        c.glassPane.addKeyListener(keyBlocker)
      }
      c.layerEventMask =
        AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK or
        AWTEvent.MOUSE_WHEEL_EVENT_MASK or AWTEvent.KEY_EVENT_MASK or
        AWTEvent.FOCUS_EVENT_MASK or AWTEvent.COMPONENT_EVENT_MASK
    }
  }

  override fun uninstallUI(c: JComponent) {
    if (c is JLayer<*>) {
      c.layerEventMask = 0
      if (DEBUG_POPUP_BLOCK) {
        c.glassPane.removeMouseListener(mouseBlocker)
        c.glassPane.removeKeyListener(keyBlocker)
      }
    }
    super.uninstallUI(c)
  }

  override fun eventDispatched(
    e: AWTEvent,
    l: JLayer<out V>,
  ) {
    if (isBlocking && e is InputEvent) {
      e.consume()
    }
  }

  fun setLocked(flag: Boolean) {
    val old = isBlocking
    isBlocking = flag
    firePropertyChange(CMD_BLOCKING, old, isBlocking)
  }

  override fun applyPropertyChange(
    e: PropertyChangeEvent,
    l: JLayer<out V>,
  ) {
    if (CMD_BLOCKING == e.propertyName) {
      val b = l.view
      b.isFocusable = !isBlocking
      if (isBlocking) {
        mnemonic = b.mnemonic
        b.mnemonic = 0
        b.foreground = Color.RED
      } else {
        b.mnemonic = mnemonic
        b.foreground = UIManager.getColor("Button.foreground")
      }
      l.glassPane.isVisible = isBlocking
    }
  }

  override fun paint(
    g: Graphics,
    c: JComponent,
  ) {
    if (c is JLayer<*>) {
      val view = c.view
      if (isBlocking) {
        // Paint directly: reusing an image without clearing it
        // makes the button gradually opaque
        val g2 = g.create() as? Graphics2D ?: return
        g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .25f)
        view.paint(g2)
        g2.dispose()
      } else {
        view.paint(g)
      }
    }
  }

  companion object {
    private const val CMD_BLOCKING = "lock"
    private const val DEBUG_POPUP_BLOCK = false
  }
}

private object LookAndFeelUtils {
  private var lookAndFeel = UIManager.getLookAndFeel().javaClass.name

  fun createLookAndFeelMenu(): JMenu {
    val menu = JMenu("LookAndFeel")
    val buttonGroup = ButtonGroup()
    for (info in UIManager.getInstalledLookAndFeels()) {
      val b = JRadioButtonMenuItem(info.name, info.className == lookAndFeel)
      initLookAndFeelAction(info, b)
      menu.add(b)
      buttonGroup.add(b)
    }
    return menu
  }

  fun initLookAndFeelAction(
    info: UIManager.LookAndFeelInfo,
    b: AbstractButton,
  ) {
    val cmd = info.className
    b.text = info.name
    b.actionCommand = cmd
    b.hideActionText = true
    b.addActionListener { setLookAndFeel(cmd) }
  }

  @Throws(
    ClassNotFoundException::class,
    InstantiationException::class,
    IllegalAccessException::class,
    UnsupportedLookAndFeelException::class,
  )
  private fun setLookAndFeel(newLookAndFeel: String) {
    val oldLookAndFeel = lookAndFeel
    if (oldLookAndFeel != newLookAndFeel) {
      UIManager.setLookAndFeel(newLookAndFeel)
      lookAndFeel = newLookAndFeel
      updateLookAndFeel()
    }
  }

  private fun updateLookAndFeel() {
    for (window in Window.getWindows()) {
      SwingUtilities.updateComponentTreeUI(window)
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
