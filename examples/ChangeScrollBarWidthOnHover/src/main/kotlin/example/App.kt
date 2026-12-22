package example

import java.awt.*
import java.awt.event.ActionListener
import java.awt.event.MouseEvent
import java.time.LocalDateTime
import java.time.ZoneId
import javax.swing.*
import javax.swing.Timer
import javax.swing.plaf.LayerUI
import javax.swing.plaf.basic.BasicScrollBarUI
import kotlin.math.sign

private const val MIN_WIDTH = 6
private const val COLLAPSE_DELAY = 500
private val scrollBarPanel = JPanel()
private val animator = Timer(10) { scrollBarPanel.revalidate() }
private var willExpand = false

fun createUI() = JPanel(GridLayout(1, 2)).also {
  it.add(makeScrollBarOnHoverScrollPane())
  it.add(JLayer(makeTranslucentScrollBar(makeList()), ScrollBarOnHoverLayerUI()))
  it.preferredSize = Dimension(320, 240)
}

private fun makeScrollBarOnHoverScrollPane(): Component {
  val scroll = JScrollPane(makeList())
  scroll.horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
  scrollBarPanel.layout = HoverLayout()
  scrollBarPanel.add(scroll.verticalScrollBar)
  val wrap = JPanel(BorderLayout())
  wrap.add(scrollBarPanel, BorderLayout.EAST)
  wrap.add(scroll)
  return JLayer(wrap, HoverLayer())
}

private fun startAnimation(
  expand: Boolean,
  initialDelay: Int,
) {
  willExpand = expand
  animator.initialDelay = initialDelay
  // restart() also cancels a pending animation in the opposite direction
  animator.restart()
}

private fun makeList(): Component {
  val m = DefaultListModel<String>()
  for (i in 0..<50) {
    m.addElement("%05d: %s".format(i, LocalDateTime.now(ZoneId.systemDefault())))
  }
  return JList(m)
}

private fun makeTranslucentScrollBar(c: Component) = object : JScrollPane(c) {
  override fun isOptimizedDrawingEnabled() = false // JScrollBar is overlap

  override fun updateUI() {
    super.updateUI()
    EventQueue.invokeLater {
      getVerticalScrollBar().setUI(TranslucentScrollBarUI())
      setComponentZOrder(getVerticalScrollBar(), 0)
      setComponentZOrder(getViewport(), 1)
      getVerticalScrollBar().isOpaque = false
      getVerticalScrollBar().preferredSize =
        Dimension(TranslucentScrollBarUI.MIN_WIDTH, 0)
    }
    setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS)
    setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER)
    layout = TranslucentScrollPaneLayout()
  }
}

private class HoverLayout : BorderLayout(0, 0) {
  private var controlsWidth = MIN_WIDTH

  override fun preferredLayoutSize(target: Container): Dimension {
    val ps = super.preferredLayoutSize(target)
    if (animator.isRunning) {
      val targetWidth = if (willExpand) ps.width else MIN_WIDTH
      // move one pixel toward the target width, and stop once it is reached
      controlsWidth += (targetWidth - controlsWidth).sign
      if (controlsWidth == targetWidth) {
        animator.stop()
      }
    }
    ps.width = controlsWidth
    return ps
  }
}

private class HoverLayer : LayerUI<JPanel>() {
  private var isDragging = false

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

  override fun processMouseMotionEvent(
    e: MouseEvent,
    l: JLayer<out JPanel>,
  ) {
    if (e.id == MouseEvent.MOUSE_DRAGGED && getScrollBar(e.component) != null) {
      isDragging = true
    }
  }

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JPanel>,
  ) {
    val c = e.component
    // The arrow buttons are also treated as a part of the JScrollBar
    val bar = getScrollBar(c) ?: return
    when (e.id) {
      MouseEvent.MOUSE_ENTERED -> {
        if (!isDragging) {
          startAnimation(true, 0)
        }
      }

      MouseEvent.MOUSE_EXITED -> {
        if (!isDragging) {
          startAnimation(false, COLLAPSE_DELAY)
        }
      }

      MouseEvent.MOUSE_RELEASED -> {
        mouseReleased(bar, SwingUtilities.convertPoint(c, e.point, bar))
      }
    }
    l.view.repaint()
  }

  private fun mouseReleased(
    bar: JScrollBar,
    pt: Point,
  ) {
    // Keep the expanded width while the mouse cursor is still inside the JScrollBar
    if (isDragging && !bar.contains(pt)) {
      startAnimation(false, COLLAPSE_DELAY)
    }
    isDragging = false
  }

  private fun getScrollBar(c: Component) =
    c as? JScrollBar
      ?: SwingUtilities.getAncestorOfClass(JScrollBar::class.java, c) as? JScrollBar
}

private class TranslucentScrollPaneLayout : ScrollPaneLayout() {
  override fun layoutContainer(parent: Container) {
    if (parent is JScrollPane) {
      val availR = SwingUtilities.calculateInnerArea(parent, null)
      viewport?.bounds = availR
      vsb?.also {
        val barWidth = TranslucentScrollBarUI.MAX_WIDTH
        it.setLocation(availR.x + availR.width - barWidth, availR.y)
        it.setSize(barWidth, availR.height)
        vsb.isVisible = true
      }
    }
  }
}

private class InvisibleButton : JButton() {
  override fun getPreferredSize() = Dimension()
}

private class TranslucentScrollBarUI : BasicScrollBarUI() {
  override fun createDecreaseButton(orientation: Int) = InvisibleButton()

  override fun createIncreaseButton(orientation: Int) = InvisibleButton()

  override fun paintTrack(
    g: Graphics,
    c: JComponent,
    r: Rectangle,
  ) {
    // val g2 = g.create() as? Graphics2D ?: return
    // g2.setPaint(Color(100, 100, 100, 100))
    // g2.fillRect(r.x, r.y, r.width - 1, r.height - 1)
    // g2.dispose()
  }

  override fun paintThumb(
    g: Graphics,
    c: JComponent,
    r: Rectangle,
  ) {
    val sb = c as? JScrollBar
    val color: Color
    if (sb == null || !sb.isEnabled || r.width > r.height) {
      return
    } else if (isDragging) {
      color = DRAGGING_COLOR
    } else if (isThumbRollover) {
      color = ROLLOVER_COLOR
    } else {
      color = DEFAULT_COLOR
      // Narrow the thumb to the preferred width and align it to the right edge
      val dw = r.width - sb.preferredSize.width
      r.x += dw
      r.width -= dw
    }
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.paint = color
    g2.fillRect(r.x, r.y, r.width - 2, r.height - 1)
    g2.dispose()
  }

  companion object {
    const val MAX_WIDTH = 12
    const val MIN_WIDTH = 6
    private val DEFAULT_COLOR = Color(100, 100, 100, 190)
    private val DRAGGING_COLOR = Color(100, 100, 100, 220)
    private val ROLLOVER_COLOR = Color(100, 100, 100, 220)
  }
}

private class ScrollBarOnHoverLayerUI : LayerUI<JScrollPane>() {
  private val timer = Timer(2000, null)
  private var listener: ActionListener? = null

  override fun installUI(c: JComponent) {
    super.installUI(c)
    (c as? JLayer<*>)?.layerEventMask = AWTEvent.MOUSE_EVENT_MASK
    timer.isRepeats = false
  }

  override fun uninstallUI(c: JComponent) {
    (c as? JLayer<*>)?.layerEventMask = 0
    timer.stop()
    super.uninstallUI(c)
  }

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JScrollPane>,
  ) {
    val c = e.component as? JScrollBar ?: return
    when (e.id) {
      MouseEvent.MOUSE_ENTERED -> {
        // Cancel the pending shrink when the mouse cursor re-enters within the delay
        timer.stop()
        val max = TranslucentScrollBarUI.MAX_WIDTH
        c.preferredSize = Dimension(max, 0)
      }

      MouseEvent.MOUSE_EXITED -> {
        timer.removeActionListener(listener)
        listener = ActionListener {
          val min = TranslucentScrollBarUI.MIN_WIDTH
          c.preferredSize = Dimension(min, 0)
          l.view.revalidate()
          l.view.repaint()
        }
        timer.addActionListener(listener)
        timer.restart()
      }
    }
    l.view.repaint()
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
