package example

import java.awt.*
import java.awt.event.InputEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.*
import javax.swing.plaf.LayerUI
import kotlin.math.roundToInt

fun createUI(): Component {
  // Nimbus merges "Nimbus.Overrides" into defaults shared by all sliders, so
  // pass the full defaults to keep the painters set below out of this slider
  val def = UIManager.getLookAndFeelDefaults()
  def["Slider.thumbWidth"] = 40
  def["Slider.thumbHeight"] = 40
  val slider0 = createToggleSlider(def)
  val d = createSliderDefaults()
  val slider1 = createToggleSlider(d)
  slider1.addMouseMotionListener(object : MouseAdapter() {
    override fun mouseDragged(e: MouseEvent) {
      super.mouseDragged(e)
      e.component.repaint()
    }
  })
  val layer = JLayer(createToggleSlider(d), ToggleSwitchLayerUI())
  return JPanel().also {
    it.add(createTitledPanel("Default", createToggleSlider(null)))
    it.add(createTitledPanel("Thumb size", slider0))
    it.add(createTitledPanel("SliderTrack", slider1))
    it.add(createTitledPanel("JSlider + JLayer", layer))
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createToggleSlider(d: UIDefaults?): JSlider {
  val slider = object : JSlider(0, 1, 0) {
    override fun getPreferredSize() = Dimension(100, 40)
  }
  slider.font = slider.font.deriveFont(Font.BOLD, 32f)
  if (d != null) {
    slider.putClientProperty("Nimbus.Overrides", d)
  }
  return slider
}

private fun createSliderDefaults(): UIDefaults {
  val d = UIDefaults()
  d["Slider.thumbWidth"] = 40
  d["Slider.thumbHeight"] = 40
  d["Slider:SliderTrack[Enabled].backgroundPainter"] = createBackgroundPainter()
  val thumbPainter = createThumbPainter()
  d["Slider:SliderThumb[Disabled].backgroundPainter"] = thumbPainter
  d["Slider:SliderThumb[Enabled].backgroundPainter"] = thumbPainter
  d["Slider:SliderThumb[Focused+MouseOver].backgroundPainter"] = thumbPainter
  d["Slider:SliderThumb[Focused+Pressed].backgroundPainter"] = thumbPainter
  d["Slider:SliderThumb[Focused].backgroundPainter"] = thumbPainter
  d["Slider:SliderThumb[MouseOver].backgroundPainter"] = thumbPainter
  d["Slider:SliderThumb[Pressed].backgroundPainter"] = thumbPainter
  return d
}

private fun createBackgroundPainter() = Painter<JSlider> { g, c, w, h ->
  val arc = 40
  val fillLeft = 2
  val fillTop = 2
  val trackWidth = w - fillLeft - fillLeft
  val trackHeight = h - fillTop - fillTop
  val baseline = trackHeight - fillTop - fillTop
  val off = "Off"
  g.setRenderingHint(
    RenderingHints.KEY_ANTIALIASING,
    RenderingHints.VALUE_ANTIALIAS_ON,
  )
  g.color = Color.GRAY
  g.fillRoundRect(fillLeft, fillTop, trackWidth, trackHeight, arc, arc)
  g.paint = Color.WHITE
  g.drawString(off, w - g.fontMetrics.stringWidth(off) - fillLeft * 5, baseline)
  val trackRect = Rectangle(fillLeft, fillTop, trackWidth, trackHeight)
  val fillRight = getPositionForValue(c, trackRect)
  g.color = Color.ORANGE
  g.fillRoundRect(fillLeft + 1, fillTop, fillRight - fillLeft, trackHeight, arc, arc)
  g.paint = Color.WHITE
  if (fillRight - fillLeft > 0) {
    g.drawString("On", fillLeft * 5, baseline)
  }
  g.stroke = BasicStroke(2.5f)
  g.drawRoundRect(fillLeft, fillTop, trackWidth, trackHeight, arc, arc)
}

private fun createThumbPainter() = Painter<JSlider> { g, _, w, h ->
  val gap = 8
  g.setRenderingHint(
    RenderingHints.KEY_ANTIALIASING,
    RenderingHints.VALUE_ANTIALIAS_ON,
  )
  g.paint = Color.WHITE
  g.fillOval(gap, gap, w - gap * 2, h - gap * 2)
}

// @see javax/swing/plaf/basic/BasicSliderUI#xPositionForValue(int value)
private fun getPositionForValue(
  slider: JSlider,
  trackRect: Rectangle,
): Int {
  val min = slider.minimum
  val max = slider.maximum
  val trackLength = trackRect.width
  val valueRange = max.toFloat() - min.toFloat()
  val pixelsPerValue = trackLength.toFloat() / valueRange
  val value = slider.value
  val trackLeft = trackRect.x
  val trackRight = trackRect.x + trackRect.width - 1
  return (trackLeft + pixelsPerValue * (value.toFloat() - min))
    .roundToInt()
    .coerceIn(trackLeft..trackRight)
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

private class ToggleSwitchLayerUI : LayerUI<JSlider>() {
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
    l: JLayer<out JSlider>,
  ) {
    val slider = l.view
    if (!slider.isEnabled || !SwingUtilities.isLeftMouseButton(e)) {
      return
    }
    if (e.id == MouseEvent.MOUSE_PRESSED) {
      // Replace the left button press with a right button press so that pressing
      // the track does not change the value, while the thumb can still be dragged
      e.component.dispatchEvent(
        MouseEvent(
          e.component,
          e.id,
          e.getWhen(),
          InputEvent.BUTTON3_DOWN_MASK,
          e.x,
          e.y,
          e.xOnScreen,
          e.yOnScreen,
          e.clickCount,
          e.isPopupTrigger,
          MouseEvent.BUTTON3,
        ),
      )
      e.consume()
    } else if (e.id == MouseEvent.MOUSE_CLICKED) {
      val min = slider.minimum
      slider.value = if (slider.value == min) slider.maximum else min
    }
  }

  override fun processMouseMotionEvent(
    e: MouseEvent,
    l: JLayer<out JSlider>,
  ) {
    if (e.id == MouseEvent.MOUSE_DRAGGED) {
      l.view.repaint()
    }
  }
}

fun main() {
  EventQueue.invokeLater {
    runCatching {
      UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel")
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
