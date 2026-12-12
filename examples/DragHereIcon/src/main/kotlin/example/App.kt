package example

import java.awt.*
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.io.File
import javax.swing.*
import kotlin.math.PI
import kotlin.math.sin

fun createUI(): Component {
  val icon = DragHereIcon()
  val label = JLabel(icon)
  label.text = "<html>Drag <b>Files</b> Here"
  label.verticalTextPosition = SwingConstants.BOTTOM
  label.horizontalTextPosition = SwingConstants.CENTER
  label.foreground = Color.GRAY
  label.font = Font(Font.SERIF, Font.PLAIN, 24)
  val listener = FileDropListener(ArrowAnimator(label, icon))
  label.dropTarget = DropTarget(label, DnDConstants.ACTION_COPY, listener, true)
  return JPanel().also {
    it.add(label)
    it.preferredSize = Dimension(320, 240)
  }
}

private class DragHereIcon : Icon {
  var arrowOffset = 0.0

  override fun paintIcon(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
  ) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.translate(x, y)
    g2.stroke = BasicStroke(BORDER_SIZE)
    g2.paint = LINE_COLOR
    g2.draw(BORDER)
    g2.stroke = BasicStroke(SLIT_WIDTH)
    g2.paint = UIManager.getColor("Panel.background")
    val n = SLIT_NUM + 1
    val v = ICON_WIDTH / n
    val m = n * v
    for (i in 1..<n) {
      val a = i * v
      g2.drawLine(a, 0, a, m)
      g2.drawLine(0, a, m, a)
    }
    // Prevent the outline from snapping to whole pixels during the animation
    g2.setRenderingHint(
      RenderingHints.KEY_STROKE_CONTROL,
      RenderingHints.VALUE_STROKE_PURE,
    )
    g2.translate(ICON_WIDTH / 2.0, ICON_HEIGHT / 2.0 + arrowOffset)
    g2.stroke = BasicStroke(ARROW_STROKE)
    g2.paint = LINE_COLOR
    g2.draw(ARROW)
    g2.dispose()
  }

  override fun getIconWidth() = ICON_WIDTH

  override fun getIconHeight() = ICON_HEIGHT

  companion object {
    private const val ICON_WIDTH = 100
    private const val ICON_HEIGHT = 100
    private const val BORDER_SIZE = 8f
    private const val SLIT_WIDTH = 8f
    private const val ARROW_STROKE = 4f
    private const val ARC_SIZE = 16
    private const val SLIT_NUM = 3
    private val BORDER = RoundRectangle2D.Double(
      BORDER_SIZE.toDouble(),
      BORDER_SIZE.toDouble(),
      (ICON_WIDTH - 2 * BORDER_SIZE - 1).toDouble(),
      (ICON_HEIGHT - 2 * BORDER_SIZE - 1).toDouble(),
      ARC_SIZE.toDouble(),
      ARC_SIZE.toDouble(),
    )
    private val ARROW = createArrow(40.0, 46.0)
    private val LINE_COLOR = Color.GRAY

    // Creates a downward arrow centered at the origin
    private fun createArrow(
      width: Double,
      height: Double,
    ): Shape {
      val headX = width / 2.0
      val shaftX = width / 4.0
      val tipY = height / 2.0
      return Path2D.Double().also {
        it.moveTo(-shaftX, -tipY)
        it.lineTo(shaftX, -tipY)
        it.lineTo(shaftX, 0.0)
        it.lineTo(headX, 0.0)
        it.lineTo(0.0, tipY)
        it.lineTo(-headX, 0.0)
        it.lineTo(-shaftX, 0.0)
        it.closePath()
      }
    }
  }
}

private class ArrowAnimator(
  private val component: Component,
  private val icon: DragHereIcon,
) {
  private val timer = Timer(DELAY) { nextFrame() }
  private var frame = 0

  fun start() {
    // Do nothing if already running, since dragOver is called repeatedly
    timer.start()
  }

  fun stop() {
    timer.stop()
    moveArrow(0)
  }

  private fun nextFrame() {
    moveArrow((frame + 1) % FRAMES_PER_CYCLE)
  }

  private fun moveArrow(nextFrame: Int) {
    frame = nextFrame
    icon.arrowOffset = AMPLITUDE * sin(2.0 * PI * frame / FRAMES_PER_CYCLE)
    component.repaint()
  }

  companion object {
    private const val DELAY = 20
    private const val FRAMES_PER_CYCLE = 40
    private const val AMPLITUDE = 6.0
  }
}

private class FileDropListener(
  private val animator: ArrowAnimator,
) : DropTargetAdapter() {
  override fun dragEnter(e: DropTargetDragEvent) {
    updateDragStatus(e)
  }

  override fun dragOver(e: DropTargetDragEvent) {
    updateDragStatus(e)
  }

  override fun dragExit(e: DropTargetEvent) {
    animator.stop()
  }

  override fun drop(e: DropTargetDropEvent) {
    // dragExit is not called when the files are dropped
    animator.stop()
    if (e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
      e.acceptDrop(DnDConstants.ACTION_COPY)
      val paths = getFilePaths(e.transferable)
      // Complete the drop before opening the modal dialog so as not to block the drag source
      e.dropComplete(paths.isNotEmpty())
      if (paths.isNotEmpty()) {
        val c = e.dropTargetContext.component
        JOptionPane.showMessageDialog(c.parent, paths)
      }
    } else {
      e.rejectDrop()
    }
  }

  private fun updateDragStatus(e: DropTargetDragEvent) {
    if (e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
      e.acceptDrag(DnDConstants.ACTION_COPY)
      animator.start()
    } else {
      e.rejectDrag()
      animator.stop()
    }
  }

  private fun getFilePaths(transferable: Transferable) = runCatching {
    val list = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
    list
      ?.filterIsInstance<File>()
      ?.joinToString("\n") { it.absolutePath }
      .orEmpty()
  }.getOrDefault("")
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
