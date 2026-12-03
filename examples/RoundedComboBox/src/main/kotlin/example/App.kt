package example

import com.sun.java.swing.plaf.windows.WindowsComboBoxUI
import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Area
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import javax.swing.*
import javax.swing.border.AbstractBorder
import javax.swing.plaf.basic.BasicComboBoxUI
import javax.swing.plaf.metal.MetalComboBoxUI
import kotlin.math.sqrt

private val BACKGROUND = Color.BLACK // RED
private val FOREGROUND = Color.WHITE // YELLOW
private val SELECTION_FOREGROUND = Color.CYAN
private const val ARC = 12.0

fun createUI(): Component {
  val combo0 = JComboBox(makeModel())
  val combo1 = JComboBox(makeModel())
  val combo2 = JComboBox(makeModel())
  val windowsBox = makeWindowsBox(combo0, combo1, combo2)

  // UIManager.put("TitledBorder.titleColor", FOREGROUND)
  // UIManager.put("TitledBorder.border", BorderFactory.createEmptyBorder())

  UIManager.put("ComboBox.foreground", FOREGROUND)
  UIManager.put("ComboBox.background", BACKGROUND)
  UIManager.put("ComboBox.selectionForeground", SELECTION_FOREGROUND)
  UIManager.put("ComboBox.selectionBackground", BACKGROUND)

  UIManager.put("ComboBox.buttonDarkShadow", BACKGROUND)
  UIManager.put("ComboBox.buttonBackground", FOREGROUND)
  UIManager.put("ComboBox.buttonHighlight", FOREGROUND)
  UIManager.put("ComboBox.buttonShadow", FOREGROUND)

  // UIManager.put("ComboBox.border", BorderFactory.createLineBorder(Color.WHITE))
  // UIManager.put("ComboBox.editorBorder", BorderFactory.createLineBorder(Color.GREEN))
  UIManager.put("ComboBox.border", KamabokoBorder())

  val combo00 = JComboBox(makeModel())
  val combo01 = JComboBox(makeModel())
  val combo02 = JComboBox(makeModel())
  val basicBox = makeBasicBox(combo00, combo01, combo02)

  val tabbedPane = JTabbedPane()
  tabbedPane.addTab("Basic, Metal", makeTitledPanel(null, basicBox, BACKGROUND))
  tabbedPane.addTab("Windows", makeTitledPanel(null, windowsBox, null))

  val check = JCheckBox("editable")
  check.addActionListener { e ->
    val f = (e.source as? JCheckBox)?.isSelected ?: false
    listOf(
      combo00,
      combo01,
      combo02,
      combo0,
      combo1,
      combo2,
    ).forEach { it.setEditable(f) }
    tabbedPane.rootPane.repaint()
  }

  return JPanel(BorderLayout()).also {
    it.add(tabbedPane)
    it.add(check, BorderLayout.SOUTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeWindowsBox(
  combo0: JComboBox<String>,
  combo1: JComboBox<String>,
  combo2: JComboBox<String>,
) = Box.createVerticalBox().also {
  combo0.border = RoundedCornerBorder()
  combo1.border = KamabokoBorder()
  combo2.border = KamabokoBorder()
  if (combo2.ui is WindowsComboBoxUI) {
    combo2.setUI(object : WindowsComboBoxUI() {
      override fun createArrowButton(): JButton {
        val icon = ArrowIcon(Color.BLACK, Color.BLUE)
        return makeArrowButton(icon)
      }
    })
  }
  it.add(makeTitledPanel("RoundRectangle2D:", combo0, null))
  it.add(Box.createVerticalStrut(5))
  it.add(makeTitledPanel("Path2D:", combo1, null))
  it.add(Box.createVerticalStrut(5))
  it.add(makeTitledPanel("WindowsComboBoxUI#createArrowButton():", combo2, null))
  it.add(Box.createVerticalStrut(5))
  it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
}

private fun makeBasicBox(
  combo00: JComboBox<String>,
  combo01: JComboBox<String>,
  combo02: JComboBox<String>,
) = Box.createVerticalBox().also {
  // Clear the EmptyBorder set by WindowsComboBoxUI (XP style) so that
  // installBorder() applies the ComboBox.border of UIManager
  combo00.border = null
  combo00.setUI(MetalComboBoxUI())
  combo01.border = null
  combo01.setUI(BasicComboBoxUI())
  combo02.border = null
  combo02.setUI(object : BasicComboBoxUI() {
    override fun createArrowButton() = makeArrowButton(ArrowIcon(BACKGROUND, FOREGROUND))
  })

  combo02.addMouseListener(ComboRolloverHandler())

  // The first accessible child of a JComboBox is its ComboPopup
  (combo00.accessibleContext.getAccessibleChild(0) as? JComponent)?.border =
    BorderFactory.createMatteBorder(0, 1, 1, 1, FOREGROUND)
  (combo01.accessibleContext.getAccessibleChild(0) as? JComponent)?.border =
    BorderFactory.createMatteBorder(0, 1, 1, 1, FOREGROUND)
  (combo02.accessibleContext.getAccessibleChild(0) as? JComponent)?.border =
    BorderFactory.createMatteBorder(0, 1, 1, 1, FOREGROUND)

  it.add(makeTitledPanel("MetalComboBoxUI:", combo00, BACKGROUND))
  it.add(Box.createVerticalStrut(10))
  it.add(makeTitledPanel("BasicComboBoxUI:", combo01, BACKGROUND))
  it.add(Box.createVerticalStrut(10))
  it.add(makeTitledPanel("BasicComboBoxUI#createArrowButton():", combo02, BACKGROUND))
  it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
}

private fun makeArrowButton(icon: Icon) = JButton(icon).also {
  it.isContentAreaFilled = false
  it.isFocusPainted = false
  it.border = BorderFactory.createEmptyBorder()
}

private fun makeTitledPanel(
  title: String?,
  cmp: Container,
  bgc: Color?,
): Component {
  val p = JPanel(BorderLayout())
  if (cmp.layout is BoxLayout) {
    p.add(cmp, BorderLayout.NORTH)
  } else {
    p.add(cmp)
  }
  if (title != null) {
    val b = BorderFactory.createTitledBorder(BorderFactory.createEmptyBorder(), title)
    if (bgc != null) {
      b.titleColor = Color(bgc.rgb.inv())
    }
    p.border = b
  }
  if (bgc != null) {
    p.isOpaque = true
    p.background = bgc
  }
  return p
}

private fun makeModel() = DefaultComboBoxModel<String>().also {
  it.addElement("1234")
  it.addElement("5555555555555555555555")
  it.addElement("6789000000000")
}

private class ComboRolloverHandler : MouseAdapter() {
  private fun getButtonModel(e: MouseEvent) =
    ((e.component as? Container)?.getComponent(0) as? JButton)?.model

  override fun mouseEntered(e: MouseEvent) {
    getButtonModel(e)?.isRollover = true
  }

  override fun mouseExited(e: MouseEvent) {
    getButtonModel(e)?.isRollover = false
  }

  override fun mousePressed(e: MouseEvent) {
    getButtonModel(e)?.isPressed = true
  }

  override fun mouseReleased(e: MouseEvent) {
    getButtonModel(e)?.isPressed = false
  }
}

private class ArrowIcon(
  private val color: Color,
  private val rolloverColor: Color,
) : Icon {
  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.paint = color
    var shift = 0
    (c as? AbstractButton)?.also {
      val m = it.model
      if (m.isPressed) {
        shift = 1
      } else {
        g2.paint = if (m.isRollover) rolloverColor else color
      }
    }
    g2.translate(x, y + shift)
    g2.drawLine(2, 3, 6, 3)
    g2.drawLine(3, 4, 5, 4)
    g2.drawLine(4, 5, 4, 5)
    g2.dispose()
  }

  override fun getIconWidth() = 9

  override fun getIconHeight() = 9
}

private open class RoundedCornerBorder : AbstractBorder() {
  override fun paintBorder(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    val dx = x.toDouble()
    val dy = y.toDouble()
    val round = Area(makeBorderShape(dx, dy, width - 1.0, height - 1.0))
    c.parent?.also {
      // Fill the area outside the rounded shape with the parent background
      g2.paint = it.background
      val s = Rectangle2D.Double(dx, dy, width.toDouble(), height.toDouble())
      val corner = Area(s)
      corner.subtract(round)
      g2.fill(corner)
    }
    g2.paint = c.foreground
    g2.draw(round)
    g2.dispose()
  }

  open fun makeBorderShape(
    x: Double,
    y: Double,
    w: Double,
    h: Double,
  ): Shape = RoundRectangle2D.Double(x, y, w, h, ARC, ARC)

  override fun getBorderInsets(c: Component) = Insets(4, 8, 4, 8)

  override fun getBorderInsets(
    c: Component?,
    insets: Insets,
  ): Insets {
    insets.set(4, 8, 4, 8)
    return insets
  }
}

private class KamabokoBorder : RoundedCornerBorder() {
  override fun makeBorderShape(
    x: Double,
    y: Double,
    w: Double,
    h: Double,
  ): Shape {
    val r = ARC / 2.0
    // Control point offset to approximate a quarter circle with a cubic Bezier curve
    val rr = r * 4.0 * (sqrt(2.0) - 1.0) / 3.0 // = r * .5522
    val p = Path2D.Double()
    p.moveTo(x, y + h)
    p.lineTo(x, y + r)
    p.curveTo(x, y + r - rr, x + r - rr, y, x + r, y)
    p.lineTo(x + w - r, y)
    p.curveTo(x + w - r + rr, y, x + w, y + r - rr, x + w, y + r)
    p.lineTo(x + w, y + h)
    p.closePath()
    return p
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
