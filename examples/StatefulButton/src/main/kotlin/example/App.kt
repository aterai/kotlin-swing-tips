package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.geom.Arc2D
import java.awt.geom.Path2D
import java.util.EnumMap
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import javax.swing.*

fun createUI(): Component {
  val failure = JCheckBox("Simulate failure")
  val task = Callable {
    // Simulate a time-consuming operation on the worker thread
    TimeUnit.MILLISECONDS.sleep(2000)
    check(!failure.isSelected) { "Failed to save" }
    "Saved"
  }
  val log = JTextArea()
  log.isEditable = false

  val button = StatefulButton("Save", task)
  button.setStateText(StatefulButton.ButtonState.SUCCESS, "Saved!")
  button.setStateText(StatefulButton.ButtonState.FAILURE, "Failed")
  button.addPropertyChangeListener(StatefulButton.STATE_PROPERTY) { e ->
    log.append("${e.oldValue} -> ${e.newValue}\n")
  }

  val p = JPanel(FlowLayout(FlowLayout.LEFT, 10, 10))
  p.add(button)
  p.add(failure)
  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(JScrollPane(log))
    it.preferredSize = Dimension(320, 240)
  }
}

@Suppress("TooManyFunctions")
private class StatefulButton(
  text: String?,
  private val task: Callable<*>,
) : JButton() {
  private val stateTexts = EnumMap<ButtonState, String>(ButtonState::class.java)
  private val spinnerIcon = CometSpinnerIcon(ICON_SIZE)
  private val checkIcon = CheckIcon(ICON_SIZE)
  private val crossIcon = CrossIcon(ICON_SIZE)

  // An off-screen button used only to measure the preferred size of each state.
  // updateUI() is called from the JButton constructor before this property
  // is initialized, so it is declared as nullable
  private val prototype: JButton? = JButton()
  private val spinnerTimer = Timer(16) {
    spinnerIcon.next()
    repaint()
  }
  private val slideTimer = Timer(16) { updateSlide() }
  private val resetTimer = Timer(RESET_DELAY) { updateState(ButtonState.IDLE, false) }
  var state = ButtonState.IDLE
    private set
  private var prevState = ButtonState.IDLE

  // System.nanoTime() of the start of the slide animation
  private var slideStart = 0L
  private var slideProgress = SLIDE_END

  enum class ButtonState {
    IDLE,
    LOADING,
    SUCCESS,
    FAILURE,
  }

  init {
    // The text and icon are painted in paintComponent(...) instead of the ButtonUI
    stateTexts[ButtonState.IDLE] = text.orEmpty()
    resetTimer.isRepeats = false
  }

  // Start the task when the button is clicked (or doClick() is called)
  override fun fireActionPerformed(event: ActionEvent) {
    start()
    super.fireActionPerformed(event)
  }

  fun setStateText(
    s: ButtonState,
    text: String?,
  ) {
    stateTexts[s] = text.orEmpty()
    revalidate()
    repaint()
  }

  // Run the task in a SwingWorker, the done() method is called on the EDT
  // so the button state can be updated safely there
  private fun start() {
    if (state != ButtonState.IDLE) {
      // Ignore clicks while loading or showing the result.
      // The button is not disabled so that the spinner icon is not grayed out.
      return
    }
    updateState(ButtonState.LOADING, true)
    object : SwingWorker<Any?, Unit>() {
      override fun doInBackground(): Any? = task.call()

      override fun done() {
        try {
          get()
          updateState(ButtonState.SUCCESS, true)
        } catch (ex: InterruptedException) {
          updateState(ButtonState.FAILURE, true)
          Thread.currentThread().interrupt()
        } catch (ex: ExecutionException) {
          updateState(ButtonState.FAILURE, true)
          // Show the reason for the failure until the button is reset
          this@StatefulButton.toolTipText = ex.cause?.message
        }
        resetTimer.restart()
      }
    }.execute()
  }

  // If slide is true, the content of the previous state slides up and out,
  // and the content of the new state slides in from the bottom
  fun updateState(
    newState: ButtonState,
    slide: Boolean,
  ) {
    val oldState = state
    prevState = oldState
    state = newState
    toolTipText = null
    if (newState == ButtonState.LOADING) {
      spinnerTimer.start()
    } else {
      spinnerTimer.stop()
    }
    if (slide) {
      slideStart = System.nanoTime()
      slideProgress = 0.0
      slideTimer.start()
    } else {
      slideTimer.stop()
      slideProgress = SLIDE_END
    }
    repaint()
    firePropertyChange(STATE_PROPERTY, oldState, newState)
  }

  private fun updateSlide() {
    // Use the monotonic System.nanoTime() so that the animation is not affected
    // by changes of the system clock
    val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - slideStart)
    var p = elapsed / SLIDE_DURATION.toDouble()
    if (p >= SLIDE_END) {
      p = SLIDE_END
      slideTimer.stop()
    }
    slideProgress = p
    repaint()
  }

  // The text of the LOADING state is not displayed, only the spinner is centered
  private fun getStateText(s: ButtonState) =
    if (s == ButtonState.LOADING) {
      ""
    } else {
      stateTexts[s] ?: stateTexts[ButtonState.IDLE].orEmpty()
    }

  private fun getStateIcon(s: ButtonState): Icon? =
    when (s) {
      ButtonState.LOADING -> spinnerIcon
      ButtonState.SUCCESS -> checkIcon
      ButtonState.FAILURE -> crossIcon
      ButtonState.IDLE -> null
    }

  override fun paintComponent(g: Graphics) {
    // The ButtonUI paints only the background and border because the text is empty
    super.paintComponent(g)
    val g2 = g.create() as? Graphics2D ?: return
    val hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints")
    if (hints is Map<*, *>) {
      g2.addRenderingHints(hints)
    }
    g2.font = font
    // Clip so that the sliding content is not drawn over the border
    val r = SwingUtilities.calculateInnerArea(this, null)
    g2.clip(r)
    if (slideProgress < SLIDE_END) {
      val dy = Math.round(r.height * easeOutCubic(slideProgress)).toInt()
      paintContent(g2, prevState, r, -dy)
      paintContent(g2, state, r, r.height - dy)
    } else {
      paintContent(g2, state, r, 0)
    }
    g2.dispose()
  }

  // Paint the icon and text of the state centered in the rectangle,
  // shifted vertically by dy
  private fun paintContent(
    g2: Graphics2D,
    s: ButtonState,
    r: Rectangle,
    dy: Int,
  ) {
    val text = getStateText(s)
    val icon = getStateIcon(s)
    val fm = g2.fontMetrics
    val textWidth = if (text.isEmpty()) 0 else fm.stringWidth(text)
    val iconWidth = icon?.iconWidth ?: 0
    val gap = if (textWidth > 0 && iconWidth > 0) iconTextGap else 0
    var x = r.x + (r.width - iconWidth - gap - textWidth) / 2
    val cy = r.y + r.height / 2 + dy
    if (icon != null) {
      icon.paintIcon(this, g2, x, cy - icon.iconHeight / 2)
      x += iconWidth + gap
    }
    if (textWidth > 0) {
      g2.paint = if (isEnabled) foreground else UIManager.getColor("Button.disabledText")
      g2.drawString(text, x.toFloat(), cy + (fm.ascent - fm.descent) / 2f)
    }
  }

  override fun updateUI() {
    super.updateUI()
    // updateUI() is called from the JButton constructor before the property is initialized
    prototype?.updateUI()
  }

  // Use the largest size of all states so that the button size does not
  // change when the text and icon are switched.
  // The size is measured with the prototype button instead of calculating it
  // from the FontMetrics, because some LookAndFeels adjust the preferred size
  // (e.g. WindowsButtonUI makes the width and height odd numbers).
  override fun getPreferredSize(): Dimension {
    val d = super.getPreferredSize()
    // Respect the size explicitly set by setPreferredSize(...)
    val p = prototype
    if (!isPreferredSizeSet && p != null) {
      p.font = font
      p.margin = margin
      p.iconTextGap = iconTextGap
      for (s in ButtonState.entries) {
        p.text = getStateText(s)
        p.icon = getStateIcon(s)
        val ps = p.preferredSize
        d.width = maxOf(d.width, ps.width)
        d.height = maxOf(d.height, ps.height)
      }
    }
    return d
  }

  // Restart the spinner if the button is added again while the task is running
  override fun addNotify() {
    super.addNotify()
    if (state == ButtonState.LOADING) {
      spinnerTimer.start()
    }
  }

  // Only the animations are stopped here. The one-shot resetTimer is kept
  // running, otherwise the button would stay in the SUCCESS or FAILURE state
  // and ignore all clicks after it is added again.
  override fun removeNotify() {
    spinnerTimer.stop()
    slideTimer.stop()
    slideProgress = SLIDE_END
    super.removeNotify()
  }

  companion object {
    const val STATE_PROPERTY = "statefulButtonState"
    private const val ICON_SIZE = 16
    private const val RESET_DELAY = 1500
    private const val SLIDE_DURATION = 300
    private const val SLIDE_END = 1.0

    // Ease-out cubic: starts fast and decelerates towards the end
    private fun easeOutCubic(t: Double): Double {
      val u = 1.0 - t
      return 1.0 - u * u * u
    }
  }
}

// A spinner with a comet-like tail rotating clockwise: the arc has a round
// head, and the tail becomes thinner and fades out towards its end
private class CometSpinnerIcon(
  private val size: Int,
) : Icon {
  private val comet = Path2D.Double()
  private val wedge = Arc2D.Double(Arc2D.PIE)
  private var headAngle = 90.0

  fun next() {
    // Arc2D angles increase counterclockwise, so decrease the angle to rotate clockwise
    headAngle = (headAngle - SPEED + 360.0) % 360.0
  }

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
    g2.paint = c.foreground
    val cx = x + size / 2.0
    val cy = y + size / 2.0
    val halfWidth = size / 14.0
    updateComet(cx, cy, size / 2.0 - halfWidth, halfWidth)

    // Fill the whole comet shape once for each fan-shaped (pie) clip with a
    // different alpha. A non-rectangular clip is not antialiased, so each pixel
    // belongs to exactly one wedge and no seams appear between the wedges,
    // while the outline of the comet shape itself is still antialiased.
    val baseClip = g2.clip
    val d = size * 2.0
    val extent = TAIL_EXTENT / STEPS
    for (i in 0..<STEPS) {
      // i = 0 is the end of the tail and i = STEPS - 1 is next to the head
      val start = headAngle + TAIL_EXTENT - (i + 1) * extent
      wedge.setArc(cx - size, cy - size, d, d, start, extent, Arc2D.PIE)
      g2.clip = baseClip
      g2.clip(wedge)
      val alpha = alphaAt((i + .5) / STEPS)
      g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha)
      g2.fill(comet)
    }
    // The round head in front of the arc is opaque
    val front = 360.0 - TAIL_EXTENT
    wedge.setArc(cx - size, cy - size, d, d, headAngle - front, front, Arc2D.PIE)
    g2.clip = baseClip
    g2.clip(wedge)
    g2.composite = AlphaComposite.SrcOver
    g2.fill(comet)
    g2.dispose()
  }

  // Create a closed shape whose width decreases from the head to the end of the tail
  private fun updateComet(
    cx: Double,
    cy: Double,
    r: Double,
    halfWidth: Double,
  ) {
    comet.reset()
    // Outer edge from the end of the tail to the head
    for (i in 0..STEPS) {
      val t = i / STEPS.toDouble()
      val a = Math.toRadians(headAngle + TAIL_EXTENT * (1.0 - t))
      val rr = r + widthAt(t, halfWidth)
      if (i == 0) {
        comet.moveTo(cx + rr * Math.cos(a), cy - rr * Math.sin(a))
      } else {
        comet.lineTo(cx + rr * Math.cos(a), cy - rr * Math.sin(a))
      }
    }
    // Round cap: a half circle from the outer side to the inner side through the front
    val h = Math.toRadians(headAngle)
    val hx = cx + r * Math.cos(h)
    val hy = cy - r * Math.sin(h)
    for (i in 1..<CAP_STEPS) {
      val a = h - Math.PI * i / CAP_STEPS
      comet.lineTo(hx + halfWidth * Math.cos(a), hy - halfWidth * Math.sin(a))
    }
    // Inner edge from the head back to the end of the tail
    for (i in STEPS downTo 0) {
      val t = i / STEPS.toDouble()
      val a = Math.toRadians(headAngle + TAIL_EXTENT * (1.0 - t))
      val rr = r - widthAt(t, halfWidth)
      comet.lineTo(cx + rr * Math.cos(a), cy - rr * Math.sin(a))
    }
    comet.closePath()
  }

  override fun getIconWidth() = size

  override fun getIconHeight() = size

  companion object {
    private const val TAIL_EXTENT = 270.0
    private const val STEPS = 60
    private const val CAP_STEPS = 12
    private const val SPEED = 8.0

    // Width of the end of the tail relative to the width of the head
    private const val TAIL_WIDTH_RATIO = .2

    // t = 0 is the end of the tail and t = 1 is the head.
    // The head side is opaque and the alpha decreases smoothly (smoothstep)
    // towards the end of the tail, so that there is no visible boundary.
    private fun alphaAt(t: Double): Float {
      val a = minOf(1.0, t * 1.6)
      return (a * a * (3.0 - 2.0 * a)).toFloat()
    }

    private fun widthAt(
      t: Double,
      halfWidth: Double,
    ) = halfWidth * (TAIL_WIDTH_RATIO + (1.0 - TAIL_WIDTH_RATIO) * t)
  }
}

private class CheckIcon(
  private val size: Int,
) : Icon {
  override fun paintIcon(
    c: Component?,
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
    g2.paint = COLOR
    g2.fillOval(0, 0, size, size)
    val check = Path2D.Double()
    check.moveTo(size * .25, size * .52)
    check.lineTo(size * .43, size * .70)
    check.lineTo(size * .75, size * .32)
    g2.paint = Color.WHITE
    g2.stroke = BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
    g2.draw(check)
    g2.dispose()
  }

  override fun getIconWidth() = size

  override fun getIconHeight() = size

  companion object {
    private val COLOR = Color(0x2E_A0_43)
  }
}

private class CrossIcon(
  private val size: Int,
) : Icon {
  override fun paintIcon(
    c: Component?,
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
    g2.paint = COLOR
    g2.fillOval(0, 0, size, size)
    val cross = Path2D.Double()
    val a = size * .32
    val b = size * .68
    cross.moveTo(a, a)
    cross.lineTo(b, b)
    cross.moveTo(b, a)
    cross.lineTo(a, b)
    g2.paint = Color.WHITE
    g2.stroke = BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
    g2.draw(cross)
    g2.dispose()
  }

  override fun getIconWidth() = size

  override fun getIconHeight() = size

  companion object {
    private val COLOR = Color(0xD0_3A_2F)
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
