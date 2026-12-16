package example

import java.awt.*
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import java.awt.event.MouseEvent
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import javax.swing.*
import javax.swing.plaf.basic.BasicToolBarUI
import kotlin.math.roundToInt

fun createUI(): Component {
  val toolBar = JToolBar("ToolBarButton")
  val leftToRight = toolBar.componentOrientation.isLeftToRight
  val check = JCheckBox("", leftToRight)
  check.toolTipText = "isLeftToRight"
  check.addActionListener {
    val b = (it.source as? JCheckBox)?.isSelected == true
    toolBar.componentOrientation = if (b) {
      ComponentOrientation.LEFT_TO_RIGHT
    } else {
      ComponentOrientation.RIGHT_TO_LEFT
    }
    toolBar.revalidate()
  }
  createList().forEach {
    toolBar.add(createToolBarButton(it))
  }
  toolBar.add(check)
  return JPanel(BorderLayout()).also {
    it.add(toolBar, BorderLayout.NORTH)
    it.add(JScrollPane(JTree()))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createToolBarButton(item: ColorItem): Component {
  val button = ToolBarButton(item)
  button.isOpaque = false
  button.toolTipText = item.title
  button.isFocusPainted = false
  return button
}

private class ToolBarButton(
  item: ColorItem,
) : JButton(item.icon) {
  // updateUI() is called from the JButton constructor before this property
  // is initialized, so the tip is created lazily in getTip()
  private var tip: BalloonToolTip? = null

  override fun getToolTipLocation(e: MouseEvent): Point? {
    val txt = getToolTipText(e)
    val bar = SwingUtilities.getAncestorOfClass(JToolBar::class.java, this)
    var pt: Point? = null
    if (txt != null && bar is JToolBar) {
      val balloon = getTip()
      val placement = getToolBarPlacement(bar)
      // ToolTipManager calls this before createToolTip() and setTipText(...),
      // so set the text here to get the size of the balloon for this button.
      balloon.tipText = txt
      balloon.setTailPlacement(placement)
      val tipSize = balloon.preferredSize
      pt = getTipLocation(size, tipSize, placement)
      if (!componentOrientation.isLeftToRight) {
        // ToolTipManager shifts the tip to the left by its width
        // when the orientation of this button is right-to-left.
        pt.x += tipSize.width
      }
    }
    return pt
  }

  override fun createToolTip(): JToolTip = getTip()

  private fun getTip() = tip ?: BalloonToolTip().also {
    it.component = this
    tip = it
  }

  override fun updateUI() {
    super.updateUI()
    // The cached tip is not a child of this button, so recreate it for the new LookAndFeel
    tip = null
  }
}

private fun getToolBarPlacement(bar: JToolBar): String {
  var placement = BorderLayout.NORTH
  if (isFloating(bar)) {
    if (bar.orientation == SwingConstants.VERTICAL) {
      val leftToRight = bar.componentOrientation.isLeftToRight
      placement = if (leftToRight) BorderLayout.WEST else BorderLayout.EAST
    }
  } else {
    val lm = bar.parent?.layout
    if (lm is BorderLayout) {
      placement = lm.getConstraints(bar)?.toString() ?: BorderLayout.NORTH
    }
  }
  return placement
}

private fun isFloating(bar: JToolBar) = (bar.ui as? BasicToolBarUI)?.isFloating == true

// Place the tip of the tail at the center of the button edge facing the content.
private fun getTipLocation(
  btnSize: Dimension,
  tipSize: Dimension,
  placement: String,
): Point {
  val dx: Double
  val dy: Double
  when (placement) {
    BorderLayout.WEST -> {
      dx = btnSize.getWidth()
      dy = (btnSize.getHeight() - tipSize.getHeight()) / 2.0
    }

    BorderLayout.EAST -> {
      dx = -tipSize.getWidth()
      dy = (btnSize.getHeight() - tipSize.getHeight()) / 2.0
    }

    BorderLayout.SOUTH -> {
      dx = (btnSize.getWidth() - tipSize.getWidth()) / 2.0
      dy = -tipSize.getHeight()
    }

    else -> {
      dx = (btnSize.getWidth() - tipSize.getWidth()) / 2.0
      dy = btnSize.getHeight()
    }
  }
  return Point(dx.roundToInt(), dy.roundToInt())
}

private fun createList() = listOf(
  ColorItem("red", ColorIcon(Color.RED)),
  ColorItem("green", ColorIcon(Color.GREEN)),
  ColorItem("blue", ColorIcon(Color.BLUE)),
  ColorItem("cyan", ColorIcon(Color.CYAN)),
  ColorItem("magenta", ColorIcon(Color.MAGENTA)),
  ColorItem("orange", ColorIcon(Color.ORANGE)),
  ColorItem("pink", ColorIcon(Color.PINK)),
  ColorItem("yellow", ColorIcon(Color.YELLOW)),
)

private class BalloonToolTip : JToolTip() {
  // The text is painted by the JLabel instead of the ToolTipUI so that
  // the LookAndFeel (e.g. NimbusLookAndFeel) does not paint its own background
  private val label = JLabel("", SwingConstants.CENTER)
  private var listener: HierarchyListener? = null
  private var tailPlacement = BorderLayout.NORTH

  init {
    // This tip is recreated by ToolBarButton#updateUI() when the LookAndFeel changes
    label.border = BorderFactory.createEmptyBorder(2, 5, 2, 5)
    LookAndFeel.installColorsAndFont(
      label,
      "ToolTip.background",
      "ToolTip.foreground",
      "ToolTip.font",
    )
    layout = BorderLayout()
    add(label)
  }

  override fun updateUI() {
    removeHierarchyListener(listener)
    super.updateUI()
    listener = HierarchyListener { e ->
      val c = e.component
      val f = e.changeFlags.toInt() and HierarchyEvent.SHOWING_CHANGED != 0
      if (f && c.isShowing) {
        val w = SwingUtilities.getWindowAncestor(c)
        if (isTranslucencyCapablePopup(w)) {
          // Popup$HeavyWeightWindow: make the area outside the balloon transparent
          w.background = Color(0x0, true)
        }
      }
    }
    addHierarchyListener(listener)
    isOpaque = false
    // Leave room for the tail on every side
    border = BorderFactory.createEmptyBorder(TAIL_SIZE, TAIL_SIZE, TAIL_SIZE, TAIL_SIZE)
  }

  override fun setTipText(tipText: String?) {
    super.setTipText(tipText)
    label.text = tipText
  }

  // Sets the side of the balloon on which the tail is drawn:
  // BorderLayout.NORTH, WEST, SOUTH or EAST
  fun setTailPlacement(placement: String) {
    if (tailPlacement != placement) {
      tailPlacement = placement
      repaint()
    }
  }

  override fun getPreferredSize(): Dimension = layout.preferredLayoutSize(this)

  override fun paintComponent(g: Graphics) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    val balloon = createBalloonShape()
    g2.paint = background
    g2.fill(balloon)
    g2.paint = foreground
    g2.draw(balloon)
    g2.dispose()
  }

  private fun createBalloonShape(): Shape {
    val i = insets
    // -1: keep the 1px outline inside the component bounds
    val w = width - i.left - i.right - 1.0
    val h = height - i.top - i.bottom - 1.0
    val cx = w / 2.0
    val cy = h / 2.0
    val tail = Path2D.Double()
    when (tailPlacement) {
      BorderLayout.WEST -> {
        tail.moveTo(0.0, cy - TAIL_SIZE)
        tail.lineTo(-TAIL_SIZE.toDouble(), cy)
        tail.lineTo(0.0, cy + TAIL_SIZE)
      }

      BorderLayout.EAST -> {
        tail.moveTo(w, cy - TAIL_SIZE)
        tail.lineTo(w + TAIL_SIZE, cy)
        tail.lineTo(w, cy + TAIL_SIZE)
      }

      BorderLayout.SOUTH -> {
        tail.moveTo(cx - TAIL_SIZE, h)
        tail.lineTo(cx, h + TAIL_SIZE)
        tail.lineTo(cx + TAIL_SIZE, h)
      }

      else -> {
        tail.moveTo(cx - TAIL_SIZE, 0.0)
        tail.lineTo(cx, -TAIL_SIZE.toDouble())
        tail.lineTo(cx + TAIL_SIZE, 0.0)
      }
    }
    val area = Area(RoundRectangle2D.Double(0.0, 0.0, w, h, ARC, ARC))
    area.add(Area(tail))
    val tx = i.left.toDouble()
    val ty = i.top.toDouble()
    return AffineTransform.getTranslateInstance(tx, ty).createTransformedShape(area)
  }

  companion object {
    private const val TAIL_SIZE = 4
    private const val ARC = 4.0

    private fun isTranslucencyCapablePopup(w: Window?): Boolean {
      val gc = w?.graphicsConfiguration
      return gc != null && gc.isTranslucencyCapable && w.type == Window.Type.POPUP
    }
  }
}

private class ColorIcon(
  private val color: Color,
) : Icon {
  override fun paintIcon(c: Component, g: Graphics, x: Int, y: Int) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(x, y)
    g2.paint = color
    g2.fillRect(1, 1, iconWidth - 2, iconHeight - 2)
    g2.dispose()
  }

  override fun getIconWidth() = 16

  override fun getIconHeight() = 16
}

private data class ColorItem(
  val title: String,
  val icon: Icon,
)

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
