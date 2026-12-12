package example

import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import javax.swing.*

fun createUI(): Component {
  val button1 = RadialGradientButton("JButton JButton JButton JButton")
  button1.foreground = Color.WHITE

  val button2 = RadialGradientPaintButton("JButton JButton JButton JButton")
  button2.foreground = Color.WHITE

  val p = object : JPanel(FlowLayout(FlowLayout.CENTER, 20, 50)) {
    // val color = Color(-0x11cdcdce, true)
    // val color = Color(0xEE_32_32_32.toInt(), true)
    val color = Color(0x32, 0x32, 0x32, 0xEE)
    private val texture = TextureUtils.createCheckerTexture(16, color)

    override fun paintComponent(g: Graphics) {
      val g2 = g.create() as? Graphics2D ?: return
      g2.paint = texture
      g2.fillRect(0, 0, width, height)
      g2.dispose()
      super.paintComponent(g)
    }
  }
  p.isOpaque = false
  p.add(button1)
  p.add(button2)

  return JPanel(BorderLayout()).also {
    it.add(p)
    it.preferredSize = Dimension(320, 240)
  }
}

// Stunning hover effects with CSS variables - Prototypr
// https://blog.prototypr.io/stunning-hover-effects-with-css-variables-f855e7b95330
private open class RadialGradientButton(
  title: String,
) : JButton(title) {
  private val hoverPoint = Point()
  private val animator = Timer(10) { updateRadius() }
  private var radius = 0
  private var hovered = false
  private var buttonShape: Shape = RoundRectangle2D.Double()
  private var cachedSize: Dimension? = null
  private var listener: MouseAdapter? = null

  protected val shape: Shape
    get() = buttonShape

  private fun updateRadius() {
    val r = radius + if (hovered) DELTA else -DELTA
    radius = r.coerceIn(0, MAX_RADIUS)
    // Stop the timer at either end so that it does not keep repainting forever
    if (radius == 0 || radius == MAX_RADIUS) {
      animator.stop()
    }
    repaint()
  }

  override fun updateUI() {
    removeMouseListener(listener)
    removeMouseMotionListener(listener)
    super.updateUI()
    isOpaque = false
    isContentAreaFilled = false
    isFocusPainted = false
    background = BASE_COLOR
    border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
    listener = HoverHandler()
    addMouseListener(listener)
    addMouseMotionListener(listener)
  }

  override fun contains(
    x: Int,
    y: Int,
  ): Boolean {
    updateShapeIfSizeChanged()
    return shape.contains(x.toDouble(), y.toDouble())
  }

  override fun paintComponent(g: Graphics) {
    updateShapeIfSizeChanged()
    paintBackground(g)
    super.paintComponent(g)
  }

  protected open fun paintBackground(g: Graphics) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    fillButtonShape(g2)
    // Intersect with the current clip instead of replacing it with setClip(...),
    // otherwise the gradient could be painted outside the area being repainted
    g2.clip(shape)
    fillHoverCircle(g2)
    g2.dispose()
  }

  protected fun fillButtonShape(g2: Graphics2D) {
    g2.composite = AlphaComposite.Src
    g2.paint = if (getModel().isArmed) ARMED_COLOR else BASE_COLOR
    g2.fill(shape)
  }

  protected fun fillHoverCircle(g2: Graphics2D) {
    if (radius > 0) {
      val diameter = radius + radius
      // The gradient radius is twice the circle radius,
      // so the edge of the circle remains translucent rather than fading out
      g2.paint = RadialGradientPaint(hoverPoint, diameter.toFloat(), DIST, COLORS)
      g2.composite = AlphaComposite.SrcAtop
      val x = hoverPoint.getX() - radius
      val y = hoverPoint.getY() - radius
      g2.fill(Ellipse2D.Double(x, y, diameter.toDouble(), diameter.toDouble()))
    }
  }

  private fun updateShapeIfSizeChanged() {
    val s = size
    if (s != cachedSize) {
      cachedSize = s
      val w = s.width - 1.0
      val h = s.height - 1.0
      buttonShape = RoundRectangle2D.Double(0.0, 0.0, w, h, ARC, ARC)
    }
  }

  private inner class HoverHandler : MouseAdapter() {
    override fun mouseEntered(e: MouseEvent) {
      hovered = true
      animator.start()
    }

    override fun mouseExited(e: MouseEvent) {
      hovered = false
      animator.start()
    }

    override fun mouseMoved(e: MouseEvent) {
      updateLocation(e)
    }

    override fun mouseDragged(e: MouseEvent) {
      updateLocation(e)
    }

    private fun updateLocation(e: MouseEvent) {
      hoverPoint.location = e.point
      e.component.repaint()
    }
  }

  companion object {
    private const val DELTA = 10
    private const val MAX_RADIUS = 200
    private const val ARC = 32.0
    private val DIST = floatArrayOf(0f, 1f)
    private val COLORS = arrayOf(
      Color(0x64_44_05_F7, true),
      Color(0x00_F7_23_59, true),
    )
    private val BASE_COLOR = Color(0xF7_23_59)
    private val ARMED_COLOR = Color(0xFF_AA_AA)
  }
}

private class RadialGradientPaintButton(
  title: String,
) : RadialGradientButton(title) {
  private var buf: BufferedImage? = null

  override fun paintBackground(g: Graphics) {
    val w = width
    val h = height
    val img = buf?.takeIf { it.width == w && it.height == h }
      ?: BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).also { buf = it }
    val g2 = img.createGraphics()
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.composite = AlphaComposite.Clear
    g2.fillRect(0, 0, w, h)
    fillButtonShape(g2)
    // Soft clipping: SrcAtop blends the gradient only where the button shape
    // has already been painted, so no clip is required
    fillHoverCircle(g2)
    g2.dispose()
    g.drawImage(img, 0, 0, this)
  }
}

private object TextureUtils {
  fun createCheckerTexture(
    cs: Int,
    color: Color,
  ): TexturePaint {
    val size = cs * cs
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g2 = img.createGraphics()
    g2.paint = color
    g2.fillRect(0, 0, size, size)
    var i = 0
    while (i * cs < size) {
      var j = 0
      while (j * cs < size) {
        if ((i + j) % 2 == 0) {
          g2.fillRect(i * cs, j * cs, cs, cs)
        }
        j++
      }
      i++
    }
    g2.dispose()
    return TexturePaint(img, Rectangle(size, size))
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
