package example

import java.awt.*
import java.awt.event.ActionListener
import java.awt.event.HierarchyEvent
import java.beans.PropertyChangeEvent
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.util.Optional
import java.util.concurrent.TimeUnit
import java.util.logging.Logger
import javax.swing.*
import javax.swing.border.Border
import javax.swing.event.MenuEvent
import javax.swing.event.MenuListener
import javax.swing.plaf.LayerUI
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val USER_NAME = "admin"
private const val LOGIN = "Login"
private const val PASSWORD = "Password:"
private const val HINT = "user: admin / password: 1234"
private val status = JLabel(HINT)
private val motion = MotionSettings()

fun createUI(): Component {
  val box = Box.createVerticalBox()
  box.add(createFieldShakeDemo())
  box.add(createPanelShakeDemo())
  box.add(createDialogShakeDemo())
  box.add(createLayerShakeDemo())
  return JPanel(BorderLayout()).also {
    it.add(box, BorderLayout.NORTH)
    it.add(status, BorderLayout.SOUTH)
    it.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    it.preferredSize = Dimension(320, 240)
    EventQueue.invokeLater { it.rootPane.jMenuBar = motion.createMenuBar() }
  }
}

// 1. Shake only the JPasswordField
private fun createFieldShakeDemo(): Component {
  val password = JPasswordField(10)
  val shaker = ShakeAnimator(password)
  val submit = createSubmitAction(
    "1. JPasswordField",
    { authenticate(USER_NAME, password.password) },
    password,
    motion.createFeedback(shaker::start, password),
  )
  password.addActionListener(submit)
  val button = JButton(LOGIN)
  button.addActionListener(submit)

  // Use an hgap larger than the amplitude so the field does not overlap its neighbors
  val p = JPanel(FlowLayout(FlowLayout.LEADING, ShakeAnimator.AMPLITUDE + 2, 2))
  p.add(JLabel(PASSWORD))
  p.add(password)
  p.add(button)
  p.border = BorderFactory.createTitledBorder("1. JPasswordField")
  return p
}

// 2. Shake the JPanel that contains the user name and password fields
private fun createPanelShakeDemo(): Component {
  val user = JTextField(10)
  val password = JPasswordField(10)
  val login = createLoginPanel(user, password)
  val shaker = ShakeAnimator(login)
  val submit = createSubmitAction(
    "2. JPanel",
    { authenticate(user.text, password.password) },
    password,
    motion.createFeedback(shaker::start, password),
  )
  password.addActionListener(submit)
  val button = JButton(LOGIN)
  button.addActionListener(submit)

  // Reserve horizontal margins so the shaking panel is not clipped by the outer TitledBorder
  val wrapper = JPanel(FlowLayout(FlowLayout.CENTER, ShakeAnimator.AMPLITUDE + 2, 2))
  wrapper.add(login)
  wrapper.add(button)
  wrapper.border = BorderFactory.createTitledBorder("2. JPanel")
  return wrapper
}

// 3. Shake the JDialog (JOptionPane) that contains the same login panel as 2
private fun createDialogShakeDemo(): Component {
  val button = JButton("Open Login Dialog")
  button.addActionListener { openLoginDialog(button) }
  val p = JPanel(FlowLayout(FlowLayout.LEADING))
  p.add(button)
  p.border = BorderFactory.createTitledBorder("3. JDialog(JOptionPane)")
  return p
}

// 4. Shake only the painting of the JPasswordField with a JLayer, keeping its bounds
private fun createLayerShakeDemo(): Component {
  val password = JPasswordField(10)
  val layerUI = ShakeLayerUI()
  val submit = createSubmitAction(
    "4. JLayer",
    { authenticate(USER_NAME, password.password) },
    password,
    motion.createFeedback(layerUI::start, password),
  )
  password.addActionListener(submit)
  val button = JButton(LOGIN)
  button.addActionListener(submit)

  // The painting is clipped to the JLayer, so reserve the margins inside it
  val view = JPanel(BorderLayout())
  val margin = ShakeAnimator.AMPLITUDE
  view.border = BorderFactory.createEmptyBorder(0, margin, 0, margin)
  view.add(password)

  val p = JPanel(FlowLayout(FlowLayout.LEADING, 2, 2))
  p.add(JLabel(PASSWORD))
  p.add(JLayer(view, layerUI))
  p.add(button)
  p.border = BorderFactory.createTitledBorder("4. JLayer")
  return p
}

private fun openLoginDialog(parent: Component) {
  val user = JTextField(10)
  val password = JPasswordField(10)
  val login = createLoginPanel(user, password)

  // When JButtons are passed as options, JOptionPane does not close automatically on click
  val locale = parent.locale
  val ok = JButton(UIManager.getString("OptionPane.okButtonText", locale))
  val cancel = JButton(UIManager.getString("OptionPane.cancelButtonText", locale))
  val options = arrayOf<Any>(ok, cancel)
  val pane = JOptionPane(
    login,
    JOptionPane.PLAIN_MESSAGE,
    JOptionPane.DEFAULT_OPTION,
    null,
    options,
    ok,
  )
  val dialog = pane.createDialog(parent, LOGIN)
  val shaker = ShakeAnimator(dialog)
  val feedback = motion.createFeedback(shaker::start, password)

  ok.addActionListener {
    if (authenticate(user.text, password.password)) {
      pane.value = ok
    } else {
      rejectInput(password, feedback)
    }
  }
  cancel.addActionListener { pane.value = cancel }
  // The password field has no ActionListener, so the Enter key goes to the default button (OK)
  dialog.rootPane.defaultButton = ok
  user.addHierarchyListener { e ->
    val showingChanged = e.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong() != 0L
    if (showingChanged && e.component.isShowing) {
      EventQueue.invokeLater { user.requestFocusInWindow() }
    }
  }

  dialog.isVisible = true // modal
  shaker.stop()
  dialog.dispose()
  status.text = if (pane.value == ok) "3. JDialog: OK" else "3. JDialog: Canceled"
}

private fun createSubmitAction(
  title: String,
  authenticator: () -> Boolean,
  password: JPasswordField,
  feedback: () -> Unit,
) = ActionListener {
  if (authenticator()) {
    status.text = "$title: OK"
  } else {
    status.text = "$title: NG"
    rejectInput(password, feedback)
  }
}

private fun rejectInput(
  password: JPasswordField,
  feedback: () -> Unit,
) {
  password.text = ""
  password.requestFocusInWindow()
  feedback()
}

private fun createLoginPanel(
  user: JTextField,
  password: JPasswordField,
): JPanel {
  val p = JPanel(GridLayout(2, 2, 5, 5))
  p.add(JLabel("User name:"))
  p.add(user)
  p.add(JLabel(PASSWORD))
  p.add(password)
  return p
}

private fun authenticate(
  user: String,
  password: CharArray,
): Boolean {
  val expected = charArrayOf('1', '2', '3', '4')
  val result = USER_NAME == user && expected.contentEquals(password)
  password.fill(Char(0))
  expected.fill(Char(0))
  return result
}

// Animator that shakes a component (including a Window) horizontally with a damped sine wave
private class ShakeAnimator(
  private val target: Component,
) {
  private val origin = Point()
  private val timer = Timer(DELAY) { tick() }
  private var startTime = 0L

  fun start() {
    UIManager.getLookAndFeel().provideErrorFeedback(target)
    // If called while shaking, reset only the start time instead of re-capturing the shifted origin
    if (!timer.isRunning) {
      origin.location = target.location
      timer.start()
    }
    startTime = System.nanoTime()
  }

  fun stop() {
    if (timer.isRunning) {
      timer.stop()
      restore()
    }
  }

  private fun tick() {
    val t = getProgress(startTime)
    if (isFinished(t) || !target.isShowing) {
      stop()
    } else {
      target.setLocation(origin.x + getOffset(t), origin.y)
    }
  }

  private fun restore() {
    target.location = origin
    // Let the LayoutManager recompute the location in case the parent was resized while shaking
    (target as? JComponent)?.revalidate()
  }

  companion object {
    const val AMPLITUDE = 8 // px
    const val DELAY = 16 // about 60fps
    private val DURATION = TimeUnit.MILLISECONDS.toNanos(400)
    private const val CYCLES = 4.0

    // Elapsed ratio of the shake: 0.0 at the start and 1.0 or more at the end
    fun getProgress(
      startTime: Long,
    ) = (System.nanoTime() - startTime) / DURATION.toDouble()

    fun isFinished(t: Double) = t >= 1.0

    // Horizontal offset of the damped sine wave at the elapsed ratio t
    fun getOffset(t: Double): Int {
      val decay = 1.0 - t
      return (AMPLITUDE * decay * sin(2.0 * PI * CYCLES * t)).roundToInt()
    }
  }
}

// LayerUI that shakes only the painting of its view, without moving any component
private class ShakeLayerUI : LayerUI<JComponent>() {
  private val timer = Timer(ShakeAnimator.DELAY) { tick() }
  private var startTime = 0L
  private var offset = 0

  fun start() {
    UIManager.getLookAndFeel().provideErrorFeedback(null)
    startTime = System.nanoTime()
    timer.start()
  }

  fun stop() {
    timer.stop()
    setOffset(0)
  }

  private fun tick() {
    val t = ShakeAnimator.getProgress(startTime)
    if (ShakeAnimator.isFinished(t)) {
      stop()
    } else {
      setOffset(ShakeAnimator.getOffset(t))
    }
  }

  private fun setOffset(dx: Int) {
    val old = offset
    offset = dx
    firePropertyChange(OFFSET, old, dx)
  }

  override fun uninstallUI(c: JComponent) {
    timer.stop()
    super.uninstallUI(c)
  }

  override fun applyPropertyChange(
    e: PropertyChangeEvent,
    l: JLayer<out JComponent>,
  ) {
    if (OFFSET == e.propertyName) {
      l.repaint()
    }
  }

  override fun paint(
    g: Graphics,
    c: JComponent,
  ) {
    // Only the painting position is shifted, so the bounds and the layout do not change
    val g2 = g.create() as? Graphics2D ?: return
    g2.translate(offset, 0)
    super.paint(g2, c)
    g2.dispose()
  }

  companion object {
    private const val OFFSET = "shakeOffset"
  }
}

// Holds the MotionPolicy selected in the "Motion" menu and switches the error feedback
private class MotionSettings {
  private var policy =
    if (ReducedMotion.isAvailable) MotionPolicy.FOLLOW_SYSTEM else MotionPolicy.ANIMATE

  fun createMenuBar(): JMenuBar {
    val menu = JMenu("Motion")
    val group = ButtonGroup()
    for (p in MotionPolicy.entries) {
      val item = createMenuItem(p)
      group.add(item)
      menu.add(item)
    }
    val follow = menu.getItem(MotionPolicy.FOLLOW_SYSTEM.ordinal)
    menu.addMenuListener(
      object : MenuListener {
        override fun menuSelected(e: MenuEvent) {
          // Show the current OS setting in the label of the "Follow OS setting" item
          if (follow.isEnabled) {
            val reduced = ReducedMotion.prefersReducedMotion()
            val current = if (reduced) "reduce" else "animate"
            follow.text = "${MotionPolicy.FOLLOW_SYSTEM.text} (current: $current)"
          }
        }

        override fun menuDeselected(e: MenuEvent) {
          // not needed
        }

        override fun menuCanceled(e: MenuEvent) {
          // not needed
        }
      },
    )
    val mb = JMenuBar()
    mb.add(menu)
    return mb
  }

  private fun createMenuItem(p: MotionPolicy): JMenuItem {
    val item = JRadioButtonMenuItem(p.text, p == policy)
    item.addActionListener { policy = p }
    if (p == MotionPolicy.FOLLOW_SYSTEM) {
      val availability = ReducedMotion.availability
      item.isEnabled = availability == ReducedMotion.Availability.AVAILABLE
      item.toolTipText = availability.text
    }
    return item
  }

  // Return a function that shakes, or highlights the field instead if motion should be reduced
  fun createFeedback(
    shake: () -> Unit,
    field: JComponent,
  ): () -> Unit {
    val highlighter = ErrorHighlighter(field)
    return {
      if (policy.isReduced()) {
        highlighter.start()
      } else {
        shake()
      }
    }
  }
}

private enum class MotionPolicy(
  val text: String,
) {
  ANIMATE("Always animate"),
  FOLLOW_SYSTEM("Follow OS setting"),
  REDUCE("Always reduce"),
  ;

  fun isReduced() =
    when (this) {
      FOLLOW_SYSTEM -> ReducedMotion.prefersReducedMotion()
      REDUCE -> true
      ANIMATE -> false
    }
}

// Reads the Windows "Animation effects" setting, which corresponds to prefers-reduced-motion
// on the Web, by calling SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION) with the FFM API.
// The FFM API (Java 22+) is accessed via reflection so that this code also runs on older JREs.
private object ReducedMotion {
  private const val MIN_JAVA_VERSION = 22.0

  enum class Availability(
    val text: String,
  ) {
    AVAILABLE("Uses SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION)"),
    NOT_WINDOWS("Windows only"),
    UNSUPPORTED_JAVA("Requires Java 22+"),
    ACCESS_FAILED("Failed to access SystemParametersInfoW"),
  }

  // Lazy initialization: the native handle is created only once on the first access
  private val platform by lazy { checkPlatform() }
  private val invoker by lazy {
    if (platform == Availability.AVAILABLE) SpiInvoker.create() else null
  }

  val availability: Availability
    get() =
      if (platform == Availability.AVAILABLE && invoker == null) {
        Availability.ACCESS_FAILED
      } else {
        platform
      }

  val isAvailable: Boolean
    get() = availability == Availability.AVAILABLE

  // Returns true if the "Animation effects" setting is turned off.
  // Calls the API every time, so a change of the OS setting is reflected immediately.
  fun prefersReducedMotion() = invoker?.isAnimationDisabled() ?: false

  private fun checkPlatform(): Availability {
    val os = System.getProperty("os.name", "").lowercase()
    val version = System.getProperty("java.specification.version", "0")
    return if (os.startsWith("windows")) {
      val supported = version.toDoubleOrNull() ?: 0.0 >= MIN_JAVA_VERSION
      if (supported) Availability.AVAILABLE else Availability.UNSUPPORTED_JAVA
    } else {
      Availability.NOT_WINDOWS
    }
  }

  private class SpiInvoker(
    // BOOL SystemParametersInfoW(UINT uiAction, UINT uiParam, PVOID pvParam, UINT fWinIni)
    private val spi: MethodHandle,
    // void MemorySegment#set(ValueLayout.OfInt, 0L, int) bound to JAVA_INT and offset 0
    private val setter: MethodHandle,
    // int MemorySegment#get(ValueLayout.OfInt, 0L) bound to JAVA_INT and offset 0
    private val getter: MethodHandle,
    // 4-byte MemorySegment allocated once in the global Arena and reused
    private val result: Any,
  ) {
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun isAnimationDisabled() =
      try {
        setter.invokeWithArguments(result, 1) // Treated as enabled if the call fails
        val ok = spi.invokeWithArguments(SPI_GETCLIENTAREAANIMATION, 0, result, 0) as Int
        ok != 0 && getter.invokeWithArguments(result) as Int == 0
      } catch (ex: Throwable) {
        // invokeWithArguments throws Throwable
        false
      }

    companion object {
      private const val SPI_GETCLIENTAREAANIMATION = 0x1042
      private const val PKG = "java.lang.foreign."

      @Suppress("TooGenericExceptionCaught")
      fun create(): SpiInvoker? =
        try {
          createInvoker()
        } catch (ex: ReflectiveOperationException) {
          warn(ex)
        } catch (ex: RuntimeException) {
          warn(ex)
        }

      // e.g. IllegalCallerException wrapped in an InvocationTargetException
      // when the native access is denied
      private fun warn(ex: Exception): SpiInvoker? {
        val cause = ex.cause ?: ex
        Logger.getGlobal().warning(cause::toString)
        return null
      }

      private fun createInvoker(): SpiInvoker {
        val linkerClass = Class.forName(PKG + "Linker")
        val optionClass = Class.forName(PKG + "Linker" + "$" + "Option")
        val arenaClass = Class.forName(PKG + "Arena")
        val lookupClass = Class.forName(PKG + "SymbolLookup")
        val layoutClass = Class.forName(PKG + "MemoryLayout")
        val valueLayoutClass = Class.forName(PKG + "ValueLayout")
        val ofIntClass = Class.forName(PKG + "ValueLayout" + "$" + "OfInt")
        val segmentClass = Class.forName(PKG + "MemorySegment")
        val descriptorClass = Class.forName(PKG + "FunctionDescriptor")

        val javaInt = valueLayoutClass.getField("JAVA_INT").get(null)
        val address = valueLayoutClass.getField("ADDRESS").get(null)
        val arena = arenaClass.getMethod("global").invoke(null)

        // SymbolLookup.libraryLookup("user32", Arena.global()).find("SystemParametersInfoW")
        val user32 = lookupClass
          .getMethod("libraryLookup", String::class.java, arenaClass)
          .invoke(null, "user32", arena)
        val found = lookupClass
          .getMethod("find", String::class.java)
          .invoke(user32, "SystemParametersInfoW") as Optional<*>
        val symbol = found.orElseThrow { NoSuchMethodException("SystemParametersInfoW") }

        // FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT)
        val argLayouts = java.lang.reflect.Array
          .newInstance(layoutClass, 4)
        java.lang.reflect.Array
          .set(argLayouts, 0, javaInt)
        java.lang.reflect.Array
          .set(argLayouts, 1, javaInt)
        java.lang.reflect.Array
          .set(argLayouts, 2, address)
        java.lang.reflect.Array
          .set(argLayouts, 3, javaInt)
        val descriptor = descriptorClass
          .getMethod("of", layoutClass, argLayouts.javaClass)
          .invoke(null, javaInt, argLayouts)

        // Linker.nativeLinker().downcallHandle(symbol, descriptor)
        val linker = linkerClass.getMethod("nativeLinker").invoke(null)
        val options = java.lang.reflect.Array
          .newInstance(optionClass, 0)
        val spi = linkerClass
          .getMethod("downcallHandle", segmentClass, descriptorClass, options.javaClass)
          .invoke(linker, symbol, descriptor, options) as MethodHandle

        val result = arenaClass.getMethod("allocate", layoutClass).invoke(arena, javaInt)
        val lookup = MethodHandles.publicLookup()
        val longType = java.lang.Long.TYPE
        val intType = Integer.TYPE
        val setType = MethodType.methodType(Void.TYPE, ofIntClass, longType, intType)
        val setter = MethodHandles.insertArguments(
          lookup.findVirtual(segmentClass, "set", setType),
          1,
          javaInt,
          0L,
        )
        val getType = MethodType.methodType(intType, ofIntClass, longType)
        val getter = MethodHandles.insertArguments(
          lookup.findVirtual(segmentClass, "get", getType),
          1,
          javaInt,
          0L,
        )
        return SpiInvoker(spi, setter, getter, result)
      }
    }
  }
}

// Alternative error feedback without motion: outline the component in red for a moment
private class ErrorHighlighter(
  private val target: JComponent,
) {
  private val timer = Timer(DURATION) { stop() }
  private var original: Border? = null

  init {
    timer.isRepeats = false
  }

  fun start() {
    UIManager.getLookAndFeel().provideErrorFeedback(target)
    // If called while highlighting, only restart the timer to keep the original border
    if (!timer.isRunning) {
      original = target.border
      target.border = ErrorHighlightBorder(original)
    }
    timer.restart()
  }

  fun stop() {
    if (target.border is ErrorHighlightBorder) {
      target.border = original
    }
    timer.stop()
  }

  companion object {
    private const val DURATION = 400 // ms, same as the shake
  }
}

// Border that paints a red outline over the original border, keeping its insets
private class ErrorHighlightBorder(
  private val delegate: Border?,
) : Border {
  override fun paintBorder(
    c: Component,
    g: Graphics,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
  ) {
    delegate?.paintBorder(c, g, x, y, w, h)
    val g2 = g.create() as? Graphics2D ?: return
    g2.paint = Color.RED
    g2.drawRect(x, y, w - 1, h - 1)
    g2.drawRect(x + 1, y + 1, w - 3, h - 3)
    g2.dispose()
  }

  override fun getBorderInsets(c: Component): Insets =
    delegate?.getBorderInsets(c) ?: Insets(2, 2, 2, 2)

  override fun isBorderOpaque() = false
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
