package example

import java.awt.*
import javax.swing.*
import kotlin.math.abs

fun createUI(): Component {
  val desktop = JDesktopPane()
  desktop.background = Color.GRAY.brighter()
  desktop.dragMode = JDesktopPane.OUTLINE_DRAG_MODE
  desktop.desktopManager = MagneticDesktopManager()

  val magneticFrame1 = createFrame("Frame1")
  desktop.add(magneticFrame1)
  magneticFrame1.setLocation(30, 10)
  magneticFrame1.isVisible = true

  val magneticFrame2 = createFrame("Frame2")
  desktop.add(magneticFrame2)
  magneticFrame2.setLocation(50, 30)
  magneticFrame2.isVisible = true

  desktop.preferredSize = Dimension(320, 240)
  return desktop
}

private fun createFrame(title: String): JInternalFrame {
  val frame = JInternalFrame(title, false, false, true, true)
  frame.setSize(200, 100)
  return frame
}

private class MagneticDesktopManager : DefaultDesktopManager() {
  override fun dragFrame(
    frame: JComponent,
    x: Int,
    y: Int,
  ) {
    val c = SwingUtilities.getAncestorOfClass(JDesktopPane::class.java, frame)
    if (c is JDesktopPane) {
      // the largest x and y at which the frame touches the right and bottom edges
      val maxX = c.width - frame.width
      val maxY = c.height - frame.height
      super.dragFrame(frame, snap(x, maxX), snap(y, maxY))
    } else {
      super.dragFrame(frame, x, y)
    }
  }

  // Snap the position to the nearer edge (0 or max) if the gap is small enough
  private fun snap(
    pos: Int,
    max: Int,
  ): Int {
    val gap = max - pos
    return if (pos < gap) {
      if (isNear(pos)) 0 else pos
    } else {
      if (isNear(gap)) max else pos
    }
  }

  private fun isNear(gap: Int) = abs(gap) < SNAP_DISTANCE

  companion object {
    private const val SNAP_DISTANCE = 10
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
