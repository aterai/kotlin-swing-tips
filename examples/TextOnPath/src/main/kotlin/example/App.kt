package example

import java.awt.*
import java.awt.font.GlyphVector
import java.awt.geom.AffineTransform
import java.awt.geom.Arc2D
import java.awt.geom.FlatteningPathIterator
import java.awt.geom.Path2D
import java.awt.geom.PathIterator
import java.awt.geom.Point2D
import javax.swing.*
import kotlin.math.atan2
import kotlin.math.hypot

fun createUI(): Component {
  val p = object : JPanel() {
    override fun paintComponent(g: Graphics) {
      super.paintComponent(g)
      val g2 = g.create() as? Graphics2D ?: return
      g2.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON,
      )
      val text = "protected void paint"
      val font = g2.font.deriveFont(32f)
      val gv = font.createGlyphVector(g2.fontRenderContext, text)
      if (gv.numGlyphs > 0) {
        val path = Arc2D.Double(50.0, 50.0, 200.0, 150.0, 180.0, -180.0, Arc2D.OPEN)
        g2.paint = Color.RED
        g2.draw(path)
        g2.paint = Color.BLACK
        g2.fill(createTextOnPath(path, gv))
      }
      g2.dispose()
    }
  }
  p.preferredSize = Dimension(320, 240)
  return p
}

// Mutable state shared while walking along the flattened path
private class PathState {
  // index of the next glyph to place
  var idx = 0

  // distance from prevPt to the center of the next glyph
  var next = 0.0

  // half the advance of the next glyph
  var nextAdvance = 0.0

  // start point of the current subpath, used for SEG_CLOSE
  val startPt = Point2D.Double()
  val prevPt = Point2D.Double()
}

// Based on ShapeStroke.java from "Fun with Java2D - Strokes"
// http://www.jhlabs.com/java/java2d/strokes/
// (no repetition, no extra character spacing)
fun createTextOnPath(shape: Shape, gv: GlyphVector): Shape {
  val result = Path2D.Double()
  val state = PathState()
  val length = gv.numGlyphs
  val points = DoubleArray(6)
  val pi = FlatteningPathIterator(shape.getPathIterator(null), 1.0)
  while (state.idx < length && !pi.isDone) {
    when (pi.currentSegment(points)) {
      PathIterator.SEG_MOVETO -> {
        state.startPt.setLocation(points[0], points[1])
        state.prevPt.setLocation(points[0], points[1])
        state.nextAdvance = gv.getGlyphMetrics(state.idx).advance * .5
        state.next = state.nextAdvance
      }

      PathIterator.SEG_LINETO -> {
        appendGlyphsOnLine(result, state, points[0], points[1], gv)
      }

      PathIterator.SEG_CLOSE -> {
        // SEG_CLOSE has no coordinates, so treat it as a line
        // back to the start point of the current subpath
        appendGlyphsOnLine(result, state, state.startPt.x, state.startPt.y, gv)
      }
    }
    pi.next()
  }
  return result
}

private fun appendGlyphsOnLine(
  result: Path2D,
  state: PathState,
  toX: Double,
  toY: Double,
  gv: GlyphVector,
) {
  val dx = toX - state.prevPt.x
  val dy = toY - state.prevPt.y
  val distance = hypot(dx, dy)
  // Skip zero-length segments to avoid division by zero
  if (distance > 0.0 && distance >= state.next) {
    val angle = atan2(dy, dx)
    val length = gv.numGlyphs
    while (state.idx < length && distance >= state.next) {
      val ratio = state.next / distance
      val x = state.prevPt.x + dx * ratio
      val y = state.prevPt.y + dy * ratio
      val advance = state.nextAdvance
      state.nextAdvance = getNextAdvance(gv, state.idx)
      // Rotate the glyph around its horizontal center
      val at = AffineTransform.getTranslateInstance(x, y)
      at.rotate(angle)
      val pt = gv.getGlyphPosition(state.idx)
      at.translate(-pt.x - advance, -pt.y)
      result.append(at.createTransformedShape(gv.getGlyphOutline(state.idx)), false)
      state.next += advance + state.nextAdvance
      state.idx++
    }
  }
  state.next -= distance
  state.prevPt.setLocation(toX, toY)
}

// Returns half the advance of the glyph following idx, or 0 for the last glyph
private fun getNextAdvance(gv: GlyphVector, idx: Int): Double {
  val nextIdx = idx + 1
  return if (nextIdx < gv.numGlyphs) gv.getGlyphMetrics(nextIdx).advance * .5 else 0.0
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
