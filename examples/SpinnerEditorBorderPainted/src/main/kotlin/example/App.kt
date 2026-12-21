package example

import java.awt.*
import javax.swing.*

private val info = JTextArea()
private val spinner = JSpinner()

fun createUI(): Component {
  val box = Box.createVerticalBox()
  box.setBorder(BorderFactory.createEmptyBorder(16, 8, 16, 8))
  box.add(spinner)
  val menuBar = JMenuBar()
  menuBar.add(LookAndFeelUtils.createLookAndFeelMenu())
  menuBar.add(createCheckBox())
  return JPanel(BorderLayout(5, 5)).also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = menuBar }
    it.add(box, BorderLayout.NORTH)
    it.add(JScrollPane(info))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createCheckBox(): JCheckBox {
  val key = "Spinner.editorBorderPainted"
  val check = object : JCheckBox(key) {
    override fun updateUI() {
      super.updateUI()
      // UIManager.put(...) is kept across LookAndFeel changes,
      // so reset the value to the default of the current LookAndFeel
      val value = UIManager.getLookAndFeelDefaults()[key]
      val painted = value == true
      val name = UIManager.getLookAndFeel().javaClass.simpleName
      info.append("%s: %s=%s%n".format(name, key, value))
      setSelected(painted)
      UIManager.put(key, painted)
      SwingUtilities.updateComponentTreeUI(spinner)
    }
  }
  check.addActionListener {
    UIManager.put(key, check.isSelected)
    SwingUtilities.updateComponentTreeUI(spinner)
  }
  check.setOpaque(false)
  return check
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
