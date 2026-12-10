package example

import java.awt.*
import java.awt.color.ColorSpace
import java.awt.event.MouseEvent
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.awt.image.ColorConvertOp
import javax.imageio.ImageIO
import javax.swing.*
import javax.swing.plaf.LayerUI

fun createUI(): Component {
  val cl = Thread.currentThread().contextClassLoader
  val url = cl.getResource("example/test.png")
  val source = url?.openStream()?.use(ImageIO::read) ?: createMissingImage()
  val g = source.createGraphics()
  g.drawImage(source, 0, 0, null)
  g.dispose()
  val colorConvert = ColorConvertOp(ColorSpace.getInstance(ColorSpace.CS_GRAY), null)
  val destination = colorConvert.filter(source, null)

  val before = createBeforeCanvas(source)
  val after = createAfterCanvas(destination)
  val split = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, before, after).also {
    it.isContinuousLayout = true
    it.resizeWeight = .5
    it.dividerSize = 0
  }

  val layerUI = DividerLocationDragLayerUI()
  val check = JCheckBox("Paint divider")
  check.addActionListener { e ->
    layerUI.setPaintDividerEnabled((e.source as? JCheckBox)?.isSelected == true)
  }

  return JPanel(BorderLayout()).also {
    it.add(JLayer(split, layerUI))
    it.add(check, BorderLayout.SOUTH)
    it.isOpaque = false
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createBeforeCanvas(source: Image) = object : JComponent() {
  override fun paintComponent(g: Graphics) {
    super.paintComponent(g)
    val iw = source.getWidth(this)
    val ih = source.getHeight(this)
    val p = SwingUtilities.getUnwrappedParent(this)
    val dim = p.size
    val x = (dim.width - iw) / 2
    val y = (dim.height - ih) / 2
    g.drawImage(source, x, y, iw, ih, this)
  }
}

private fun createAfterCanvas(destination: Image) = object : JComponent() {
  override fun paintComponent(g: Graphics) {
    super.paintComponent(g)
    val parent = SwingUtilities.getUnwrappedParent(this)
    if (parent is JComponent) {
      val g2 = g.create() as? Graphics2D ?: return
      val iw = destination.getWidth(this)
      val ih = destination.getHeight(this)
      // Shift the origin to the left edge of the JSplitPane so that both images overlap
      g2.translate(-location.x + parent.insets.left, 0)
      val dim = parent.size
      val x = (dim.width - iw) / 2
      val y = (dim.height - ih) / 2
      g2.drawImage(destination, x, y, iw, ih, this)
      g2.dispose()
    }
  }
}

private fun createMissingImage(): BufferedImage {
  val missingIcon = MissingIcon()
  val w = missingIcon.iconWidth
  val h = missingIcon.iconHeight
  val bi = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
  val g2 = bi.createGraphics()
  missingIcon.paintIcon(null, g2, 0, 0)
  g2.dispose()
  return bi
}

private class DividerLocationDragLayerUI : LayerUI<JSplitPane>() {
  private val startPt = Point()
  private val defaultCursor = Cursor.getDefaultCursor()
  private val resizeCursor = Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR)
  private val thumb = Ellipse2D.Double()
  private var dividerLocation = 0
  private var dragging = false
  private var rollover = false
  private var dividerEnabled = false

  override fun installUI(c: JComponent) {
    super.installUI(c)
    if (c is JLayer<*>) {
      c.layerEventMask =
        AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK
    }
  }

  override fun uninstallUI(c: JComponent) {
    (c as? JLayer<*>)?.layerEventMask = 0
    super.uninstallUI(c)
  }

  override fun paint(
    g: Graphics,
    c: JComponent,
  ) {
    super.paint(g, c)
    if ((rollover || dragging) && c is JLayer<*>) {
      updateThumbLocation(c.view, thumb)
      val g2 = g.create() as? Graphics2D ?: return
      g2.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON,
      )
      g2.paint = THUMB_COLOR
      g2.fill(thumb)
      if (dividerEnabled) {
        paintDivider(g2)
      }
      g2.dispose()
    }
  }

  private fun paintDivider(g2: Graphics2D) {
    g2.stroke = BasicStroke(5f)
    g2.paint = Color.WHITE
    g2.draw(thumb)

    val cx = thumb.centerX
    val cy = thumb.centerY

    val line = Line2D.Double(cx, 0.0, cx, thumb.minY)
    g2.draw(line)

    val v = 8.0
    val mx = cx - thumb.getWidth() / 4.0 + v / 2.0
    val triangle = Path2D.Double()
    triangle.moveTo(mx, cy - v)
    triangle.lineTo(mx - v, cy)
    triangle.lineTo(mx, cy + v)
    triangle.closePath()
    g2.fill(triangle)

    // Mirror the line and the arrow to the opposite side by rotating
    // 180 degrees around the center
    val at = AffineTransform.getQuadrantRotateInstance(2, cx, cy)
    g2.draw(at.createTransformedShape(line))
    g2.fill(at.createTransformedShape(triangle))
  }

  fun setPaintDividerEnabled(enabled: Boolean) {
    this.dividerEnabled = enabled
  }

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JSplitPane>,
  ) {
    val splitPane = l.view
    when (e.id) {
      MouseEvent.MOUSE_ENTERED -> rollover = true
      MouseEvent.MOUSE_EXITED -> rollover = false
      MouseEvent.MOUSE_RELEASED -> dragging = false
      MouseEvent.MOUSE_PRESSED -> mousePressed(e, splitPane)
    }
    splitPane.repaint()
  }

  private fun mousePressed(
    e: MouseEvent,
    splitPane: JSplitPane,
  ) {
    val c = e.component
    if (isDraggable(splitPane, c)) {
      val pt = SwingUtilities.convertPoint(c, e.point, splitPane)
      dragging = thumb.contains(pt)
      startPt.location = pt
      dividerLocation = splitPane.dividerLocation
    }
  }

  override fun processMouseMotionEvent(
    e: MouseEvent,
    l: JLayer<out JSplitPane>,
  ) {
    val splitPane = l.view
    val c = e.component
    // The thumb is in JSplitPane coordinates, so convert from the source component
    val pt = SwingUtilities.convertPoint(c, e.point, splitPane)
    when (e.id) {
      MouseEvent.MOUSE_MOVED -> {
        splitPane.cursor = if (thumb.contains(pt)) resizeCursor else defaultCursor
      }

      MouseEvent.MOUSE_DRAGGED -> {
        if (dragging && isDraggable(splitPane, c)) {
          val delta = if (splitPane.orientation == JSplitPane.HORIZONTAL_SPLIT) {
            pt.x - startPt.x
          } else {
            pt.y - startPt.y
          }
          splitPane.dividerLocation = maxOf(0, dividerLocation + delta)
        }
      }
    }
  }

  private fun isDraggable(
    splitPane: JSplitPane,
    c: Component,
  ) = splitPane == c || splitPane == SwingUtilities.getUnwrappedParent(c)

  private fun updateThumbLocation(c: Component, thumb: Ellipse2D) {
    val splitPane = c as? JSplitPane ?: return
    val pos = splitPane.dividerLocation
    if (splitPane.orientation == JSplitPane.HORIZONTAL_SPLIT) {
      thumb.setFrame(pos - R, splitPane.height / 2.0 - R, R + R, R + R)
    } else {
      thumb.setFrame(splitPane.width / 2.0 - R, pos - R, R + R, R + R)
    }
  }

  companion object {
    private const val R = 25.0
    private val THUMB_COLOR = Color(255, 100, 100, 100)
  }
}

private class MissingIcon : Icon {
  override fun paintIcon(
    c: Component?,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    val w = iconWidth
    val h = iconHeight
    val gap = w / 5
    g2.color = Color.ORANGE
    g2.fillRect(x, y, w, h)
    g2.color = Color.CYAN
    g2.stroke = BasicStroke(w / 8f)
    g2.drawLine(x + gap, y + gap, x + w - gap, y + h - gap)
    g2.drawLine(x + gap, y + h - gap, x + w - gap, y + gap)
    g2.dispose()
  }

  override fun getIconWidth() = 320

  override fun getIconHeight() = 240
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
