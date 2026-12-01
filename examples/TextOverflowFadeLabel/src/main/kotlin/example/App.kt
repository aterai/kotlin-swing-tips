package example

import java.awt.*
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import javax.swing.*

fun createUI(): Component {
  val text = "012345678901234567890123456789012345678901234567890123456789"
  val box = Box.createVerticalBox().also {
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.add(createTitledPanel("default JLabel ellipsis", JLabel(text)))
    it.add(Box.createVerticalStrut(5))
    it.add(createTitledPanel("html JLabel fade out", FadeOutLabel("<html>$text")))
    it.add(Box.createVerticalStrut(5))
    it.add(createTitledPanel("JLabel TextLayout fade out", TextOverflowFadeLabel(text)))
    it.add(Box.createVerticalStrut(5))
    it.add(createTitledPanel("JLabel BufferedImage fade out", FadingOutLabel(text)))
    it.add(Box.createVerticalGlue())
  }
  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.NORTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTitledPanel(
  title: String,
  c: Component,
): Component {
  val p = JPanel(BorderLayout())
  p.border = BorderFactory.createTitledBorder(title)
  p.add(c)
  return p
}

private class FadeOutLabel(
  text: String,
) : JLabel(text) {
  override fun paintComponent(g: Graphics) {
    val i = insets
    val w = width - i.left - i.right
    val h = height - i.top - i.bottom

    val rect = Rectangle(i.left, i.top, w - LENGTH, h)

    val g2 = g.create() as? Graphics2D ?: return
    g2.font = g.font
    g2.clip = rect
    g2.composite = AlphaComposite.SrcOver.derive(.99999f)
    super.paintComponent(g2)

    // The fade-out area starts at the right edge of the opaque area (not at x = width)
    val fadeX = rect.x + rect.width
    rect.width = 1
    for (j in 0..<LENGTH) {
      rect.x = fadeX + j
      val alpha = maxOf(0f, 1f - (j + 1) / LENGTH.toFloat())
      g2.composite = AlphaComposite.SrcOver.derive(alpha)
      g2.clip = rect
      super.paintComponent(g2)
    }
    g2.dispose()
  }

  companion object {
    private const val LENGTH = 20
  }
}

private class TextOverflowFadeLabel(
  text: String,
) : JLabel(text) {
  override fun paintComponent(g: Graphics) {
    val str = text
    if (str.isNullOrEmpty()) {
      // TextLayout throws IllegalArgumentException for an empty string
      super.paintComponent(g)
      return
    }
    val g2 = g.create() as? Graphics2D ?: return
    g2.font = g.font
    g2.paint = foreground

    val tl = TextLayout(str, font, g2.fontRenderContext)
    val baseline = getBaseline(width, height).toFloat()
    val rect = SwingUtilities.calculateInnerArea(this, null)
    rect.width -= LENGTH
    val textX = rect.x.toFloat()
    g2.clip = rect
    tl.draw(g2, textX, baseline)

    // The fade-out area starts at the right edge of the opaque area (not at x = width)
    val fadeX = rect.x + rect.width
    rect.width = 1
    for (j in 0..<LENGTH) {
      rect.x = fadeX + j
      val alpha = maxOf(0f, 1f - (j + 1) / LENGTH.toFloat())
      g2.composite = AlphaComposite.SrcOver.derive(alpha)
      g2.clip = rect
      tl.draw(g2, textX, baseline)
    }
    g2.dispose()
  }

  companion object {
    private const val LENGTH = 20
  }
}

private class FadingOutLabel(
  text: String,
) : JLabel(text) {
  private val dim = Dimension()
  private var buffer: Image? = null

  override fun paintComponent(g: Graphics) {
    // super.paintComponent(g)
    val w = width
    val h = height
    val str = text
    if (w <= 0 || h <= 0 || str.isNullOrEmpty()) {
      // BufferedImage requires a positive size and TextLayout a non-empty string
      return
    }
    if (buffer == null || dim.width != w || dim.height != h) {
      dim.setSize(w, h)
      buffer = updateImage(dim, str)
    }
    g.drawImage(buffer, 0, 0, this)
  }

  private fun updateImage(
    d: Dimension,
    str: String,
  ): BufferedImage {
    val img = BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_ARGB)
    val g2 = img.createGraphics()
    g2.font = font
    g2.paint = foreground
    val tl = TextLayout(str, font, g2.fontRenderContext)
    val baseline = getBaseline(d.width, d.height).toFloat()
    val i = insets
    tl.draw(g2, i.left.toFloat(), baseline)
    g2.dispose()

    // Fade out the LENGTH pixels at the right edge of the inner area,
    // clamped to the image bounds so that a narrow label does not overflow
    val innerRight = maxOf(0, d.width - i.right)
    val spx = maxOf(0, innerRight - LENGTH)
    val fadeWidth = innerRight - spx
    for (x in 0..<fadeWidth) {
      val factor = 1.0 - x / LENGTH.toDouble()
      for (y in 0..<d.height) {
        val argb = img.getRGB(spx + x, y)
        val rgb = argb and 0x00_FF_FF_FF
        val a = argb shr 24 and 0xFF
        img.setRGB(spx + x, y, (a * factor).toInt() shl 24 or rgb)
      }
    }
    return img
  }

  companion object {
    private const val LENGTH = 20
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
