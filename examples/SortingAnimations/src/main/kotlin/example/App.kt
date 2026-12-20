package example

import java.awt.*
import java.awt.event.ItemEvent
import java.awt.event.ItemListener
import java.util.Collections
import java.util.concurrent.ExecutionException
import javax.swing.*
import javax.swing.Timer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

private const val MIN_NUMBER = 50
private const val MAX_NUMBER = 500
private val plotArea = Rectangle(5, 5, 310, 170)

// The list is modified by the SwingWorker thread and read by the EDT
private val array = Collections.synchronizedList(ArrayList<Double>(MAX_NUMBER))
private val distributionCombo = JComboBox(InputDistribution.entries.toTypedArray())
private val algorithmCombo = JComboBox(SortAlgorithm.entries.toTypedArray())
private val numberModel = SpinnerNumberModel(150, MIN_NUMBER, MAX_NUMBER, 10)
private val numberSpinner = JSpinner(numberModel)
private val startButton = JButton("Start")
private val cancelButton = JButton("Cancel")
private val canvas = SortingCanvas(plotArea, array)
private var worker: SwingWorker<String, DotTrail>? = null
private var needsRegeneration = false

fun createUI(): Component {
  generateArray()
  setComponentsEnabled(true)

  startButton.addActionListener { startSorting() }
  cancelButton.addActionListener {
    worker?.takeUnless { it.isDone }?.cancel(true)
  }

  val listener = ItemListener { e ->
    if (e.stateChange == ItemEvent.SELECTED) {
      resetArray()
    }
  }
  distributionCombo.addItemListener(listener)
  algorithmCombo.addItemListener(listener)
  numberSpinner.addChangeListener { resetArray() }

  val box1 = Box.createHorizontalBox().also {
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.add(JLabel(" Number:"))
    it.add(numberSpinner)
    it.add(JLabel(" Input:"))
    it.add(distributionCombo)
  }

  val box2 = Box.createHorizontalBox().also {
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.add(JLabel(" Algorithm:"))
    it.add(algorithmCombo)
    it.add(startButton)
    it.add(cancelButton)
  }

  val p = JPanel(GridLayout(2, 1)).also {
    it.border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    it.add(box1)
    it.add(box2)
  }

  return JPanel(BorderLayout()).also {
    it.add(p, BorderLayout.NORTH)
    it.add(canvas)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun setComponentsEnabled(enabled: Boolean) {
  cancelButton.isEnabled = !enabled
  startButton.isEnabled = enabled
  numberSpinner.isEnabled = enabled
  distributionCombo.isEnabled = enabled
  algorithmCombo.isEnabled = enabled
}

private fun generateArray() {
  val distribution = distributionCombo.getItemAt(distributionCombo.selectedIndex)
  array.clear()
  distribution.generate(array, numberModel.number.toInt())
  needsRegeneration = false
}

private fun resetArray() {
  generateArray()
  canvas.toolTipText = null
  canvas.clearEffects()
}

private fun startSorting() {
  // The previous run has already sorted (or partially sorted) the array
  if (needsRegeneration) {
    generateArray()
  }
  canvas.clearEffects()
  needsRegeneration = true
  setComponentsEnabled(false)
  canvas.toolTipText = null
  val algorithm = algorithmCombo.getItemAt(algorithmCombo.selectedIndex)
  worker = object : SortingTask(algorithm, array, plotArea) {
    override fun process(chunks: List<DotTrail>) {
      if (canvas.isDisplayable && !isCancelled) {
        canvas.addTrails(chunks)
      } else {
        cancel(true)
      }
    }

    override fun done() {
      if (canvas.isDisplayable) {
        setComponentsEnabled(true)
        canvas.toolTipText = getDoneMessage()
        canvas.repaint()
        if (!isCancelled) {
          canvas.startWave()
        }
      }
    }
  }.also { it.execute() }
}

private class SortingCanvas(
  private val plotArea: Rectangle,
  private val array: List<Double>,
) : JPanel() {
  private val trails = mutableListOf<DotTrail>()
  private val animator = Timer(FRAME_DELAY) { updateEffects() }

  // Position of the light wave relative to the width of the plot area
  private var waveCenter = WAVE_END

  override fun updateUI() {
    super.updateUI()
    background = Color.BLACK
  }

  override fun paintComponent(g: Graphics) {
    super.paintComponent(g)
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    trails.forEach { it.paint(g2) }
    drawDots(g2)
    g2.dispose()
  }

  private fun drawDots(g2: Graphics2D) {
    val size = array.size
    for (i in 0..<size) {
      val value = array[i]
      val r = SortingTask.getDotBounds(plotArea, size, i, value)
      val intensity = getWaveIntensity(i / size.toDouble())
      val grow = (intensity * WAVE_GROWTH / 2.0).roundToInt()
      r.grow(grow, grow)
      g2.color = getDotColor(value, intensity)
      g2.fillOval(r.x, r.y, r.width, r.height)
    }
  }

  // 1.0 at the center of the wave, 0.0 outside its radius
  private fun getWaveIntensity(position: Double): Double {
    val d = abs(position - waveCenter) / WAVE_RADIUS
    return if (d < 1.0) (1.0 + cos(PI * d)) / 2.0 else 0.0
  }

  fun addTrails(list: List<DotTrail>) {
    trails.addAll(list)
    list.forEach { repaint(it.getBounds()) }
    animator.start()
  }

  fun startWave() {
    waveCenter = WAVE_START
    animator.start()
  }

  fun clearEffects() {
    animator.stop()
    trails.clear()
    waveCenter = WAVE_END
    repaint()
  }

  private fun updateEffects() {
    // Repaint the expired trails as well to erase them
    trails.forEach { repaint(it.getBounds()) }
    trails.removeIf { it.fade() }
    val waving = waveCenter < WAVE_END
    if (waving) {
      waveCenter += WAVE_STEP
      repaint()
    }
    if (!waving && trails.isEmpty()) {
      animator.stop()
    }
  }

  companion object {
    private const val FRAME_DELAY = 16
    private const val WAVE_STEP = .02
    private const val WAVE_RADIUS = .15
    private const val WAVE_START = -WAVE_RADIUS
    private const val WAVE_END = 1.0 + WAVE_RADIUS
    private const val WAVE_GROWTH = 6

    fun getDotColor(value: Double, whiteness: Double): Color {
      // Limit the hue range so that the minimum and maximum values are not both red
      val hue = (value * .8).toFloat()
      val saturation = (.8 * (1.0 - whiteness)).toFloat()
      return Color.getHSBColor(hue, saturation, 1f)
    }
  }
}

// A streak of light left behind by a dot that moved horizontally
private class DotTrail(
  private val from: Rectangle,
  private val to: Rectangle,
  private val color: Color,
) {
  private var life = LIFETIME

  fun getBounds(): Rectangle {
    val r = from.union(to)
    // Margin for antialiasing
    r.grow(1, 1)
    return r
  }

  // Returns true when the trail has completely faded out
  fun fade(): Boolean {
    life--
    return life <= 0
  }

  fun paint(g2: Graphics2D) {
    val rgb = color.rgb and 0xFF_FF_FF
    val alpha = 255 * life / LIFETIME
    val head = Color((alpha shl 24) or rgb, true)
    val tail = Color(rgb, true)
    g2.paint =
      GradientPaint(
        from.x.toFloat(),
        from.y.toFloat(),
        tail,
        to.x.toFloat(),
        to.y.toFloat(),
        head,
      )
    g2.fill(from.union(to))
  }

  companion object {
    private const val LIFETIME = 25
  }
}

private enum class SortAlgorithm(
  private val description: String,
) {
  INSERTION("Insertion Sort"),
  SELECTION("Selection Sort"),
  SHELL("Shell Sort"),
  HEAP("Heap Sort"),
  QUICK("Quicksort"),
  TWO_WAY_QUICK("2-way Quicksort"),
  ;

  override fun toString() = description
}

private enum class InputDistribution {
  RANDOM {
    override fun generate(
      array: MutableList<Double>,
      n: Int,
    ) {
      repeat(n) {
        array.add(Math.random())
      }
    }
  },
  ASCENDING {
    override fun generate(
      array: MutableList<Double>,
      n: Int,
    ) {
      for (i in 0..<n) {
        array.add(i / n.toDouble())
      }
    }
  },
  DESCENDING {
    override fun generate(
      array: MutableList<Double>,
      n: Int,
    ) {
      for (i in 0..<n) {
        array.add(1.0 - i / n.toDouble())
      }
    }
  }, ;

  abstract fun generate(
    array: MutableList<Double>,
    n: Int,
  )
}

// SortAnim.java -- Animate sorting algorithms
// Copyright (C) 1999 Lucent Technologies
// From 'Programming Pearls' by Jon Bentley
// Sorting Algorithm Animations from Programming Pearls
// http://www.cs.bell-labs.com/cm/cs/pearls/sortanim.html
// modified by aterai aterai@outlook.com
@Suppress("TooManyFunctions")
private open class SortingTask(
  private val algorithm: SortAlgorithm,
  private val array: MutableList<Double>,
  area: Rectangle,
) : SwingWorker<String, DotTrail>() {
  private val area = Rectangle(area)

  @Throws(InterruptedException::class)
  override fun doInBackground(): String {
    val n = array.size
    when (algorithm) {
      SortAlgorithm.INSERTION -> insertionSort(n)
      SortAlgorithm.SELECTION -> selectionSort(n)
      SortAlgorithm.SHELL -> shellSort(n)
      SortAlgorithm.HEAP -> heapSort(n)
      SortAlgorithm.QUICK -> quickSort(0, n - 1)
      SortAlgorithm.TWO_WAY_QUICK -> twoWayQuickSort(0, n - 1)
    }
    return "Done"
  }

  protected fun getDoneMessage() =
    try {
      if (isCancelled) "Cancelled" else get()
    } catch (ex: InterruptedException) {
      Thread.currentThread().interrupt()
      "Interrupted"
    } catch (ex: ExecutionException) {
      "Error: ${ex.message}"
    }

  @Throws(InterruptedException::class)
  private fun swap(
    i: Int,
    j: Int,
  ) {
    if (isCancelled) {
      throw InterruptedException()
    }
    Collections.swap(array, i, j)
    // The bounds of a trail cover the dot at both its old and new positions
    publishTrail(i, j)
    publishTrail(j, i)
    Thread.sleep(DELAY)
  }

  private fun publishTrail(from: Int, to: Int) {
    val size = array.size
    val value = array[to]
    val src = getDotBounds(area, size, from, value)
    val dst = getDotBounds(area, size, to, value)
    publish(DotTrail(src, dst, SortingCanvas.getDotColor(value, 0.0)))
  }

  // Sorting Algorithms
  @Throws(InterruptedException::class)
  private fun insertionSort(n: Int) {
    for (i in 1..<n) {
      var j = i
      while (j > 0 && array[j - 1] > array[j]) {
        swap(j - 1, j)
        j--
      }
    }
  }

  @Throws(InterruptedException::class)
  private fun selectionSort(n: Int) {
    for (i in 0..<n - 1) {
      var min = i
      for (j in i + 1..<n) {
        if (array[j] < array[min]) {
          min = j
        }
      }
      if (min != i) {
        swap(i, min)
      }
    }
  }

  @Throws(InterruptedException::class)
  private fun shellSort(n: Int) {
    // Knuth's gap sequence: 1, 4, 13, 40, 121, ...
    var h = 1
    while (h < n / 3) {
      h = 3 * h + 1
    }
    while (h > 0) {
      for (i in h..<n) {
        var j = i
        while (j >= h && array[j - h] > array[j]) {
          swap(j - h, j)
          j -= h
        }
      }
      h /= 3
    }
  }

  @Throws(InterruptedException::class)
  private fun siftDown(
    root: Int,
    last: Int,
  ) {
    var parent = root
    var child = 2 * parent + 1
    while (child <= last) {
      if (child < last && array[child + 1] > array[child]) {
        child++
      }
      if (array[parent] >= array[child]) {
        break
      }
      swap(parent, child)
      parent = child
      child = 2 * parent + 1
    }
  }

  @Throws(InterruptedException::class)
  private fun heapSort(n: Int) {
    for (i in n / 2 - 1 downTo 0) {
      siftDown(i, n - 1)
    }
    for (i in n - 1 downTo 1) {
      swap(0, i)
      siftDown(0, i - 1)
    }
  }

  @Throws(InterruptedException::class)
  private fun quickSort(
    lower: Int,
    upper: Int,
  ) {
    if (lower < upper) {
      var m = lower
      for (i in lower + 1..upper) {
        if (array[i] < array[lower]) {
          m++
          swap(m, i)
        }
      }
      swap(lower, m)
      quickSort(lower, m - 1)
      quickSort(m + 1, upper)
    }
  }

  @Throws(InterruptedException::class)
  private fun twoWayQuickSort(
    lower: Int,
    upper: Int,
  ) {
    if (lower < upper) {
      val m = partition(lower, upper)
      twoWayQuickSort(lower, m - 1)
      twoWayQuickSort(m + 1, upper)
    }
  }

  @Throws(InterruptedException::class)
  private fun partition(
    lower: Int,
    upper: Int,
  ): Int {
    val pivot = array[lower]
    var i = lower
    var j = upper + 1
    while (true) {
      do {
        i++
      } while (i <= upper && array[i] < pivot)
      do {
        j--
      } while (array[j] > pivot)
      if (i > j) {
        break
      }
      swap(i, j)
    }
    swap(lower, j)
    return j
  }

  companion object {
    const val DOT_SIZE = 4
    private const val DELAY = 5L

    fun getDotBounds(
      area: Rectangle,
      size: Int,
      index: Int,
      value: Double,
    ): Rectangle {
      val x = area.x + (area.width * index / size.toDouble()).toInt()
      val y = area.y + area.height - (area.height * value).toInt()
      return Rectangle(x, y, DOT_SIZE, DOT_SIZE)
    }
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
      minimumSize = Dimension(256, 200)
      isResizable = false
      pack()
      setLocationRelativeTo(null)
      isVisible = true
    }
  }
}
