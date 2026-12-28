package example

import java.awt.*
import java.awt.geom.Ellipse2D
import java.awt.image.BufferedImage
import javax.swing.*
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

fun createUI() = JPanel(BorderLayout()).also {
  it.add(ColorWheel())
  it.preferredSize = Dimension(320, 240)
}

private class ColorWheel : JPanel() {
  // The soft-clipped color wheel does not depend on the panel size,
  // so create it only once instead of on every paintComponent(...) call
  private val colorWheelImage = createSoftClippedImage(createColorMap())

  override fun paintComponent(g: Graphics) {
    super.paintComponent(g)
    g.drawImage(colorWheelImage, (width - SIZE) / 2, (height - SIZE) / 2, this)
  }

  private fun createSoftClippedImage(colorMap: BufferedImage): BufferedImage {
    // Soft Clipping
    val buf = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
    val g2 = buf.createGraphics()
    g2.composite = AlphaComposite.Src
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.fill(Ellipse2D.Float(0f, 0f, SIZE.toFloat(), SIZE.toFloat()))
    g2.composite = AlphaComposite.SrcAtop
    g2.drawImage(colorMap, 0, 0, null)
    g2.dispose()
    return buf
  }

  // Colors: a Color Dialog | Java Graphics
  // https://javagraphics.blogspot.com/2007/04/jcolorchooser-making-alternative.html
  //   https://javagraphics.java.net/
  //   http://www.javased.com/index.php?source_dir=SPREAD/src/colorpicker/swing/ColorPickerPanel.java
  private fun createColorMap(): BufferedImage {
    val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
    val row = IntArray(SIZE)
    val radius = SIZE / 2.0
    for (yi in 0..<SIZE) {
      // Use the pixel center so that the wheel is symmetric about its center
      val y = yi + .5 - radius
      for (xi in 0..<SIZE) {
        val x = xi + .5 - radius
        // Rotate by 90 degrees so that the hue 0f (red) is at the top.
        // A negative hue is fine because Color.HSBtoRGB(...) uses only
        // its fractional part (hue - floor(hue)).
        val theta = atan2(y, x) + PI / 2.0
        val hue = (theta / (2.0 * PI)).toFloat()
        val saturation = minOf(hypot(x, y) / radius, 1.0).toFloat()
        val brightness = 1f
        row[xi] = Color.HSBtoRGB(hue, saturation, brightness)
      }
      image.raster.setDataElements(0, yi, SIZE, 1, row)
    }
    return image
  }

  companion object {
    private const val SIZE = 180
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
