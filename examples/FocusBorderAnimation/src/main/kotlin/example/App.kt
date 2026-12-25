package example

import java.awt.*
import java.awt.event.FocusEvent
import java.awt.event.FocusListener
import java.awt.geom.Path2D
import java.awt.geom.PathIterator
import java.awt.geom.Point2D
import javax.swing.*
import javax.swing.border.EmptyBorder

fun createUI(): Component {
  val field1 = createTextField("Animated Border 1")
  field1.border = AnimatedBorder(field1)

  val field2 = createTextField("Animated Border 2")
  field2.border = AnimatedBorder(field2)

  val field3 = createTextField("Animated Border 3")
  field3.isEnabled = false
  field3.border = AnimatedBorder(field3)

  val box = Box.createVerticalBox().also {
    it.border = BorderFactory.createEmptyBorder(20, 20, 20, 20)
    it.add(createTextField("Default Border"))
    it.add(Box.createVerticalStrut(30))
    it.add(field1)
    it.add(Box.createVerticalStrut(10))
    it.add(field2)
    it.add(Box.createVerticalStrut(10))
    it.add(field3)
  }

  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.NORTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTextField(text: String) = JTextField(text, 32).also {
  it.isOpaque = false
}

private class AnimatedBorder(
  c: JComponent,
) : EmptyBorder(BORDER, BORDER, BORDER + BOTTOM_SPACE, BORDER) {
  private val animator = Timer(10) { updateProgress(c) }
  private val stroke = BasicStroke(BORDER.toFloat())
  private val bottomStroke = BasicStroke(BORDER / 2f)
  private var startTime = 0L
  private var progress = 0.0

  init {
    c.addFocusListener(object : FocusListener {
      override fun focusGained(e: FocusEvent) {
        startTime = System.currentTimeMillis()
        progress = 0.0
        animator.restart()
      }

      override fun focusLost(e: FocusEvent) {
        animator.stop()
        progress = 0.0
        c.repaint()
      }
    })
  }

  private fun updateProgress(c: Component) {
    val playTime = System.currentTimeMillis() - startTime
    // Clamp to 1.0 so that the last frame always draws the whole path
    progress = (playTime / PLAY_TIME).coerceAtMost(1.0)
    if (playTime >= PLAY_TIME) {
      animator.stop()
    }
    c.repaint()
  }

  override fun paintBorder(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
  ) {
    super.paintBorder(c, g, x, y, w, h)
    val g2 = g.create() as? Graphics2D ?: return
    g2.paint = if (c.isEnabled) Color.ORANGE else Color.GRAY
    g2.translate(x, y)
    g2.stroke = bottomStroke
    g2.drawLine(0, h - BOTTOM_SPACE, w - 1, h - BOTTOM_SPACE)
    if (progress > 0.0) {
      // Create the path from the current size to follow the component resizing
      g2.stroke = stroke
      g2.draw(createBorderPath(w.toDouble(), h - BOTTOM_SPACE - 1.0, progress))
    }
    g2.dispose()
  }

  private fun createBorderPath(
    w: Double,
    h: Double,
    progress: Double,
  ): Path2D {
    val edges = Path2D.Double()
    edges.moveTo(w, h)
    edges.lineTo(w, 0.0)
    edges.lineTo(0.0, 0.0)
    edges.lineTo(0.0, h)
    val points = createPointList(edges)
    val lastIndex = (points.lastIndex * progress).toInt()
    val path = Path2D.Double()
    path.moveTo(w, h)
    points.take(lastIndex + 1).forEach { path.lineTo(it.x, it.y) }
    return path
  }

  private fun createPointList(shape: Shape): List<Point2D> {
    val points = mutableListOf<Point2D>()
    val pi = shape.getPathIterator(null, 0.01)
    val prev = Point2D.Double()
    val coords = DoubleArray(6)
    while (!pi.isDone) {
      val segmentType = pi.currentSegment(coords)
      val current = Point2D.Double(coords[0], coords[1])
      if (segmentType == PathIterator.SEG_MOVETO) {
        points.add(current)
      } else if (segmentType == PathIterator.SEG_LINETO) {
        // Each edge has the same number of points, including its end point
        for (i in 1..DIVISIONS) {
          points.add(interpolate(prev, current, i / DIVISIONS.toDouble()))
        }
      }
      prev.setLocation(current)
      pi.next()
    }
    return points
  }

  private fun interpolate(
    start: Point2D,
    end: Point2D,
    fraction: Double,
  ): Point2D {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val nx = start.x + dx * fraction
    val ny = start.y + dy * fraction
    return Point2D.Double(nx, ny)
  }

  companion object {
    private const val PLAY_TIME = 300.0
    private const val BOTTOM_SPACE = 20
    private const val BORDER = 4
    private const val DIVISIONS = 50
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
