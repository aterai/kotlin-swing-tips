package example

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.EventObject
import javax.swing.*
import javax.swing.table.DefaultTableModel
import javax.swing.table.TableCellEditor
import javax.swing.table.TableCellRenderer
import javax.swing.table.TableModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val AVERAGE_COLUMN = 1
private const val RATING_COLUMN = 2
private const val MAX_RATING = 5

fun createUI(): Component {
  val stars = StarIcons()
  val table = object : JTable(createModel()) {
    private var handler: RolloverHandler? = null

    override fun updateUI() {
      removeMouseListener(handler)
      removeMouseMotionListener(handler)
      super.updateUI()
      autoCreateRowSorter = true
      setRowHeight(26)
      handler = RolloverHandler().also {
        addMouseListener(it)
        addMouseMotionListener(it)
      }
      installColumns(this, stars)
    }
  }
  installKeyBindings(table)

  val help = JLabel(" Click: rate (click same star again: clear) / Keys 0-5: rate")
  return JPanel(BorderLayout()).also {
    it.add(JScrollPane(table))
    it.add(help, BorderLayout.SOUTH)
    it.preferredSize = Dimension(320, 240)
  }
}

private fun createModel(): TableModel {
  val columnNames = arrayOf("Title", "Average", "Your rating")
  val data = arrayOf(
    arrayOf<Any>("Apple", 3.5, 0),
    arrayOf<Any>("Banana", 4.3, 3),
    arrayOf<Any>("Cherry", 5.0, 5),
    arrayOf<Any>("Durian", 1.8, 1),
    arrayOf<Any>("Elderberry", 2.75, 0),
    arrayOf<Any>("Fig", 0.4, 2),
  )
  return object : DefaultTableModel(data, columnNames) {
    override fun getColumnClass(column: Int) = getValueAt(0, column).javaClass

    override fun isCellEditable(row: Int, column: Int) = column == RATING_COLUMN
  }
}

private fun installColumns(table: JTable, stars: StarIcons) {
  table.columnModel.getColumn(AVERAGE_COLUMN).also {
    it.cellRenderer = FiveStarRatingRenderer()
    it.preferredWidth = 150
  }
  table.columnModel.getColumn(RATING_COLUMN).also {
    it.cellRenderer = RatingRenderer(stars, 1)
    it.cellEditor = RatingEditor(stars, 1)
    it.preferredWidth = 130
  }
}

// Keyboard: 0-5 set the rating of the lead selection row directly
private fun installKeyBindings(table: JTable) {
  val im = table.getInputMap(JComponent.WHEN_FOCUSED)
  for (level in 0..MAX_RATING) {
    val key = "rate$level"
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_0 + level, 0), key)
    im.put(KeyStroke.getKeyStroke(KeyEvent.VK_NUMPAD0 + level, 0), key)
    val action = object : AbstractAction() {
      override fun actionPerformed(e: ActionEvent) {
        val row = table.selectionModel.leadSelectionIndex
        val col = table.convertColumnIndexToView(RATING_COLUMN)
        if (row >= 0 && col >= 0 && !table.isEditing) {
          table.setValueAt(level, row, col)
        }
      }
    }
    table.actionMap.put(key, action)
  }
}

// Creates the star shape of the "Icon(R=20,40)" in the GeneralPath example:
// the outer and inner vertices are connected alternately while rotating by PI / 5.
private object StarShape {
  private const val VERTEX_COUNT = 5

  // Returns a star whose center is (cx, cy) and whose first outer vertex points up.
  // The inner radius is half the outer radius, as in the GeneralPath example.
  fun create(cx: Double, cy: Double, outerRadius: Double): Shape {
    val innerRadius = outerRadius / 2.0
    val step = PI / VERTEX_COUNT
    // start at -PI / 2 instead of rotating the path with an AffineTransform afterward
    val start = -PI / 2.0
    val path = Path2D.Double()
    path.moveTo(cx, cy - outerRadius)
    for (i in 1..<VERTEX_COUNT * 2) {
      // odd indices are the inner (concave) vertices
      val r = if (i % 2 == 0) outerRadius else innerRadius
      val angle = start + step * i
      path.lineTo(cx + r * cos(angle), cy + r * sin(angle))
    }
    path.closePath()
    return path
  }
}

// Star icon painted with a Path2D shape instead of an image
private class StarIcon(
  private val size: Int,
  private val fillColor: Color,
  private val lineColor: Color,
) : Icon {
  // shrink by a half pixel so that the outline stroke is not clipped at the icon edges
  private val star = StarShape.create(size / 2.0, size / 2.0, size / 2.0 - .5)

  override fun paintIcon(c: Component?, g: Graphics, x: Int, y: Int) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )
    g2.translate(x, y)
    g2.paint = fillColor
    g2.fill(star)
    g2.paint = lineColor
    g2.draw(star)
    g2.dispose()
  }

  override fun getIconWidth() = size

  override fun getIconHeight() = size
}

// Star icons shared by the rating renderer and editor: a gray default icon
// and yellow icons that get brighter as the level goes up
private class StarIcons {
  val defaultIcon: Icon = StarIcon(SIZE, Color.LIGHT_GRAY, Color.GRAY)
  val levelIcons: List<Icon> = List(MAX_RATING) {
    val f = .6f + .1f * it
    val color = Color(f, f, 0f)
    StarIcon(SIZE, color, color.darker())
  }

  companion object {
    const val SIZE = 18
  }
}

// Read-only renderer: draws a fractional 5-star value (e.g. 3.5, 4.3)
// using five star shapes created by StarShape (based on FiveStarRatingLabel)
private class FiveStarRatingRenderer :
  JComponent(),
  TableCellRenderer {
  private var rating = 0.0

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    val v = (value as? Number)?.toDouble() ?: 0.0
    rating = v.coerceIn(0.0, MAX_RATING.toDouble())
    font = table.font
    background = if (isSelected) table.selectionBackground else table.background
    foreground = if (isSelected) table.selectionForeground else table.foreground
    toolTipText = "%.2f".format(rating)
    return this
  }

  override fun paintComponent(g: Graphics) {
    val g2 = g.create() as? Graphics2D ?: return
    g2.paint = background
    g2.fillRect(0, 0, width, height)
    g2.setRenderingHint(
      RenderingHints.KEY_ANTIALIASING,
      RenderingHints.VALUE_ANTIALIAS_ON,
    )

    val radius = StarIcons.SIZE / 2.0 - .5
    val pitch = StarIcons.SIZE + GAP
    val cx = 4.0 + StarIcons.SIZE / 2.0
    val cy = height / 2.0
    val stars = Path2D.Double()
    repeat(MAX_RATING) {
      stars.append(StarShape.create(cx + pitch * it, cy, radius), false)
    }
    g2.paint = Color.LIGHT_GRAY
    g2.draw(stars)

    // A pentagram is narrower than its circumscribed circle,
    // so the fill width is measured from the visual bounds of a single star
    val r = StarShape.create(cx, cy, radius).bounds2D
    val fillWidth = getFillWidth(r.width, pitch)
    val oldClip = g2.clip
    g2.paint = STAR_COLOR
    g2.clip(Rectangle2D.Double(r.x, r.y, fillWidth, r.height))
    g2.fill(stars)
    g2.clip = oldClip

    // numeric value on the right side of the stars
    paintValue(g2, (r.x + pitch * (MAX_RATING - 1) + r.width + 6.0).toFloat())
    g2.dispose()
  }

  // Returns the width to be filled, measured from the left edge of the first star:
  // whole stars (pitch) for the integer part,
  // and a fraction of the star width for the decimal part
  private fun getFillWidth(starWidth: Double, pitch: Double): Double {
    val ip = rating.toInt()
    return pitch * ip + starWidth * (rating - ip)
  }

  private fun paintValue(g2: Graphics2D, x: Float) {
    g2.paint = foreground
    g2.font = font
    val fm = g2.fontMetrics
    val y = (height + fm.ascent - fm.descent) / 2f
    g2.drawString("%.1f".format(rating), x, y)
  }

  companion object {
    private val STAR_COLOR = Color(0xFF_4F_00)
    private const val GAP = 2.0
  }
}

// Single painted component that shows 5 star icons (based on RatingLabel#LevelBar).
// It has no child JLabels, so that JTable can repost mouse events to it directly
// when it is used as a cell editor.
private class RatingBar(
  private val stars: StarIcons,
  private val gap: Int,
) : JComponent() {
  var level = 0
    set(value) {
      field = value.coerceIn(0, MAX_RATING)
      repaint()
    }

  var rolloverLevel = -1
    set(value) {
      field = value
      repaint()
    }

  init {
    isOpaque = true
    border = BorderFactory.createEmptyBorder(0, 4, 0, 4)
  }

  override fun getPreferredSize(): Dimension {
    val i = insets
    val icon = stars.defaultIcon
    val w = icon.iconWidth * MAX_RATING + gap * 2 * (MAX_RATING - 1)
    return Dimension(w + i.left + i.right, icon.iconHeight + i.top + i.bottom)
  }

  private fun iconX(index: Int) =
    insets.left + index * (stars.defaultIcon.iconWidth + gap * 2)

  // Returns the level (1-5) under the specified point, or -1
  fun getLevelAt(p: Point): Int {
    val iw = stars.defaultIcon.iconWidth
    val index = (0..<MAX_RATING).firstOrNull {
      val x = iconX(it)
      p.x in x - gap..<x + iw + gap
    }
    return index?.plus(1) ?: -1
  }

  override fun paintComponent(g: Graphics) {
    if (isOpaque) {
      g.color = background
      g.fillRect(0, 0, width, height)
    }
    val current = if (rolloverLevel >= 0) rolloverLevel else level
    val y = (height - stars.defaultIcon.iconHeight) / 2
    stars.levelIcons.forEachIndexed { i, levelIcon ->
      val icon = if (i < current) levelIcon else stars.defaultIcon
      icon.paintIcon(this, g, iconX(i), y)
    }
  }
}

// Tracks the mouse location over the JTable and stores it as a client property,
// so that RatingRenderer can paint the hover preview without starting edit
private class RolloverHandler : MouseAdapter() {
  private var prevRow = -1
  private var prevCol = -1

  override fun mouseMoved(e: MouseEvent) {
    val table = e.component as? JTable ?: return
    val pt = e.point
    val col = table.columnAtPoint(pt)
    if (col >= 0 && table.convertColumnIndexToModel(col) == RATING_COLUMN) {
      table.putClientProperty(KEY, pt)
      table.cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
      repaintCell(table, prevRow, prevCol)
      prevRow = table.rowAtPoint(pt)
      prevCol = col
      repaintCell(table, prevRow, prevCol)
    } else {
      clearRollover(table)
    }
  }

  override fun mouseDragged(e: MouseEvent) {
    mouseMoved(e)
  }

  override fun mouseExited(e: MouseEvent) {
    (e.component as? JTable)?.also { clearRollover(it) }
  }

  private fun clearRollover(table: JTable) {
    table.putClientProperty(KEY, null)
    table.cursor = null
    repaintCell(table, prevRow, prevCol)
    prevRow = -1
    prevCol = -1
  }

  private fun repaintCell(table: JTable, row: Int, col: Int) {
    if (row >= 0 && col >= 0) {
      table.repaint(table.getCellRect(row, col, false))
    }
  }

  companion object {
    const val KEY = "RatingRolloverPoint"
  }
}

private class RatingRenderer(
  stars: StarIcons,
  gap: Int,
) : TableCellRenderer {
  private val renderer = RatingBar(stars, gap)

  override fun getTableCellRendererComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    hasFocus: Boolean,
    row: Int,
    column: Int,
  ): Component {
    renderer.background =
      if (isSelected) table.selectionBackground else table.background
    renderer.level = value as? Int ?: 0
    renderer.rolloverLevel = getRolloverLevel(table, row, column)
    return renderer
  }

  private fun getRolloverLevel(table: JTable, row: Int, column: Int): Int {
    val pt = table.getClientProperty(RolloverHandler.KEY) as? Point
    return if (
      pt != null && table.rowAtPoint(pt) == row && table.columnAtPoint(pt) == column
    ) {
      val r = table.getCellRect(row, column, false)
      renderer.getLevelAt(Point(pt.x - r.x, pt.y - r.y))
    } else {
      -1
    }
  }
}

// One-click cell editor: JTable reposts the mousePressed/mouseReleased events
// to the editor component, and the level is committed on mouseReleased.
// Clicking the current level again clears the rating (level 0).
private class RatingEditor(
  stars: StarIcons,
  gap: Int,
) : AbstractCellEditor(),
  TableCellEditor {
  private val editor = RatingBar(stars, gap)
  private var prev = 0

  init {
    editor.addMouseListener(object : MouseAdapter() {
      override fun mouseReleased(e: MouseEvent) {
        val lv = editor.getLevelAt(e.point)
        val inside = editor.contains(e.point)
        if (SwingUtilities.isLeftMouseButton(e) && inside && lv > 0) {
          editor.level = if (lv == prev) 0 else lv
          stopCellEditing()
        } else {
          cancelCellEditing()
        }
      }
    })
  }

  override fun getTableCellEditorComponent(
    table: JTable,
    value: Any?,
    isSelected: Boolean,
    row: Int,
    column: Int,
  ): Component {
    prev = value as? Int ?: 0
    editor.level = prev
    editor.rolloverLevel = -1
    editor.background = table.selectionBackground
    return editor
  }

  override fun getCellEditorValue(): Any = editor.level

  // start editing only by left mouse click (F2 and typing keys are ignored)
  override fun isCellEditable(e: EventObject?) =
    e is MouseEvent &&
      SwingUtilities.isLeftMouseButton(e) &&
      e.id == MouseEvent.MOUSE_PRESSED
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
