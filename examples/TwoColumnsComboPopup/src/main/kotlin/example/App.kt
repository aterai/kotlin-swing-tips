package example

import java.awt.*
import javax.swing.*
import javax.swing.border.Border
import javax.swing.plaf.basic.ComboPopup
import kotlin.math.max

fun createUI(): Component {
  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())

  return JPanel().also {
    EventQueue.invokeLater { it.rootPane.jMenuBar = mb }
    it.add(JComboBox(createModel()))
    it.add(TwoColumnsComboBox(createModel()))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel() = DefaultComboBoxModel<String>().also {
  it.addElement("111")
  it.addElement("2222")
  it.addElement("3")
  it.addElement("44444")
  it.addElement("55555")
  it.addElement("66")
  it.addElement("777")
  it.addElement("8")
  it.addElement("9999")
}

private class TwoColumnsComboBox<E>(
  model: ComboBoxModel<E>,
) : JComboBox<E>(model) {
  override fun getPreferredSize(): Dimension {
    // The insets and the arrow button are already included in the super size
    val d = super.getPreferredSize()
    d.width = max(MIN_WIDTH, d.width)
    return d
  }

  override fun updateUI() {
    super.updateUI()
    // The LookAndFeel creates a new popup list each time
    val o = getAccessibleContext().getAccessibleChild(0)
    if (o is ComboPopup) {
      val list = o.list
      list.setLayoutOrientation(JList.VERTICAL_WRAP)
      list.setBorder(BorderFactory.createCompoundBorder(list.border, ColumnRulesBorder()))
      initCellWidth(list)
    }
  }

  // Fit the columns to the viewport, because its width depends on the LookAndFeel,
  // and a list wider than the viewport scrolls horizontally
  private fun initCellWidth(list: JList<*>) {
    val viewport = SwingUtilities.getAncestorOfClass(JViewport::class.java, list)
    if (viewport is JViewport) {
      viewport.addChangeListener {
        list.setFixedCellWidth(viewport.width / COLUMN_COUNT)
      }
    }
  }

  // Called just before the popup size is calculated
  override fun firePopupMenuWillBecomeVisible() {
    val rowCount = (itemCount + COLUMN_COUNT - 1) / COLUMN_COUNT
    setMaximumRowCount(rowCount)
    val o = getAccessibleContext().getAccessibleChild(0)
    if (o is ComboPopup) {
      o.list.setVisibleRowCount(rowCount)
    }
    super.firePopupMenuWillBecomeVisible()
  }

  companion object {
    private const val COLUMN_COUNT = 2
    private const val MIN_WIDTH = 120
  }
}

private class ColumnRulesBorder : Border {
  private val separator = JSeparator(SwingConstants.VERTICAL)
  private val renderer = JPanel()

  override fun paintBorder(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
  ) {
    val sw = separator.preferredSize.width
    val sx = x + (width - sw) / 2
    SwingUtilities.paintComponent(g, separator, renderer, sx, y, sw, height)
  }

  override fun getBorderInsets(c: Component?) = Insets(0, 0, 0, 0)

  override fun isBorderOpaque() = false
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
