package example

import java.awt.*
import java.awt.geom.AffineTransform
import java.awt.geom.Path2D
import javax.swing.*
import javax.swing.plaf.basic.BasicPasswordFieldUI
import javax.swing.text.Element
import javax.swing.text.PasswordView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun createUI(): Component {
  val pf1 = JPasswordField()
  pf1.echoChar = '★'
  val pf2 = object : JPasswordField() {
    override fun updateUI() {
      super.updateUI()
      setUI(IconPasswordFieldUI.createUI(this))
    }
  }
  return JPanel(GridLayout(2, 1)).also {
    it.add(makeTitledPanel("setEchoChar('★')", pf1))
    it.add(makeTitledPanel("drawEchoCharacter", pf2))
    it.border = BorderFactory.createEmptyBorder(10, 5, 10, 5)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun makeTitledPanel(
  title: String,
  cmp: Component,
): Component {
  val p = JPanel(GridBagLayout())
  p.border = BorderFactory.createTitledBorder(title)
  val c = GridBagConstraints()
  c.weightx = 1.0
  c.fill = GridBagConstraints.HORIZONTAL
  c.insets = Insets(5, 5, 5, 5)
  p.add(cmp, c)
  return p
}

private class IconPasswordFieldUI : BasicPasswordFieldUI() {
  override fun create(elem: Element) = IconPasswordView(elem)

  class IconPasswordView(
    element: Element?,
  ) : PasswordView(element) {
    private val icon = StarIcon()

    // PasswordView#drawEchoCharacter(Graphics, int, int, char) is kept for Java 8 compatibility
    // Java 9: drawEchoCharacter(Graphics2D, float, float, char)
    @Suppress("OVERRIDE_DEPRECATION")
    override fun drawEchoCharacter(
      g: Graphics,
      x: Int,
      y: Int,
      c: Char,
    ): Int {
      // PasswordView computes the caret position and the hit test from
      // FontMetrics#charWidth(echoChar), so the icon is centered in that cell
      // and the returned advance must be the same width.
      val fm = g.fontMetrics
      val w = fm.charWidth(c)
      val ix = x + (w - icon.iconWidth) / 2
      val iy = y - fm.ascent + (fm.height - icon.iconHeight) / 2
      icon.paintIcon(null, g, ix, iy)
      return x + w
    }
  }

  companion object {
    fun createUI(c: JPasswordField): IconPasswordFieldUI {
      c.echoChar = '■' // U+25A0: As wide as a CJK character cell (full width)
      return IconPasswordFieldUI()
    }
  }
}

private class StarIcon : Icon {
  private val star = createStar(6, 3, 8)
  private val bounds = star.bounds

  private fun createStar(
    r1: Int,
    r2: Int,
    vertexCount: Int,
  ): Shape {
    val outerRadius = maxOf(r1, r2).toDouble()
    val innerRadius = minOf(r1, r2).toDouble()
    val step = PI / vertexCount
    val p = Path2D.Double()
    p.moveTo(outerRadius, 0.0)
    for (i in 1..<vertexCount * 2) {
      val r = if (i % 2 == 0) outerRadius else innerRadius
      val angle = step * i
      p.lineTo(r * cos(angle), r * sin(angle))
    }
    p.closePath()
    // Point the first vertex upward and move the center to (outerRadius, outerRadius)
    val at = AffineTransform.getTranslateInstance(outerRadius, outerRadius)
    at.rotate(-PI / 2.0)
    return at.createTransformedShape(p)
  }

  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(x, y)
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.paint = Color.PINK
    g2.fill(star)
    g2.dispose()
  }

  override fun getIconWidth() = bounds.width

  override fun getIconHeight() = bounds.height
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
