package example

import java.awt.*
import java.awt.geom.Point2D
import javax.swing.*
import javax.swing.plaf.ColorUIResource
import javax.swing.plaf.basic.BasicSeparatorUI
import kotlin.math.max

fun createUI(): Component {
  val mb = JMenuBar()
  mb.add(LookAndFeelUtils.createLookAndFeelMenu())
  return JPanel(BorderLayout()).also {
    EventQueue.invokeLater { it.rootPane.setJMenuBar(mb) }
    it.add(createVerticalBox(), BorderLayout.NORTH)
    it.add(createHorizontalBox(), BorderLayout.EAST)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createVerticalBox(): Box {
  val box = Box.createVerticalBox()
  box.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10))
  box.add(Box.createVerticalStrut(10))
  box.add(JSeparator(SwingConstants.HORIZONTAL))
  box.add(Box.createVerticalStrut(10))
  box.add(JLabel("↑ Default JSeparator"))
  box.add(Box.createVerticalStrut(20))
  box.add(GradientFadeOutSeparator(SwingConstants.HORIZONTAL))
  box.add(Box.createVerticalStrut(10))
  box.add(JLabel("↑ GradientFadeOutSeparator"))
  box.add(Box.createVerticalStrut(10))
  return box
}

private fun createHorizontalBox(): Box {
  val box = Box.createHorizontalBox()
  box.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10))
  box.add(Box.createHorizontalStrut(10))
  box.add(JSeparator(SwingConstants.VERTICAL))
  box.add(Box.createHorizontalStrut(10))
  box.add(GradientFadeOutSeparator(SwingConstants.VERTICAL))
  box.add(Box.createHorizontalStrut(10))
  return box
}

private class GradientFadeOutSeparator(
  orientation: Int,
) : JSeparator(orientation) {
  override fun updateUI() {
    super.updateUI()
    setUI(GradientSeparatorUI())
  }
}

private class GradientSeparatorUI : BasicSeparatorUI() {
  private var background: Color? = null
  private var shadow: Color? = null
  private var highlight: Color? = null

  private fun updateColors(c: Component) {
    val bgc = c.getBackground()
    val panelBg = UIManager.getColor("Panel.background")
    background = panelBg as? ColorUIResource ?: bgc
    val shadowColor = UIManager.getColor("Separator.shadow")
    shadow = shadowColor as? ColorUIResource ?: bgc.darker()
    val highlightColor = UIManager.getColor("Separator.highlight")
    highlight = highlightColor as? ColorUIResource ?: bgc.brighter()
  }

  override fun installUI(c: JComponent) {
    super.installUI(c)
    updateColors(c)
  }

  override fun paint(g: Graphics, c: JComponent?) {
    // Paint inside the border insets
    val r = SwingUtilities.calculateInnerArea(c, null)
    // RadialGradientPaint throws an IllegalArgumentException if the radius is not positive
    if (c is JSeparator && r != null && !r.isEmpty) {
      val g2 = g.create() as? Graphics2D ?: return
      val shadowPaint = createFadeOutPaint(r, shadow)
      val highlightPaint = createFadeOutPaint(r, highlight)
      if (c.orientation == SwingConstants.HORIZONTAL) {
        g2.paint = shadowPaint
        g2.fillRect(r.x, r.y, r.width, 1)
        g2.paint = highlightPaint
        g2.fillRect(r.x, r.y + 1, r.width, 1)
      } else {
        g2.paint = shadowPaint
        g2.fillRect(r.x, r.y, 1, r.height)
        g2.paint = highlightPaint
        g2.fillRect(r.x + 1, r.y, 1, r.height)
      }
      g2.dispose()
    }
  }

  private fun createFadeOutPaint(r: Rectangle, color: Color?): Paint {
    val center = Point2D.Double(r.centerX, r.centerY)
    // The radius is the full length of the line, so both ends are at the fraction 0.5
    val radius = max(r.width, r.height).toFloat()
    // Same as {0f, .1f, .6f, 1f} with {color, color, background, background}
    val fractions = floatArrayOf(.1f, .6f)
    val colors = arrayOf(color, background)
    return RadialGradientPaint(center, radius, fractions, colors)
  }

  override fun getPreferredSize(c: JComponent): Dimension {
    // BasicSeparatorUI ignores the border insets, so the line would be hidden by a Border
    val d = super.getPreferredSize(c)
    val i = c.insets
    d.width += i.left + i.right
    d.height += i.top + i.bottom
    return d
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
