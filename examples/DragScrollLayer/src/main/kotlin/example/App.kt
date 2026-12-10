package example

import java.awt.*
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.event.MouseInputAdapter
import javax.swing.plaf.LayerUI

fun createUI(): Component {
  val box1 = createTestBox()
  box1.border = BorderFactory.createTitledBorder("DragScrollListener")
  val l = DragScrollListener()
  box1.addMouseListener(l)
  box1.addMouseMotionListener(l)

  val box2 = createTestBox()
  box2.border = BorderFactory.createTitledBorder("DragScrollLayerUI")

  return JPanel(GridLayout(1, 2, 5, 5)).also {
    it.add(JScrollPane(box1))
    it.add(JLayer(JScrollPane(box2), DragScrollLayerUI()))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createTestBox(): Box {
  val tab1 = JTabbedPane()
  tab1.addTab("aaa", JLabel("11111111111"))
  tab1.addTab("bbb", JCheckBox("2222222222"))

  val tab2 = JTabbedPane()
  tab2.addTab("ccc cc", JLabel("3333"))
  tab2.addTab("ddd dd", JLabel("444444444444"))

  val tree = JTree()
  tree.visibleRowCount = 5

  val box = Box.createVerticalBox()
  box.add(JLabel("aaa aaa aaa aaa aaa aaa"))
  box.add(Box.createVerticalStrut(5))
  box.add(tab1)
  box.add(Box.createVerticalStrut(5))
  box.add(JCheckBox("bbb bbb bbb bbb"))
  box.add(Box.createVerticalStrut(5))
  box.add(tab2)
  box.add(Box.createVerticalStrut(5))
  box.add(JSlider(0, 100, 50))
  box.add(Box.createVerticalStrut(5))
  box.add(JScrollPane(tree))
  box.add(Box.createVerticalStrut(5))
  box.add(JButton("ccc ccc"))
  box.add(Box.createVerticalGlue())
  return box
}

private class DragScrollListener : MouseInputAdapter() {
  private val defaultCursor = Cursor.getDefaultCursor()
  private val handCursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
  private val prevPt = Point()

  override fun mouseDragged(e: MouseEvent) {
    val c = e.component
    (SwingUtilities.getUnwrappedParent(c) as? JViewport)?.also {
      val cp = SwingUtilities.convertPoint(c, e.point, it)
      val rect = it.viewRect
      rect.translate(prevPt.x - cp.x, prevPt.y - cp.y)
      (c as? JComponent)?.scrollRectToVisible(rect)
      prevPt.location = cp
    }
  }

  override fun mousePressed(e: MouseEvent) {
    val c = e.component
    c.cursor = handCursor
    (SwingUtilities.getUnwrappedParent(c) as? JViewport)?.also {
      prevPt.location = SwingUtilities.convertPoint(c, e.point, it)
    }
  }

  override fun mouseReleased(e: MouseEvent) {
    e.component.cursor = defaultCursor
  }
}

private class DragScrollLayerUI : LayerUI<JScrollPane>() {
  private val prevPt = Point()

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

  override fun processMouseEvent(
    e: MouseEvent,
    l: JLayer<out JScrollPane>,
  ) {
    val c = e.component
    if (e.id == MouseEvent.MOUSE_PRESSED && !isKnobDraggable(c)) {
      prevPt.location = SwingUtilities.convertPoint(c, e.point, l.view.viewport)
    }
  }

  override fun processMouseMotionEvent(
    e: MouseEvent,
    l: JLayer<out JScrollPane>,
  ) {
    val c = e.component
    if (e.id == MouseEvent.MOUSE_DRAGGED && !isKnobDraggable(c)) {
      val viewport = l.view.viewport
      // Use viewport coordinates because the view itself moves while dragging
      val cp = SwingUtilities.convertPoint(c, e.point, viewport)
      val rect = viewport.viewRect
      rect.translate(prevPt.x - cp.x, prevPt.y - cp.y)
      (viewport.view as? JComponent)?.scrollRectToVisible(rect)
      prevPt.location = cp
    }
  }

  // The arrow buttons are children of the JScrollBar, so check the ancestors too
  private fun isKnobDraggable(c: Component) =
    c is JSlider || c is JScrollBar ||
      SwingUtilities.getAncestorOfClass(JScrollBar::class.java, c) != null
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
